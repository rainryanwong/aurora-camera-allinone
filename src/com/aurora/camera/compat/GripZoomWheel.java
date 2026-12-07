package com.aurora.camera.compat;

import android.util.Range;
import com.aurora.camera.compat.gripmenu.GripPolicy;
import com.aurora.camera.diagnostics.HookDiagnostics;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Optional;

public final class GripZoomWheel {
    private GripZoomWheel() {}

    private static final class Frame {
        final Frame previous;
        final Object owner;
        final int mode;
        boolean preserveRatio;
        Frame(Frame previous,Object owner,int mode){this.previous=previous;this.owner=owner;this.mode=mode;}
    }
    private static Frame push(ThreadLocal<Frame> stack,Object owner,int mode) {
        Frame frame=new Frame(stack.get(),owner,mode);stack.set(frame);return frame;
    }
    private static void pop(ThreadLocal<Frame> stack){
        Frame prior=stack.get().previous;if(prior==null)stack.remove();else stack.set(prior);
    }
    private static StrictHook scope(ThreadLocal<Frame> stack,int modePosition){
        return new StrictHook(){
            protected void before(MethodHookParam p){push(stack,p.thisObject,modePosition<0?0:(int)p.args[modePosition]);}
            protected void after(MethodHookParam p){pop(stack);}
        };
    }

    public static HookPlan resolve(Host h)throws ReflectiveOperationException{
        Class<?> sliderType=h.type(BuildInfo.DIRECTOR_GRIP_SLIDER_OWNER);
        Method slider=h.method(sliderType,BuildInfo.DIRECTOR_GRIP_SLIDER_METHOD,int.class,int.class,boolean.class);
        Field controller=h.field(sliderType,"b");
        Class<?> stopsType=h.type(BuildInfo.DIRECTOR_GRIP_STOPS_OWNER);
        Method stops=h.method(stopsType,BuildInfo.DIRECTOR_GRIP_STOPS_METHOD,int.class);
        Field values=h.field(stopsType,"a");
        Method sanitize=h.method(BuildInfo.DIRECTOR_GRIP_SANITIZE_OWNER,BuildInfo.DIRECTOR_GRIP_SANITIZE_METHOD,ArrayList.class);
        Method running=h.method("g2.a","g"),front=h.method(running.getReturnType(),"N");
        Method protocol=h.method(BuildInfo.DIRECTOR_GRIP_RANGE_OWNER,"a");
        Method supported=h.method(BuildInfo.DIRECTOR_GRIP_RANGE_OWNER,BuildInfo.DIRECTOR_GRIP_RANGE_METHOD);
        Field fallback=h.field("h9.b","a");
        Method key=h.method(BuildInfo.DIRECTOR_GRIP_KEY_ZOOM_OWNER,BuildInfo.DIRECTOR_GRIP_KEY_ZOOM_METHOD,
                int.class,h.type(BuildInfo.PRO_MODULE),boolean.class,boolean.class);
        Method segmented=h.method(BuildInfo.LENS_ROUTE_ZOOM_STOPS_OWNER,"r1",int.class);
        Class<?> consumer=h.type(BuildInfo.DIRECTOR_GRIP_ACCEPT_OWNER);
        Method accept=h.method(consumer,"accept",Object.class);
        Field mode=h.field(consumer,"d");
        Method selected=h.method(BuildInfo.DIRECTOR_GRIP_RATIO_OWNER,BuildInfo.DIRECTOR_GRIP_RATIO_METHOD,int.class);
        Method reset=h.method(BuildInfo.DIRECTOR_GRIP_FEATURE_OWNER,BuildInfo.DIRECTOR_GRIP_FEATURE_METHOD,int.class);
        return new HookPlan(){
            public String id(){return "grip-zoom-wheel";}
            public void install(){
                ThreadLocal<Frame> inStops=new ThreadLocal<>(),inSlider=new ThreadLocal<>(),inKey=new ThreadLocal<>(),inAccept=new ThreadLocal<>();
                HookDiagnostics.hookMethod(slider,scope(inSlider,0));
                HookDiagnostics.hookMethod(stops,new StrictHook(){
                    protected void before(MethodHookParam p){push(inStops,p.thisObject,(int)p.args[0]);}
                    @SuppressWarnings("unchecked") protected void after(MethodHookParam p)throws Throwable{
                        int current=inStops.get().mode;pop(inStops);
                        if(p.hasThrowable() || !GripPolicy.stopMode(current) || (boolean)front.invoke(running.invoke(null)))return;
                        ArrayList<Float> list=(ArrayList<Float>)values.get(p.thisObject);
                        if(list==null || !list.contains(1f))return;
                        Optional<?> active=(Optional<?>)protocol.invoke(null);
                        Range<Float> range=(Range<Float>)(active.isPresent()?supported.invoke(active.get()):fallback.get(null));
                        GripPolicy.addStops(list,current,false,range::contains);
                    }
                });
                HookDiagnostics.hookMethod(sanitize,new StrictHook(){
                    @SuppressWarnings("unchecked") protected void after(MethodHookParam p)throws Throwable{
                        Frame frame=inSlider.get();
                        if(frame!=null && inStops.get()==null && !p.hasThrowable() && values.get(controller.get(frame.owner))==p.args[0])
                            LensRouteHooks.completeProStops((ArrayList<Float>)p.args[0],frame.mode);
                    }
                });
                HookDiagnostics.hookMethod(key,scope(inKey,-1));
                HookDiagnostics.hookMethod(segmented,new StrictHook(){
                    protected void before(MethodHookParam p){if(inKey.get()!=null && (int)p.args[0]==175)p.setResult(false);}
                });
                HookDiagnostics.hookMethod(accept,new StrictHook(){
                    protected void before(MethodHookParam p)throws IllegalAccessException{push(inAccept,p.thisObject,mode.getInt(p.thisObject));}
                    protected void after(MethodHookParam p){pop(inAccept);}
                });
                HookDiagnostics.hookMethod(selected,new StrictHook(){
                    protected void after(MethodHookParam p){
                        Frame frame=inAccept.get();if(frame==null || p.hasThrowable() || !GripPolicy.stopMode(frame.mode))return;
                        float ratio=(float)p.getResult();frame.preserveRatio=ratio==1f || ratio==1.2f || ratio==1.5f;
                    }
                });
                HookDiagnostics.hookMethod(reset,new StrictHook(){
                    protected void before(MethodHookParam p){
                        Frame frame=inAccept.get();if(frame!=null && frame.preserveRatio && frame.mode==(int)p.args[0])p.setResult(false);
                    }
                });
            }
        };
    }
}
