package com.aurora.camera.compat;

import android.app.Activity;
import android.content.Intent;
import android.util.Log;
import com.aurora.camera.compat.ui.MiuixDialogs;
import com.aurora.camera.compat.ui.NativePageTitle257;
import com.aurora.camera.compat.ui.NativePreferences240;
import com.aurora.camera.diagnostics.HookDiagnostics;
import de.robv.android.xposed.XposedHelpers;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;

final class AperturePresets implements HookPlan {
    private static final String TITLE = "光圈挡位";
    private static final String PAGE = "aurora_aperture_presets";
    private static final String SETTINGS = "com.android.camera.fragment.settings.";
    private static final String[] LABELS = {"默认（自动）", "F1.63", "F2.0", "F2.8", "F4.0"};
    private static final String[] VALUES = {"-1.0", "1.63", "2.0", "2.8", "4.0"};

    private enum Mode {
        PHOTO(163,"拍照"), VIDEO(162,"录像"), PORTRAIT(171,"人像"), STREET(225,"街拍"),
        AI(168,"AI 帮拍"), NIGHT(173,"夜景"), PIXEL(175,"超清"), LEGEND(256,"传奇一瞬"),
        DOCUMENT(186,"文档"), DIRECTOR(164,"导演模式");
        final int id;
        final String label, key;
        Mode(int id, String label) {
            this.id = id;
            this.label = label;
            this.key = PAGE + "_" + id;
        }
    }

    private final Host host;
    private final Options229 options;
    private final NativePreferences240 preferences;
    private final MiuixDialogs dialogs;
    private final Method retain, populate, register, initialize, resume, activate;
    private final java.lang.reflect.Field fromWhere;
    private final Class<?> extraActivity, listenerType;

    AperturePresets(Host host) throws ReflectiveOperationException {
        this.host = host;
        options = new Options229(host);
        preferences = new NativePreferences240(host);
        dialogs = new MiuixDialogs(host);
        retain = host.method(SETTINGS+"common.RetainCameraStatusFragment","addCurrentPreferences");
        populate = host.method(SETTINGS+"CameraPreferenceFragment","addCurrentPreferences");
        register = host.method(SETTINGS+"CameraPreferenceFragment","registerPreferenceListener");
        initialize = host.method(SETTINGS+"b","initializeActivity");
        resume = host.method(SETTINGS+"CameraPreferenceFragment","onResume");
        activate = host.method("U1.c","o0");
        fromWhere = host.field(SETTINGS+"b","mFromWhere");
        extraActivity = host.type(SETTINGS+"DepthExpandPreferenceActivity");
        listenerType = host.type("androidx.preference.Preference$d");
    }

    public String id() { return "stock2230-mode-aperture-presets"; }
    private static Object call(Object object, String method, Object... args) {
        return XposedHelpers.callMethod(object,method,args);
    }
    private Activity activity(Object fragment) { return (Activity)call(fragment,"requireActivity"); }
    private boolean own(Object fragment) { return activity(fragment).getIntent().getBooleanExtra(PAGE,false); }

    private Object row(Object fragment, Object group, String key, String label) {
        Object item = preferences.text(fragment);
        call(item,"a0",key);
        call(item,"e0",label);
        XposedHelpers.setBooleanField(item,"t",false);
        call(group,"j0",item);
        return item;
    }
    private void onClick(Object item, Runnable callback) {
        XposedHelpers.setObjectField(item,"f",Proxy.newProxyInstance(host.loader,new Class<?>[]{listenerType},(p,m,a)->{
            if (m.getDeclaringClass()==Object.class) return Options229.objectMethod(p,m.getName(),a);
            callback.run();
            return true;
        }));
    }
    private void addEntry(Object fragment) {
        Object screen = XposedHelpers.getObjectField(fragment,"mPreferenceGroup");
        Object group = preferences.category(fragment,screen,PAGE+"_entry_group",null,-1);
        Object entry = row(fragment,group,PAGE,TITLE);
        onClick(entry,()->{
            Activity owner = activity(fragment);
            Intent intent = new Intent(owner,extraActivity);
            intent.putExtra("target_tag",SETTINGS+"CameraPreferenceFragment");
            try { intent.putExtra("from_where",fromWhere.getInt(null)); }
            catch (IllegalAccessException e) { throw new IllegalStateException(e); }
            intent.putExtra(PAGE,true);
            XposedHelpers.setBooleanField(fragment,"mGoToActivity",true);
            owner.startActivity(intent);
        });
        call(fragment,"addSummaryPreference",screen,"在支持调节光圈的模式，自定义默认使用的主摄光圈挡位");
    }
    private void addModes(Object fragment) {
        Object screen = XposedHelpers.getObjectField(fragment,"mPreferenceGroup");
        Object group = preferences.category(fragment,screen,PAGE+"_modes",null,0);
        for (Mode mode : Mode.values()) {
            Object item = row(fragment,group,mode.key,mode.label);
            call(item,"k0",LABELS[options.prefs().getInt(mode.key,0)]);
            onClick(item,()->dialogs.builder(activity(fragment)).setTitle(mode.label)
                .setSingleChoiceItems(LABELS,options.prefs().getInt(mode.key,0),(dialog,index)->{
                    options.prefs().edit().putInt(mode.key,index).apply();
                    call(item,"k0",LABELS[index]);
                    dialog.dismiss();
                }).show());
        }
    }
    private void apply(Object manager) {
        int id = (Integer)XposedHelpers.getObjectField(manager,"b");
        for (Mode mode : Mode.values()) {
            if (mode.id != id) continue;
            Object global = XposedHelpers.callStaticMethod(options.type("g2.a"),"g");
            if (!(Boolean)call(global,"L")) return;
            call(manager,"h0");
            Object component = XposedHelpers.getObjectField(manager,"e");
            if (!(Boolean)XposedHelpers.getObjectField(component,BuildInfo.AP_SUPPORTED)) return;
            String value = VALUES[options.prefs().getInt(mode.key,0)];
            call(component,"setComponentValue",id,value);
            call(component,BuildInfo.AP_COMPONENT_APPLY_METHOD,id,value);
            Log.i("AuroraAperturePreset","mode="+id+" value="+value+" selected="+call(component,"getComponentValue",id));
            return;
        }
    }
    public void install() {
        HookDiagnostics.hookMethod(retain,new StrictHook(){
            protected void before(MethodHookParam p){ addEntry(p.thisObject); }
        });
        HookDiagnostics.hookMethod(populate,new StrictHook(){
            protected void before(MethodHookParam p){ if (own(p.thisObject)) { addModes(p.thisObject); p.setResult(null); } }
        });
        HookDiagnostics.hookMethod(register,new StrictHook(){
            protected void before(MethodHookParam p){ if (own(p.thisObject)) p.setResult(null); }
        });
        StrictHook title = new StrictHook(){
            protected void after(MethodHookParam p){ if (!p.hasThrowable() && own(p.thisObject)) NativePageTitle257.set(activity(p.thisObject),TITLE); }
        };
        HookDiagnostics.hookMethod(initialize,title);
        HookDiagnostics.hookMethod(resume,title);
        HookDiagnostics.hookMethod(activate,new StrictHook(){
            protected void before(MethodHookParam p){ apply(p.thisObject); }
        });
    }
}
