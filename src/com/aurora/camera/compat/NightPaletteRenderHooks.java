package com.aurora.camera.compat;

import com.aurora.camera.diagnostics.HookDiagnostics;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** Match Photo's filter/picture-style nodes without changing Night's CV node. */
public final class NightPaletteRenderHooks {
    private NightPaletteRenderHooks(){}
    public static HookPlan resolve(Host h)throws ReflectiveOperationException{
        final String night="com.android.camera.features.mode.night.photo.NightModule";
        final Method create=h.method(night,"onRenderEngineCreate"),destroy=h.method(night,"onRenderEngineDestroy");
        final Field mode=h.field(BuildInfo.IMAGE_RENDER_BASE_OWNER,"mModuleIndex");
        final Field callback=h.field(BuildInfo.IMAGE_RENDER_BASE_OWNER,"mCallback");
        final Method engine=h.method(BuildInfo.IMAGE_RENDER_ENGINE_OWNER,BuildInfo.IMAGE_RENDER_ENGINE_METHOD);
        final Method supported=h.method(BuildInfo.IMAGE_RENDER_STYLE_OWNER,BuildInfo.IMAGE_RENDER_STYLE_METHOD);
        Class<? extends Enum> kind=h.type("Ku.d").asSubclass(Enum.class);
        final Object pictureStyle=Enum.valueOf(kind,"RENDERER_TYPE_PICTURE_STYLE");
        final Object[] filters={
                Enum.valueOf(kind,"RENDERER_SOFT_FOCUS"), Enum.valueOf(kind,"RENDERER_BLACK_SOFT"),
                Enum.valueOf(kind,"RENDERER_WHITE_SOFT"), Enum.valueOf(kind,"RENDERER_FILTER")
        };
        final Method add=h.method(BuildInfo.IMAGE_RENDER_ADD_OWNER,BuildInfo.IMAGE_RENDER_ADD_METHOD,h.type("Ku.d")),remove=h.method(BuildInfo.IMAGE_RENDER_REMOVE_OWNER,BuildInfo.IMAGE_RENDER_REMOVE_METHOD,h.type("Ku.d"));
        return new HookPlan(){
            public String id(){return "214.night-native-filter-renderers";}
            public void install(){
                HookDiagnostics.hookMethod(create,new StrictHook(){
                    @Override protected void after(MethodHookParam p)throws Throwable{
                        if(p.hasThrowable()||mode.getInt(p.thisObject)!=173)return;
                        Object owner=callback.get(p.thisObject);
                        if(owner==null)return;
                        Object render=engine.invoke(owner);
                        if(render==null)return;
                        // Updating a filter attribute does not put its node
                        // in the local preview graph. Photo also registers these nodes
                        // for its built-in soft-focus filter consumers.
                        for(Object filter:filters)add.invoke(render,filter);
                        if((Boolean)supported.invoke(null))add.invoke(render,pictureStyle);
                    }
                });
                HookDiagnostics.hookMethod(destroy,new StrictHook(){
                    @Override protected void after(MethodHookParam p)throws Throwable{
                        if(p.hasThrowable()||mode.getInt(p.thisObject)!=173)return;
                        // CaptureModule removes picture style unconditionally: global
                        // palette qualification can change before old mode teardown.
                        Object owner=callback.get(p.thisObject);
                        // Native teardown explicitly permits an already-detached
                        // callback. Match that boundary before reflective invoke.
                        if(owner==null)return;
                        Object render=engine.invoke(owner);
                        if(render==null)return;
                        for(Object filter:filters)remove.invoke(render,filter);
                        remove.invoke(render,pictureStyle);
                    }
                });
            }
        };
    }
}
