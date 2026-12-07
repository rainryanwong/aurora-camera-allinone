package com.aurora.camera.compat;

import com.aurora.camera.diagnostics.HookDiagnostics;

import android.view.View;
import android.util.Log;
import de.robv.android.xposed.XposedHelpers;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.lang.reflect.Proxy;

/** Native 1770 Cclock (215) and physical aperture (3392) menu contracts. */
public final class TopControls239Hooks {
    private static final int CCLOCK=215, APERTURE=3392;
    private TopControls239Hooks(){}
    public static HookPlan resolve(final Host h)throws ReflectiveOperationException{
        boolean legacy=BuildInfo.LEGACY_CAMERA;
        String menu=legacy ? "u2.y" : "u2.u";
        String dispatch=legacy ? "fk" : "mk";
        String updateTray=legacy ? "y9" : "E9";
        int title=h.field("Rh.e","cclock_format").getInt(null);
        final Method factory=h.method(BuildInfo.DIRECTOR_BUILD_ITEM_OWNER,BuildInfo.DIRECTOR_BUILD_ITEM_METHOD,int.class);
        final Method available=h.method(menu,"T",int.class,ArrayList.class);
        final Method rows=h.method(menu,"Y",ArrayList.class,boolean.class);
        final Method defaults=h.method(BuildInfo.DIRECTOR_DEFAULT_LAYOUT_OWNER,BuildInfo.DIRECTOR_DEFAULT_LAYOUT_METHOD,int.class,java.util.Optional.class);
        h.type("b5.j$a").getDeclaredConstructor();h.method("b5.j$a","a");
        h.method("R6.D","a");h.method("R6.D",dispatch,int.class);
        final Method apertureRefresh=h.method(legacy ? "U1.b" : "U1.c",legacy ? "Vg" : "ch");
        final Method tray=h.method("R6.s1","a");
        h.method("R6.s1",updateTray);
        final PhysicalApertureTopIcon physicalIcon=legacy?null:new PhysicalApertureTopIcon(h);
        final Class<?> rowType=h.type("com.android.camera.data.data.d");
        // R8 inlines every stock row constructor; reflection has no <init>.
        Class<?> unsafeType=Class.forName("sun.misc.Unsafe");
        java.lang.reflect.Field singleton=unsafeType.getDeclaredField("theUnsafe");singleton.setAccessible(true);
        final Object unsafe=singleton.get(null);
        final Method allocate=unsafeType.getDeclaredMethod("allocateInstance",Class.class);allocate.setAccessible(true);
        h.field("r2.i","b");h.field("v2.k",BuildInfo.AP_SUPPORTED);
        h.type(BuildInfo.DIRECTOR_MASTER_RESOURCE_OWNER).getDeclaredConstructor(Object.class,int.class);
        final Class<?> stateProvider=h.type("b5.i$c");
        final Method unavailableReason=h.method("r2.i",legacy ? "n" : "l");
        final Method stateMethod=Brightness273Hooks.stateCallback(stateProvider,h.type("b5.j"));
        final Set<Method> providers=new LinkedHashSet<>();
        for(String owner:BuildInfo.TOP_CONTROL_PROVIDERS.split(",")){
            // getMethod intentionally resolves the real inherited implementation.
            providers.add(h.type(owner).getMethod("e"));providers.add(h.type(owner).getMethod("l"));
        }
        if(!legacy){
            // The 2230 Pro video UI overrides the base dropdown without calling super.
            providers.add(h.type("com.android.camera.features.mode.pro.rec.a").getMethod("l"));
        }
        return new HookPlan(){
            public String id(){return "239.native-cclock-and-aperture-menu";}
            Object component(String type,boolean running)throws ClassNotFoundException{
                return XposedHelpers.callMethod(XposedHelpers.callStaticMethod(h.type("g2.a"),running?"j":"a"),"x",h.type(type));
            }
            int id(int mode)throws ClassNotFoundException{
                if(mode==162||mode==180)return (Boolean)XposedHelpers.getObjectField(component("r2.i",false),"b")?CCLOCK:0;
                if(mode==171||mode==175)return (Boolean)XposedHelpers.getObjectField(component("v2.k",true),BuildInfo.AP_SUPPORTED)?APERTURE:0;
                return 0;
            }
            Object cclock(boolean top)throws ReflectiveOperationException{
                Object builder=XposedHelpers.newInstance(h.type("b5.i$a"));
                XposedHelpers.setIntField(builder,"a",CCLOCK);XposedHelpers.setIntField(builder,"b",8388613);
                Object cc=component("r2.i",false);
                XposedHelpers.setObjectField(builder,"d",XposedHelpers.newInstance(h.type(BuildInfo.DIRECTOR_MASTER_RESOURCE_OWNER),cc,3));
                XposedHelpers.setObjectField(builder,"c",Proxy.newProxyInstance(h.loader,new Class<?>[]{stateProvider},(proxy,m,args)->{
                    if(m.getDeclaringClass()==Object.class)return Options229.objectMethod(proxy,m.getName(),args);
                    if(!m.equals(stateMethod))throw new IllegalStateException(m.toString());
                    int mode=(Integer)args[0];Object item=XposedHelpers.newInstance(h.type("b5.j$a"));
                    XposedHelpers.setIntField(item,"a",h.field("Rh.b","ic_video_cclock_menu").getInt(null));
                    XposedHelpers.setIntField(item,"e",title);
                    XposedHelpers.setBooleanField(item,"g",(Boolean)XposedHelpers.callMethod(cc,"isSwitchOn",mode));
                    XposedHelpers.setBooleanField(item,"i",!(Boolean)XposedHelpers.getObjectField(cc,"b")||(Integer)unavailableReason.invoke(cc)!=0);
                    return XposedHelpers.callMethod(item,"a");
                }));
                Object analytics=XposedHelpers.newInstance(h.type(legacy ? "O9.g" : "Jj.d"),cc,legacy ? 1 : 2);
                if(top){
                    // Top clicks invoke the native dispatcher themselves; the
                    // dropdown dispatcher does that after its separate listener.
                    XposedHelpers.setObjectField(builder,"e",(View.OnClickListener)view->{
                        @SuppressWarnings("unchecked") java.util.Optional<Object> config=(java.util.Optional<Object>)XposedHelpers.callStaticMethod(type("R6.D"),"a");
                        Log.i("AuroraTop240","top_click config=215 protocol="+config.isPresent());
                        config.ifPresent(target->XposedHelpers.callMethod(target,dispatch,CCLOCK));
                    });
                    XposedHelpers.setObjectField(builder,"f",analytics);
                }else XposedHelpers.setObjectField(builder,"e",analytics);
                return XposedHelpers.newInstance(h.type("b5.i"),builder);
            }
            ArrayList<Integer> dropdownWithoutBlanks(List<Integer> chosen){
                ArrayList<Integer> result=new ArrayList<>();
                for(int i=0;i<chosen.size();i++){
                    int token=chosen.get(i);
                    if(i<6||token!=216)result.add(token);
                }
                return result;
            }
            Class<?> type(String name){try{return h.type(name);}catch(ClassNotFoundException failure){throw new IllegalStateException(failure);}}
            void migrate(Object menu,int mode,int token){
                String key=(String)XposedHelpers.callMethod(menu,"getKey",mode)+(token==CCLOCK?"_aurora_controls240b":"_aurora_controls239");
                Object parent=XposedHelpers.getObjectField(menu,"mParentDataItem");
                if((Boolean)XposedHelpers.callMethod(parent,"f",key))return;
                @SuppressWarnings("unchecked") List<Integer> saved=(List<Integer>)XposedHelpers.callMethod(menu,"U",mode);
                if(saved.isEmpty())return;
                ArrayList<Integer> updated=token==CCLOCK?dropdownWithoutBlanks(saved):new ArrayList<>(saved);
                if(!updated.contains(token)){updated.add(token);XposedHelpers.callMethod(menu,"Y",updated,false);}
                else if(!updated.equals(saved))XposedHelpers.callMethod(menu,"Y",updated,false);
                XposedHelpers.callMethod(parent,"g");XposedHelpers.callMethod(parent,"r",key,"done");XposedHelpers.callMethod(parent,"c");
            }
            public void install(){
                if(physicalIcon!=null)physicalIcon.install();
                HookDiagnostics.hookMethod(apertureRefresh,new StrictHook(){@Override protected void after(MethodHookParam p)throws Throwable{
                    if(p.hasThrowable())return;
                    Object global=XposedHelpers.callStaticMethod(type("g2.a"),"g");
                    int mode=(Integer)XposedHelpers.callMethod(global,"D",XposedHelpers.getObjectField(global,"u"));
                    if(mode==171||mode==175){
                        @SuppressWarnings("unchecked") java.util.Optional<Object> panel=(java.util.Optional<Object>)tray.invoke(null);
                        panel.ifPresent(owner->XposedHelpers.callMethod(owner,updateTray));
                    }
                }});
                HookDiagnostics.hookMethod(factory,new StrictHook(){@Override protected void before(MethodHookParam p)throws Throwable{
                    if((Integer)p.args[0]==CCLOCK)p.setResult(cclock(true));
                }});
                HookDiagnostics.hookMethod(defaults,new StrictHook(){@Override protected void after(MethodHookParam p)throws Throwable{
                    if(p.hasThrowable())return;int mode=(Integer)p.args[0];if((mode!=162&&mode!=180)||id(mode)!=CCLOCK)return;
                    @SuppressWarnings("unchecked") List<Integer> previous=(List<Integer>)p.getResult();
                    ArrayList<Integer> result=dropdownWithoutBlanks(previous);if(!result.contains(CCLOCK))result.add(CCLOCK);p.setResult(result);
                }});
                StrictHook provider=new StrictHook(){@Override protected void after(MethodHookParam p)throws Throwable{
                    if(p.hasThrowable())return;
                    int mode=(Integer)XposedHelpers.callMethod(p.thisObject,"getModuleId"),token=id(mode);if(token==0)return;
                    // e() supplies the native default top layout. 215 belongs in
                    // l()'s dropdown until the user explicitly drags it to the top.
                    if(token==CCLOCK&&p.method.getName().equals("e"))return;
                    @SuppressWarnings("unchecked") List<Object> previous=(List<Object>)p.getResult();
                    ArrayList<Object> result=new ArrayList<>(previous);
                    for(Object row:result)if((Integer)XposedHelpers.getObjectField(row,"c")==token)return;
                    result.add(token==CCLOCK?cclock(false):factory.invoke(null,APERTURE));p.setResult(result);
                }};
                for(Method method:providers)HookDiagnostics.hookMethod(method,provider);
                HookDiagnostics.hookMethod(available,new StrictHook(){@Override protected void before(MethodHookParam p)throws Throwable{
                    int mode=(Integer)p.args[0];
                    @SuppressWarnings("unchecked") ArrayList<Integer> values=(ArrayList<Integer>)p.args[1];
                    if((mode==162||mode==180)&&values.contains(223)
                            &&(Integer)XposedHelpers.getObjectField(p.thisObject,"mCurrentMode")==mode){
                        // Older Compat versions removed 223 from the saved layout.
                        // Append it in the menu without displacing pinned controls.
                        @SuppressWarnings("unchecked") List<Integer> saved=(List<Integer>)XposedHelpers.callMethod(p.thisObject,"U",mode);
                        if(!saved.isEmpty()&&!saved.contains(223)){
                            List<Integer> restored=new ArrayList<>(saved);
                            while(restored.size()<6)restored.add(216);
                            restored.add(223);
                            XposedHelpers.callMethod(p.thisObject,"Y",restored,false);
                        }
                    }
                    int token=id(mode);if(token==0)return;
                    if(!values.contains(token))values.add(token);migrate(p.thisObject,mode,token);
                }});
                HookDiagnostics.hookMethod(rows,new StrictHook(){@Override protected void before(MethodHookParam p)throws Throwable{
                    int mode=(Integer)XposedHelpers.getObjectField(p.thisObject,"mCurrentMode");if(mode!=162&&mode!=180)return;
                    @SuppressWarnings("unchecked") List<Integer> chosen=(List<Integer>)p.args[0];
                    ArrayList<Integer> clean=dropdownWithoutBlanks(chosen);
                    // Editor cancel/restore can replay a snapshot captured before
                    // T() migrated it. Keep the new supported option available.
                    if(id(mode)==CCLOCK&&!clean.contains(CCLOCK))clean.add(CCLOCK);
                    if(!clean.equals(chosen))Log.i("AuroraTop240","complete_video_rows mode="+mode+" before="+chosen+" after="+clean);p.args[0]=clean;
                }@Override protected void after(MethodHookParam p)throws Throwable{
                    if(p.hasThrowable())return;
                    int mode=(Integer)XposedHelpers.getObjectField(p.thisObject,"mCurrentMode");if(mode!=162&&mode!=180)return;
                    @SuppressWarnings("unchecked") List<Integer> chosen=(List<Integer>)p.args[0];if(!chosen.contains(CCLOCK))return;
                    @SuppressWarnings("unchecked") List<Object> items=(List<Object>)XposedHelpers.getObjectField(p.thisObject,"mItems");
                    for(Object row:items)if("215".equals(XposedHelpers.getObjectField(row,"r")))return;
                    Object row=allocate.invoke(unsafe,rowType);
                    for(String name:new String[]{"c","d","e","f","g","i","k","l"})XposedHelpers.setIntField(row,name,-1);
                    XposedHelpers.setObjectField(row,"r","215");
                    XposedHelpers.setIntField(row,"c",h.field("Rh.b","ic_video_cclock_menu").getInt(null));
                    XposedHelpers.setIntField(row,"l",title);
                    // j is a Lottie raw resource, not an activated-state icon.
                    XposedHelpers.setIntField(row,"j",0);
                    @SuppressWarnings("unchecked") List<Integer> normalized=(List<Integer>)XposedHelpers.callStaticMethod(h.type(menu),"c0",p.args[0]);
                    items.add(Math.min(normalized.indexOf(CCLOCK),items.size()),row);
                    ArrayList<String> descriptions=new ArrayList<>();for(Object item:items)descriptions.add(XposedHelpers.getObjectField(item,"r")+":icon="+XposedHelpers.getObjectField(item,"c")+":anim="+XposedHelpers.getObjectField(item,"j"));
                    Log.i("AuroraTop240","editor_rows mode="+mode+" chosen="+chosen+" rows="+descriptions);
                }});
            }
        };
    }
}
