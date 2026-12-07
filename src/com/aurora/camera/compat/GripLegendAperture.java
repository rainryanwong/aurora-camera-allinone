package com.aurora.camera.compat;

import android.view.MotionEvent;
import com.aurora.camera.diagnostics.HookDiagnostics;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;

/** Extend the native aperture wheel action to the Legend camera (mode 256). */
public final class GripLegendAperture {
    private static final int MODE=256;
    private final Method wheel,current,mode,manager,lookup,running,control,selector,top,bottom,registered,alert;
    private final Method currentValue,nextValue,valid,message,setValue,show;
    private final Class<?> aperture,menu;
    private final Constructor<?> enabled,busy,hide,apply,refresh,hint;
    private final int enableArg,busyArg,hideArg,applyArg,refreshArg,hintArg;

    private GripLegendAperture(Host h)throws ReflectiveOperationException{
        Class<?> keys=h.type(BuildInfo.DIRECTOR_GRIP_AP_WHEEL_OWNER);
        wheel=h.method(keys,BuildInfo.DIRECTOR_GRIP_AP_WHEEL_METHOD,MotionEvent.class,boolean.class,String.class);
        current=h.method(keys,BuildInfo.DIRECTOR_GRIP_AP_MODULE_METHOD);
        Class<?> module=h.type(BuildInfo.PRO_MODULE);
        mode=h.method(module,"getModuleIndex");manager=h.method(module,"getApertureManager");
        lookup=h.method("Xh.b","x",Class.class);running=h.method("g2.a","j");
        menu=h.type("r2.o0");aperture=h.type("v2.k");
        control=h.method("R6.a1","a");selector=h.method("R6.s1","a");top=h.method("R6.o1","a");
        bottom=h.method("R6.m1","b");registered=h.method("R6.D","a");alert=h.method("R6.m1","a");
        currentValue=h.method(aperture,"A",int.class);nextValue=h.method("com.android.camera.data.data.c","getComponentNextValue",int.class,boolean.class);
        valid=h.method(aperture,"J");message=h.method(aperture,"C");setValue=h.method("com.android.camera.data.data.c","setComponentValue",int.class,String.class);
        show=h.method(BuildInfo.DIRECTOR_GRIP_AP_MESSAGE_OWNER,BuildInfo.DIRECTOR_GRIP_AP_MESSAGE_METHOD,int.class,String.class,long.class);
        enabled=ctor(h,BuildInfo.GRIP_AP_ENABLED,int.class);busy=ctor(h,BuildInfo.GRIP_AP_BUSY,int.class);
        hide=ctor(h,BuildInfo.GRIP_AP_HIDE,int.class,byte.class);apply=ctor(h,BuildInfo.GRIP_AP_APPLY,String.class,int.class);
        refresh=ctor(h,BuildInfo.GRIP_AP_REFRESH,int.class);
        hint=BuildInfo.GRIP_AP_OLD_HINT?ctor(h,BuildInfo.GRIP_AP_HINT,int.class,int.class,Object.class):ctor(h,BuildInfo.GRIP_AP_HINT,aperture,int.class);
        enableArg=Integer.parseInt(BuildInfo.GRIP_AP_ENABLED_ARG);busyArg=Integer.parseInt(BuildInfo.GRIP_AP_BUSY_ARG);
        hideArg=Integer.parseInt(BuildInfo.GRIP_AP_HIDE_ARG);applyArg=Integer.parseInt(BuildInfo.GRIP_AP_APPLY_ARG);
        refreshArg=Integer.parseInt(BuildInfo.GRIP_AP_REFRESH_ARG);hintArg=Integer.parseInt(BuildInfo.GRIP_AP_HINT_ARG);
    }
    private static Constructor<?> ctor(Host h,String name,Class<?>... args)throws ReflectiveOperationException{
        Constructor<?> c=h.type(name).getDeclaredConstructor(args);c.setAccessible(true);return c;
    }
    private static class Wheel {
        final Wheel prior;final Object owner;final boolean positive;boolean applied;
        Wheel(Wheel prior,Object owner,boolean positive){this.prior=prior;this.owner=owner;this.positive=positive;}
    }
    public static HookPlan resolve(Host host)throws ReflectiveOperationException{
        GripLegendAperture wheel=new GripLegendAperture(host);
        return new HookPlan(){
            public String id(){return "legend-aperture-grip-wheel";}
            public void install(){wheel.install();}
        };
    }
    private void install(){
        ThreadLocal<Wheel> active=new ThreadLocal<>();
        HookDiagnostics.hookMethod(wheel,new StrictHook(){
            protected void before(MethodHookParam p){active.set(new Wheel(active.get(),p.thisObject,(boolean)p.args[1]));}
            protected void after(MethodHookParam p){Wheel prior=active.get().prior;if(prior==null)active.remove();else active.set(prior);}
        });
        HookDiagnostics.hookMethod(lookup,new StrictHook(){
            protected void after(MethodHookParam p)throws Throwable{
                Wheel event=active.get();
                if(p.hasThrowable()||event==null||event.applied||p.args[0]!=menu)return;
                Optional<?> activeModule=(Optional<?>)current.invoke(event.owner);
                if(!activeModule.isPresent()||(int)mode.invoke(activeModule.get())!=MODE)return;
                event.applied=true;change(activeModule.get(),event.positive);
            }
        });
    }
    @SuppressWarnings("unchecked") private static boolean test(Method protocol,Constructor<?> action,int arg)throws ReflectiveOperationException{
        Optional<Object> channel=(Optional<Object>)protocol.invoke(null);
        return (Boolean)channel.map((Function<Object,Object>)action.newInstance(arg)).orElse(false);
    }
    @SuppressWarnings("unchecked") private static void deliver(Method protocol,Object action)throws ReflectiveOperationException{
        ((Optional<Object>)protocol.invoke(null)).ifPresent((Consumer<Object>)action);
    }
    private void change(Object module,boolean positive)throws ReflectiveOperationException{
        if(!test(control,enabled,enableArg)||manager.invoke(module)==null||test(selector,busy,busyArg))return;
        Object component=lookup.invoke(running.invoke(null),aperture);
        String before=String.valueOf((float)currentValue.invoke(component,MODE));
        String next=(String)nextValue.invoke(component,MODE,positive);
        if(!(boolean)valid.invoke(component)){
            String reason=(String)message.invoke(component);Object ui=bottom.invoke(null);
            if(ui!=null && reason!=null && !reason.isEmpty()){
                deliver(top,hide.newInstance(hideArg,(byte)0));show.invoke(ui,0,reason,3000L);
            }
            return;
        }
        if(next!=null&&!next.equals(before)){
            setValue.invoke(component,MODE,next);
            deliver(registered,apply.newInstance(next,applyArg));
            deliver(top,refresh.newInstance(refreshArg));
        }
        if(!((Optional<?>)selector.invoke(null)).isPresent())
            deliver(alert,BuildInfo.GRIP_AP_OLD_HINT?hint.newInstance(MODE,hintArg,component):hint.newInstance(component,MODE));
    }
}
