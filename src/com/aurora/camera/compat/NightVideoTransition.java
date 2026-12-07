package com.aurora.camera.compat;

import com.aurora.camera.diagnostics.HookDiagnostics;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** Discard queued mode-switch draws after the renderer disposed its GL objects. */
final class NightVideoTransition {
    private final Method draw;
    private final Field kind,preview,animation,attached;
    private final Object moduleSwitch;

    NightVideoTransition(Host h)throws ReflectiveOperationException{
        draw=h.method(BuildInfo.NIGHT_FRAME_DRAW_OWNER,BuildInfo.NIGHT_FRAME_DRAW_METHOD);
        kind=h.field(BuildInfo.NIGHT_FRAME_KIND_OWNER,BuildInfo.NIGHT_FRAME_KIND_METHOD);
        preview=h.field(BuildInfo.NIGHT_FRAME_PREVIEW_OWNER,BuildInfo.NIGHT_FRAME_PREVIEW_METHOD);
        animation=h.field(BuildInfo.NIGHT_FRAME_ANIMATION_OWNER,BuildInfo.NIGHT_FRAME_ANIMATION_METHOD);
        attached=h.field(BuildInfo.NIGHT_FRAME_ATTACHED_OWNER,BuildInfo.NIGHT_FRAME_ATTACHED_METHOD);
        Object target=null;
        for(Object value:kind.getType().getEnumConstants())
            if(((Enum<?>)value).name().equals("ANIMATION_MODULE_SWITCH"))target=value;
        if(target==null)throw new NoSuchFieldException("ANIMATION_MODULE_SWITCH");
        moduleSwitch=target;
    }
    void install(){
        HookDiagnostics.hookMethod(draw,new StrictHook(){
            @Override protected void before(MethodHookParam p)throws IllegalAccessException{
                if(kind.get(p.thisObject)!=moduleSwitch)return;
                Object renderer=preview.get(p.thisObject);
                if(renderer==null)return;
                Object effect=animation.get(renderer);
                if(effect!=null&&!attached.getBoolean(effect)){
                    p.setResult(null);
                    p.setObjectExtra("night.video.detached",Boolean.TRUE);
                }
            }
            @Override protected boolean countsAsRun(MethodHookParam p){return Boolean.TRUE.equals(p.getObjectExtra("night.video.detached"));}
        });
    }
}
