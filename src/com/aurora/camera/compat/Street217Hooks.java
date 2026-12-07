package com.aurora.camera.compat;

import com.aurora.camera.diagnostics.HookDiagnostics;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Rect;
import android.view.View;
import com.aurora.camera.compat.street.LegendStreet217;
import com.aurora.camera.compat.street.StreetSelection217;
import com.aurora.camera.compat.ui.MiuixDialogs;
import de.robv.android.xposed.XposedHelpers;
import java.lang.ref.WeakReference;
import java.lang.reflect.*;
import java.util.*;
import java.util.function.BiFunction;
import java.util.function.Consumer;

/** Phoenix three-way street UI selection, mapped to exact stock-1770 consumers. */
public final class Street217Hooks {
    // com.mi.device.Aurora.b1() in the 14 Ultra stock camera, used for the
    // street depth-of-field formula when the HAL supplies a distance table.
    private static final float[] AURORA_DEPTH_OF_FIELD = {0f, 12.28f, 1.4f};
    private static final String KEY="pref_aurora_street_ui217";
    private static final String HANDLEFIX_BRIDGE = "com.aurora.camera.compat.handlefix.streetUi.1770.v1";
    private static final String[] LABELS={"原生","经典街拍","传奇街拍"};
    private Street217Hooks(){}
    public static HookPlan resolve(Host h)throws ReflectiveOperationException {
        final Method loadDepth = h.method(BuildInfo.ST_DEPTH_OWNER, BuildInfo.ST_DEPTH_METHOD);
        final Field depth = h.field(BuildInfo.ST_DEPTH_OWNER, "c");
        final Method global=h.method("com.xiaomi.camera.basic.Global","getContext");
        final Method settings=h.method("com.android.camera.fragment.settings.CameraAdvancePreferenceFragment","addCurrentPreferences");
        final Method activity=h.method("androidx.fragment.app.Fragment","requireActivity");
        final Method fragmentActivity=h.method("androidx.fragment.app.Fragment","getActivity");
        final Field fragmentMode=h.field(BuildInfo.WS_FRAGMENT,"mCurrentMode");
        final Field group=h.field("com.android.camera.fragment.settings.b","mPreferenceGroup");
        final Method find=h.method("androidx.preference.PreferenceGroup","k0",CharSequence.class),add=h.method("androidx.preference.PreferenceGroup","j0",h.type("androidx.preference.Preference"));
        final Method title=h.method("androidx.preference.Preference","e0",String.class),summary=h.method("androidx.preference.Preference","c0",CharSequence.class),key=h.method("androidx.preference.Preference","a0",String.class);
        final Field click=h.field("androidx.preference.Preference","f"),persistent=h.field("androidx.preference.Preference","t"),order=h.field("androidx.preference.Preference","g");
        final Class<?> clickType=h.type("androidx.preference.Preference$d");
        final Constructor<?> preference=h.type("miuix.preference.TextPreference").getDeclaredConstructor(Context.class,h.type("android.util.AttributeSet"));preference.setAccessible(true);
        final MiuixDialogs dialogs=new MiuixDialogs(h);
        final com.aurora.camera.compat.street.StreetMode218 modeRouting=new com.aurora.camera.compat.street.StreetMode218(h);
        final com.aurora.camera.compat.street.StreetControls220 controls=new com.aurora.camera.compat.street.StreetControls220(h);
        final com.aurora.camera.compat.street.StreetStyle221 streetStyle=new com.aurora.camera.compat.street.StreetStyle221(h);
        final Method layout=h.method("com.android.camera.features.mode.equipstreet.a$a","e",Activity.class);
        final Class<?> rectProtocol=h.type("M6.a");
        final Field width=h.field(BuildInfo.ST_DISPLAY,"g"),height=h.field(BuildInfo.ST_DISPLAY,"f");final Method supportedRect=h.method("K2.b","U");
        final Method init=h.method(BuildInfo.ST_PANEL,"initView",View.class),animate=h.method(BuildInfo.ST_BASE,"provideAnimateElement",int.class,List.class,int.class);
        final List<Method> updates=Arrays.asList(h.method(BuildInfo.ST_PANEL,BuildInfo.ST_FOCUS_UPDATE_METHOD),h.method(BuildInfo.ST_PANEL,BuildInfo.ST_STYLE_METHOD),h.method(BuildInfo.ST_PANEL,BuildInfo.ST_UPDATE_A_METHOD),h.method(BuildInfo.ST_PANEL,BuildInfo.ST_UPDATE_B_METHOD),h.method(BuildInfo.ST_BASE,"notifyDataChanged",int.class,int.class),h.method(BuildInfo.ST_PANEL,"onClick",View.class));
        // Resolve the Legend adapter's complete host dependency group before installing hooks.
        h.method("g2.a","a");h.method("Xh.b","x",Class.class);h.method("com.android.camera.data.data.c","getComponentValue",int.class);h.method(BuildInfo.ST_DEPTH_OWNER,"isSwitchOn",int.class);h.type(BuildInfo.ST_EV);h.method(BuildInfo.NS_ICON_OWNER,BuildInfo.NS_ICON_METHOD);h.field(BuildInfo.ST_BASE,"t");h.field(BuildInfo.ST_BASE,"r");h.field("com.android.camera.ui.EquipStreetBgView","n");
        for(String field:new String[]{BuildInfo.ST_FOCUS,BuildInfo.ST_EXPOSURE,BuildInfo.ST_FILTER,BuildInfo.ST_CV,BuildInfo.ST_TITLE})h.field(BuildInfo.ST_PANEL,field);
        final Map<Object,WeakReference<View>> roots=new WeakHashMap<>();final Map<Object,WeakReference<LegendStreet217>> legends=new WeakHashMap<>();
        return new HookPlan(){
            private SharedPreferences prefs()throws ReflectiveOperationException {Context c=(Context)global.invoke(null);return c==null?null:c.getSharedPreferences("aurora_street_ui217",0);}
            private int selection()throws ReflectiveOperationException {SharedPreferences p=prefs();return p==null?0:p.getInt(KEY,0);}
            private void refresh(Object fragment,boolean entering)throws Exception {
                streetStyle.update(fragment);
                WeakReference<LegendStreet217> ref=legends.get(fragment);LegendStreet217 legend=ref==null?null:ref.get();
                Activity owner = (Activity) fragmentActivity.invoke(fragment);
                if(fragmentMode.getInt(fragment)!=229||modeRouting.selection(owner)!=2){
                    if(legend!=null){legend.restore();legends.remove(fragment);}
                    return;
                }
                if(legend==null&&entering){WeakReference<View> r=roots.get(fragment);View root=r==null?null:r.get();if(root!=null){legend=new LegendStreet217(h,fragment,root);legends.put(fragment,new WeakReference<>(legend));}}
                if(legend!=null)legend.update();
            }
            public String id(){return "217.classic-and-legend-street-ui";}
            public void install(){
                HookDiagnostics.hookMethod(loadDepth, new StrictHook() {
                    @Override protected void after(MethodHookParam p) throws IllegalAccessException {
                        if (!p.hasThrowable() && depth.get(p.thisObject) == null)
                            depth.set(p.thisObject, AURORA_DEPTH_OF_FIELD);
                    }
                });
                HookDiagnostics.hookMethod(settings,new StrictHook(){@Override protected void after(MethodHookParam p)throws Throwable{
                    if(p.hasThrowable())return;Object screen=group.get(p.thisObject);if(find.invoke(screen,KEY)!=null)return;Object category=find.invoke(screen,"category_advance_setting");if(category==null)category=screen;
                    Activity owner=(Activity)activity.invoke(p.thisObject);Object row=preference.newInstance(owner,null);persistent.setBoolean(row,false);order.setInt(row,-250);key.invoke(row,KEY);title.invoke(row,"街拍模式UI");summary.invoke(row,LABELS[selection()]);
                    click.set(row,Proxy.newProxyInstance(h.loader,new Class<?>[]{clickType},(proxy,m,args)->{
                        if(m.getDeclaringClass()==Object.class){if(m.getName().equals("hashCode"))return System.identityHashCode(proxy);if(m.getName().equals("equals"))return proxy==args[0];return "AuroraStreetUi217";}
                        dialogs.builder(owner).setTitle("街拍模式UI").setSingleChoiceItems(LABELS,selection(),(dialog,selected)->{
                            try{SharedPreferences preferences=prefs();int previous=preferences.getInt(KEY,0);boolean existed=preferences.contains(KEY);if(!preferences.edit().putInt(KEY,selected).commit()){SharedPreferences.Editor restore=preferences.edit();if(existed)restore.putInt(KEY,previous);else restore.remove(KEY);if(!restore.commit())throw new IllegalStateException("Street selection rollback failed");throw new IllegalStateException("街拍样式保存失败");}summary.invoke(row,LABELS[selected]);dialog.dismiss();}
                            catch(ReflectiveOperationException e){throw new IllegalStateException("Street setting",e);}
                        }).setNegativeButton("取消",null).show();return true;
                    }));add.invoke(category,row);
                }});
                if (!BuildInfo.LEGACY_CAMERA) HookDiagnostics.tryInstall("StreetMenuBlur", () -> {
                    Method material=h.method(BuildInfo.ST_MENU_MATERIAL_OWNER,BuildInfo.ST_MENU_MATERIAL_METHOD);
                    Method fixed=h.method(BuildInfo.ST_MENU_FIXED_OWNER,BuildInfo.ST_MENU_FIXED_METHOD);
                    ThreadLocal<Boolean> equipmentMenu=new ThreadLocal<>();
                    HookDiagnostics.Operation routed=HookDiagnostics.operation("街拍 MENU 使用原厂固定模糊材质");
                    HookDiagnostics.hookMethod(material,new StrictHook(){
                        @Override protected void before(MethodHookParam p)throws Throwable{
                            p.setObjectExtra("street.menu.parent",equipmentMenu.get());
                            equipmentMenu.remove();
                            if(fragmentMode.getInt(p.thisObject)==229){
                                int style=modeRouting.selection((Activity)fragmentActivity.invoke(p.thisObject));
                                if(style==1 || style==2)equipmentMenu.set(true);
                            }
                        }
                        @Override protected void after(MethodHookParam p){
                            if(p.getObjectExtra("street.menu.parent")!=null)equipmentMenu.set(true);
                            else equipmentMenu.remove();
                        }
                    });
                    HookDiagnostics.hookMethod(fixed,new StrictHook(){
                        @Override protected void after(MethodHookParam p){
                            if(equipmentMenu.get()==null)return;
                            // The primary menu queries this only after both system blur and glass are available.
                            equipmentMenu.remove();
                            if(!p.hasThrowable() && Boolean.FALSE.equals(p.getResult())){
                                p.setResult(true);
                                routed.ran();
                            }
                        }
                    });
                    if(HookDiagnostics.allHooksRegistered())routed.registered();
                });
                modeRouting.install();
                controls.install();
                streetStyle.install();
                try{com.aurora.camera.compat.street.LegendPreview219.install(h);}catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}
                HookDiagnostics.hookMethod(layout,new StrictHook(){@Override protected void before(MethodHookParam p)throws Throwable{Activity owner=(Activity)p.args[0];if(modeRouting.selection(owner)!=2)return;int inset=Math.round(owner.getResources().getDisplayMetrics().density*24);p.setResult(Proxy.newProxyInstance(h.loader,new Class<?>[]{rectProtocol},(proxy,m,args)->{
                    if(m.getDeclaringClass()==Object.class){if(m.getName().equals("hashCode"))return System.identityHashCode(proxy);if(m.getName().equals("equals"))return proxy==args[0];return "AuroraLegendRect217";}
                    int[] rect=StreetSelection217.legendRect((Integer)args[0],width.getInt(null),height.getInt(null),inset,(Boolean)supportedRect.invoke(null));return rect==null?args[1]:new Rect(rect[0],rect[1],rect[2],rect[3]);
                }));}});
                HookDiagnostics.hookMethod(init,new StrictHook(){
                    @Override protected void before(MethodHookParam p)throws Throwable{WeakReference<LegendStreet217> ref=legends.remove(p.thisObject);LegendStreet217 previous=ref==null?null:ref.get();if(previous!=null)previous.restore();roots.remove(p.thisObject);}
                    @Override protected void after(MethodHookParam p)throws Throwable{if(p.hasThrowable())return;roots.put(p.thisObject,new WeakReference<>((View)p.args[0]));refresh(p.thisObject,true);}
                });
                HookDiagnostics.hookMethod(animate,new StrictHook(){@Override protected void after(MethodHookParam p)throws Throwable{if(!p.hasThrowable())refresh(p.thisObject,(Integer)p.args[0]==229);}});
                for(Method method:updates)HookDiagnostics.hookMethod(method,new StrictHook(){@Override protected void after(MethodHookParam p)throws Throwable{if(!p.hasThrowable())refresh(p.thisObject,false);}});
                if (HookDiagnostics.allHooksRegistered()) {
                    HookDiagnostics.Operation operation = HookDiagnostics.operation("HandleFix 229 街拍快捷入口");
                    BiFunction<Activity, Integer, Consumer<Boolean>> bridge =
                            (owner, style) -> modeRouting.prepareShortcut(owner, style, operation);
                    XposedHelpers.setAdditionalInstanceField(h.loader, HANDLEFIX_BRIDGE, bridge);
                    operation.registered();
                }
            }
        };
    }
}
