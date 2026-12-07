package com.aurora.camera.compat;

import com.aurora.camera.diagnostics.HookDiagnostics;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.util.Log;
import android.view.View;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

/** Mode229 used a fixed equip material despite exposing the standard picker. */
public final class StreetShutter229Hooks {
    private StreetShutter229Hooks(){}
    public static HookPlan resolve(Host h)throws ReflectiveOperationException{
        Method setup=h.method("com.android.camera.ui.CameraSnapView","setParameters",h.type(BuildInfo.SHUTTER_PARAMS));
        Method draw=h.method("A8.h","l",h.type(BuildInfo.SHUTTER_PARAMS)),selected=h.method(BuildInfo.SHUTTER_SELECT_OWNER,BuildInfo.SHUTTER_SELECT_METHOD);
        Method material=h.method(BuildInfo.SHUTTER_PAINT_OWNER,BuildInfo.SHUTTER_PAINT_METHOD,Context.class,String.class,h.type("A8.E"));
        Method clicked=h.method(BuildInfo.SHUTTER_CLICK_OWNER,BuildInfo.SHUTTER_CLICK_METHOD,int.class,boolean.class,boolean.class);
        Field mode=h.field(BuildInfo.SHUTTER_PARAMS,"a"),context=h.field("A8.h","o"),paint=h.field("A8.h","j"),token=h.field("A8.E","L");
        Method refresh=h.method("A8.E","u"),uri=h.method(BuildInfo.SHUTTER_SELECT_OWNER,"h",String.class),custom=h.method("A8.E","w",Context.class,String.class);
        Map<Object,Object> views=Collections.synchronizedMap(new WeakHashMap<>());
        return new HookPlan(){public String id(){return "229.street-shutter-material";}
            public void install(){
                HookDiagnostics.hookMethod(setup,new StrictHook(){@Override protected void after(MethodHookParam p)throws Throwable{int current=mode.getInt(p.args[0]);if(!p.hasThrowable()&&(current==229||ShutterStyleHooks.supported(current)))views.put(p.thisObject,p.args[0]);else views.remove(p.thisObject);}});
                HookDiagnostics.hookMethod(draw,new StrictHook(){@Override protected void after(MethodHookParam p)throws Throwable{
                    if(p.hasThrowable()||mode.getInt(p.args[0])!=229)return;String value=(String)selected.invoke(null);
                    if("custom_shutter_default".equals(value))return;
                    // The picker owns the valid preset/custom identities. Use the same
                    // material loader as the native normal-mode drawable.
                    Object target=paint.get(p.thisObject);
                    if(value.startsWith("custom_shutter_custom"))custom.invoke(target,context.get(p.thisObject),uri.invoke(null,value));
                    else material.invoke(null,context.get(p.thisObject),value,target);
                    token.set(target,value);refresh.invoke(target);((Drawable)p.thisObject).invalidateSelf();
                    Log.i("AuroraCameraCompat","street229 shutter material="+value);
                }});
                HookDiagnostics.hookMethod(clicked,new StrictHook(){@Override protected void after(MethodHookParam p)throws Throwable{
                    if(p.hasThrowable())return;Map<Object,Object> copy; synchronized(views){copy=new java.util.HashMap<>(views);}
                    for(Map.Entry<Object,Object> entry:copy.entrySet()){View view=(View)entry.getKey();if(view.isAttachedToWindow())setup.invoke(view,entry.getValue());}
                }});
            }
        };
    }
}
