package com.aurora.camera.compat;

import com.aurora.camera.diagnostics.HookDiagnostics;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

/** Restore the accepted street beauty choices and the two native top-menu rows. */
public final class GripStreetMenus {
    private GripStreetMenus(){}
    private static class Frame {
        final Frame previous;
        boolean touched;
        Frame(Frame previous){this.previous=previous;}
    }
    private static void restore(ThreadLocal<Frame> local){
        Frame previous=local.get().previous;if(previous==null)local.remove();else local.set(previous);
    }
    private static void insert(List<Object> list,int at,int id,Field itemId,Method factory)throws ReflectiveOperationException{
        for(Object item:list)if(itemId.getInt(item)==id)return;
        list.add(Math.min(at,list.size()),factory.invoke(null,id));
    }
    public static HookPlan resolve(Host h)throws ReflectiveOperationException{
        Class<?> beauty=h.type(BuildInfo.DIRECTOR_GRIP_BEAUTY_INIT_OWNER);
        Method initialize=h.method(beauty,BuildInfo.DIRECTOR_GRIP_BEAUTY_INIT_METHOD,h.type(BuildInfo.GRIP_BEAUTY_ARGUMENT));
        Method visible=h.method(beauty,BuildInfo.DIRECTOR_GRIP_BEAUTY_READY_METHOD), row=h.method(beauty,"H");
        Method rows=h.method(beauty,BuildInfo.DIRECTOR_GRIP_BEAUTY_ROWS_METHOD);
        Method select=h.method(beauty,BuildInfo.DIRECTOR_GRIP_BEAUTY_APPLY_METHOD,int.class,List.class,String.class);
        Field enabled=h.field(beauty,BuildInfo.GRIP_BEAUTY_ENABLED),wide=h.field(beauty,BuildInfo.GRIP_BEAUTY_WIDE),panel=h.field(beauty,"i");
        Field mode=h.field("com.android.camera.data.data.c","mCurrentMode"),items=h.field("com.android.camera.data.data.c","mItems");
        Field token=h.field("com.android.camera.data.data.d","r");
        Method repository=h.method("g2.a","j"), component=h.method("Xh.b","x",Class.class);
        Method board=h.method(BuildInfo.DIRECTOR_GRIP_STREET_INIT_OWNER,BuildInfo.DIRECTOR_GRIP_STREET_INIT_METHOD);
        Method boardMode=h.method(BuildInfo.DIRECTOR_GRIP_STREET_MODE_OWNER,BuildInfo.DIRECTOR_GRIP_STREET_MODE_METHOD);
        Method street=h.method("com.android.camera.features.mode.street.a","l");
        Method supportA=h.method(BuildInfo.GRIP_STREET_SUPPORT_A,"c"),supportB=h.method(BuildInfo.GRIP_STREET_SUPPORT_B,"c");
        Method legend=h.method("T3.b","l"),night=h.method("b4.a","l");
        Method touch=h.method(BuildInfo.DIRECTOR_GRIP_NIGHT_APERTURE_OWNER,BuildInfo.DIRECTOR_GRIP_NIGHT_APERTURE_METHOD);
        Method factory=h.method(BuildInfo.DIRECTOR_BUILD_ITEM_OWNER,BuildInfo.DIRECTOR_BUILD_ITEM_METHOD,int.class);
        Field id=h.field(factory.getReturnType(),"c");
        Class<?> aperture=h.type("v2.k"); Field available=h.field(aperture,BuildInfo.AP_SUPPORTED);
        return new HookPlan(){
            public String id(){return "street-shine-and-top-menu";}
            public void install(){
                ThreadLocal<Frame> streetRows=new ThreadLocal<>(),nightRows=new ThreadLocal<>();
                HookDiagnostics.hookMethod(street,new StrictHook(){
                    protected void before(MethodHookParam p){streetRows.set(new Frame(streetRows.get()));}
                    protected void after(MethodHookParam p){restore(streetRows);}
                });
                StrictHook supports=new StrictHook(){
                    protected void before(MethodHookParam p)throws Throwable{
                        if(streetRows.get()!=null)p.setResult(visible.invoke(component.invoke(repository.invoke(null),beauty)));
                    }
                };
                HookDiagnostics.hookMethod(supportA,supports);HookDiagnostics.hookMethod(supportB,supports);
                HookDiagnostics.hookMethod(initialize,new StrictHook(){
                    @SuppressWarnings("unchecked") protected void after(MethodHookParam p)throws Throwable{
                        Object owner=p.thisObject;
                        if(p.hasThrowable()||mode.getInt(owner)!=225||enabled.getBoolean(owner))return;
                        enabled.setBoolean(owner,true);((List<Object>)items.get(owner)).add(row.invoke(null));
                        panel.setInt(owner,wide.getBoolean(owner)?4:6);
                    }
                });
                HookDiagnostics.hookMethod(board,new StrictHook(){
                    protected void before(MethodHookParam p)throws Throwable{
                        if((int)boardMode.invoke(p.thisObject)!=225)return;
                        Object data=component.invoke(repository.invoke(null),beauty);
                        List<?> list=(List<?>)rows.invoke(data);
                        select.invoke(data,8,list,token.get(list.get(0)));
                    }
                });
                HookDiagnostics.hookMethod(legend,new StrictHook(){
                    @SuppressWarnings("unchecked") protected void after(MethodHookParam p)throws Throwable{
                        if(!p.hasThrowable()&&available.getBoolean(component.invoke(repository.invoke(null),aperture)))
                            insert((List<Object>)p.getResult(),4,3392,id,factory);
                    }
                });
                HookDiagnostics.hookMethod(night,new StrictHook(){
                    protected void before(MethodHookParam p){nightRows.set(new Frame(nightRows.get()));}
                    @SuppressWarnings("unchecked") protected void after(MethodHookParam p)throws Throwable{
                        boolean touched=nightRows.get().touched;restore(nightRows);
                        if(touched&&!p.hasThrowable())insert((List<Object>)p.getResult(),0,2855,id,factory);
                    }
                });
                HookDiagnostics.hookMethod(touch,new StrictHook(){
                    protected void after(MethodHookParam p){if(!p.hasThrowable()&&nightRows.get()!=null)nightRows.get().touched=true;}
                });
            }
        };
    }
}
