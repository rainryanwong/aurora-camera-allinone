package com.aurora.camera.compat.filter;

import com.aurora.camera.diagnostics.HookDiagnostics;

import com.aurora.camera.compat.BuildInfo;
import com.aurora.camera.compat.Host;
import com.aurora.camera.compat.StrictHook;
import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;

/** Register the existing native PictureStyle attribute in the same main preview graph. */
public final class CamStylePreview249 {
    private final Method controller,add,write;
    private final Field mainEngine;
    private final Object picture;
    private final FilterWorkspace215 workspace;
    public CamStylePreview249(Host h,FilterWorkspace215 workspace)throws ReflectiveOperationException {
        this.workspace=workspace;
        controller=h.method("com.xiaomi.camera.effect.EffectController","u");mainEngine=h.field("com.xiaomi.camera.effect.EffectController","V");
        Class<?> renderNode=h.type("Ku.d");
        picture=Enum.valueOf(renderNode.asSubclass(Enum.class),"RENDERER_TYPE_PICTURE_STYLE");
        add=h.method(BuildInfo.FR_ADD_OWNER,BuildInfo.FR_ADD_METHOD,renderNode);
        write=h.method(BuildInfo.FR_WRITE_OWNER,BuildInfo.FR_WRITE_METHOD,renderNode,Object[].class);
    }
    public Object pictureNode(){return picture;}
    private boolean eligible(Object engine)throws ReflectiveOperationException {
        if(workspace.currentMode()!=163||workspace.frontFacing())return false;
        Object reference=mainEngine.get(controller.invoke(null));
        if(!(reference instanceof WeakReference)||((WeakReference<?>)reference).get()!=engine)return false;
        Object owner=workspace.obtain.invoke(workspace.provider.invoke(null),workspace.rear);
        CamStyleAccess260.lock();try{
        Object loaded=workspace.rawList.get(owner);if(!(loaded instanceof List))return false;
        for(Object row:(List<?>)loaded)if(workspace.selected.getBoolean(row)&&!(Boolean)workspace.isOriginal.invoke(row))return true;
        return false;
        }finally{CamStyleAccess260.unlock();}
    }
    public void install(){
        HookDiagnostics.hookMethod(write,new StrictHook(){@Override protected void after(MethodHookParam p)throws Throwable{
            if(p.hasThrowable()||p.args[0]!=picture)return;
            Object[] values=(Object[])p.args[1];if((Integer)values[0]<=0&&(Integer)values[8]<=0)return;
            if(!eligible(p.thisObject))return;
            // W0 already assigns the native attribute. V0 only adds that cached
            // renderer to H; its GL runnable has an identity contains guard.
            Object renderer=add.invoke(p.thisObject,picture);
            if(renderer==null)throw new IllegalStateException("249 native PictureStyle renderer factory returned null");
        }});
    }
}
