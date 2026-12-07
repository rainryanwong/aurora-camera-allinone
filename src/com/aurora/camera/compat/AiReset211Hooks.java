package com.aurora.camera.compat;

import com.aurora.camera.diagnostics.HookDiagnostics;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** The shutter-side onAllReset tail, without its zoom animator or zoom protocol calls. */
public final class AiReset211Hooks {
    private AiReset211Hooks() {}
    public static HookPlan resolve(Host h)throws ReflectiveOperationException{
        Class<?> ai=h.type("com.android.camera.features.mode.ai.FragmentAi");
        final Method reset=h.method(ai,BuildInfo.AI_RESET_METHOD),global=h.method("g2.a","g");
        final Method preference=h.method("Xh.a","h",String.class,boolean.class);
        final Field mode=h.field(BuildInfo.AI_RESET_BASE,"mCurrentMode"),finished=h.field(ai,BuildInfo.AI_RESET_READY);
        final Method hide=h.method(ai,BuildInfo.AI_RESET_HIDE_METHOD,boolean.class),clearImage=h.method(ai,BuildInfo.AI_RESET_CLEAR_IMAGE_METHOD),clearUi=h.method(ai,BuildInfo.AI_RESET_CLEAR_UI_METHOD);
        final Method resetGuide=h.method(ai,BuildInfo.AI_RESET_GUIDE_METHOD,h.type(BuildInfo.AI_RESET_CALLBACK_OWNER)),component=h.method(ai,BuildInfo.AI_RESET_COMPONENT_METHOD);
        final Constructor<?> recognize=h.type(BuildInfo.AI_RESET_CALLBACK_OWNER).getDeclaredConstructor(Object.class,int.class);
        final Field empty=h.field("hv.v","a"),poses=h.field("v2.e","b"),old=h.field("v2.e","c"),next=h.field("v2.e","d"),token=h.field("v2.e","e"),retained=h.field(ai,BuildInfo.AI_RESET_RETAINED);
        final int callbackTag = Integer.parseInt(BuildInfo.AI_RESET_TAG);
        recognize.setAccessible(true);
        return new HookPlan(){
            public String id(){return "211.ai-reset-keep-zoom-opt-in";}
            public void install(){
                HookDiagnostics.hookMethod(reset,new StrictHook(){
                    @Override protected void before(MethodHookParam p)throws Throwable{
                        if(mode.getInt(p.thisObject)!=168||!finished.getBoolean(p.thisObject)||!(Boolean)preference.invoke(global.invoke(null),"pref_aurora_ai_reset_keep_zoom",false))return;
                        // Keep the native async pose-reset callback and the remaining cleanup.
                        hide.invoke(p.thisObject,false);
                        Object callback=recognize.newInstance(p.thisObject,callbackTag);
                        clearImage.invoke(p.thisObject);resetGuide.invoke(p.thisObject,callback);clearUi.invoke(p.thisObject);
                        Object item=component.invoke(null),list=empty.get(null);
                        if(item!=null){poses.set(item,list);old.setInt(item,-1);next.setInt(item,-1);token.set(item,"");}
                        retained.set(p.thisObject,list);p.setResult(null);
                    }
                });
            }
        };
    }
}
