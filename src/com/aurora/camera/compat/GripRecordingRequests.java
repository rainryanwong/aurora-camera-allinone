package com.aurora.camera.compat;

import android.hardware.camera2.CaptureRequest;
import com.aurora.camera.diagnostics.HookDiagnostics;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** Keep the legend camera's bokeh role and mode when it creates a new focus request. */
public final class GripRecordingRequests {
    private GripRecordingRequests() {}

    public static HookPlan resolve(Host host) throws ReflectiveOperationException {
        Class<?> camera=host.type(BuildInfo.DIRECTOR_GRIP_FOCUS_REQUEST_OWNER);
        Method focus=host.method(camera,BuildInfo.DIRECTOR_GRIP_FOCUS_REQUEST_METHOD,int.class);
        Method request=host.method(camera,BuildInfo.DIRECTOR_GRIP_REQUEST_METHOD,int.class);
        Field state=host.field(camera,"E"), caps=host.field(camera,"D");
        Field config=host.field(state.getType(),"a"), mode=host.field(config.getType(),"K3");
        Class<?> parameters=host.type(BuildInfo.DIRECTOR_GRIP_BOKEH_ROLE_OWNER);
        Method role=host.method(parameters,BuildInfo.DIRECTOR_GRIP_BOKEH_ROLE_METHOD,
                CaptureRequest.Builder.class,caps.getType(),config.getType());
        Method bokeh=host.method(parameters,BuildInfo.DIRECTOR_GRIP_BOKEH_MODE_METHOD,
                CaptureRequest.Builder.class,caps.getType(),config.getType());
        return new HookPlan() {
            public String id(){return "legend-focus-bokeh";}
            public void install(){
                ThreadLocal<Object> cameraInFocus=new ThreadLocal<>();
                HookDiagnostics.hookMethod(focus,new StrictHook(){
                    protected void before(MethodHookParam p){
                        p.setObjectExtra("aurora.grip.previous.focus",cameraInFocus.get());
                        if((int)p.args[0]==256)cameraInFocus.set(p.thisObject);else cameraInFocus.remove();
                    }
                    protected void after(MethodHookParam p){
                        Object previous=p.getObjectExtra("aurora.grip.previous.focus");
                        if(previous==null)cameraInFocus.remove();else cameraInFocus.set(previous);
                    }
                });
                HookDiagnostics.hookMethod(request,new StrictHook(){
                    protected void after(MethodHookParam p)throws Throwable {
                        if(p.hasThrowable() || p.thisObject!=cameraInFocus.get() || (int)p.args[0]!=256)return;
                        Object settings=config.get(state.get(p.thisObject));
                        if(settings==null || mode.getInt(settings)!=256)return;
                        Object abilities=caps.get(p.thisObject);
                        role.invoke(null,p.getResult(),abilities,settings);
                        bokeh.invoke(null,p.getResult(),abilities,settings);
                    }
                });
            }
        };
    }
}
