package com.aurora.camera.compat.ev;

import com.aurora.camera.compat.Host;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import com.aurora.camera.compat.BuildInfo;

/** Four accepted AuroraBottomEv helpers, calling the original component/factory. */
public final class BottomEvPort {
    public final Class<?> modeUi,modeProtocol,entry;
    public final Method apply,menu,click,factory,peY;
    private final Method family,evX,evU,prefs,L,R,repo,get,blocked,module,J1,Z,y;
    private final Field clickVariant;
    private final int variant = Integer.parseInt(BuildInfo.BOTTOM_EV_VARIANT);
    private final int alternatives = Integer.parseInt(BuildInfo.BOTTOM_EV_ALTERNATIVES);
    private final Field lambdaCase,currentMode,context,kind,tip;

    public BottomEvPort(Host host)throws ReflectiveOperationException {
        boolean legacy = BuildInfo.LEGACY_CAMERA;
        String ev = legacy ? "r2.F0" : "r2.E0";
        modeUi=host.type(legacy ? "y3.d" : "y3.e");modeProtocol=host.type("y3.t");entry=host.type("Z4.a");
        apply=host.method(BuildInfo.BOTTOM_EV_LIST_OWNER,BuildInfo.BOTTOM_EV_LIST_METHOD,Object.class);menu=host.method(modeUi,"k");
        click=host.method(BuildInfo.BOTTOM_EV_CLICK,"onClick",host.type("android.view.View"));
        factory=host.method(BuildInfo.BOTTOM_EV_FACTORY_OWNER,BuildInfo.BOTTOM_EV_FACTORY_METHOD,host.type("android.content.Context"),int.class);
        peY=host.method("Pe.b","Y");family=host.method(BuildInfo.FV_MODE_OWNER,"l",int.class);
        evX=host.method(ev,"x",int.class);evU=legacy ? host.method(ev,"u",int.class) : null;
        prefs=host.method("g2.a","g");L=host.method(prefs.getReturnType(),"L");R=host.method(prefs.getReturnType(),"R");
        repo=host.method("g2.a","a");get=host.method("Xh.b","x",Class.class);
        blocked=host.method(ev,"t",int.class);module=host.method("y3.s","getModuleId");
        J1=host.method(legacy ? "com.android.camera.data.data.i" : "com.android.camera.data.data.g","J1");Z=host.method(legacy ? "com.android.camera.data.data.x" : "com.android.camera.data.data.v","Z");y=host.method(legacy ? "K2.g" : "K2.f","y");
        clickVariant=variant<0 ? null : host.field(BuildInfo.BOTTOM_EV_CLICK,"a");
        lambdaCase=host.field(BuildInfo.BOTTOM_EV_LIST_OWNER,"a");currentMode=host.field(BuildInfo.FV_MODE_OWNER,"a");
        context=host.field(modeUi,"a");kind=host.field(entry,"e");tip=host.field("b5.i","c");
        if(menu.getReturnType()!=ArrayList.class||factory.getReturnType()!=host.type("Z4.c")
                ||lambdaCase.getType()!=int.class||currentMode.getType()!=int.class
                ||kind.getType()!=int.class||tip.getType()!=int.class)
            throw new NoSuchMethodException("BottomEV table/factory/item contract");
        for(Method value:new Method[]{peY,family,evX,evU,L,R,blocked,J1,Z,y})if(value!=null && value.getReturnType()!=boolean.class)
            throw new NoSuchMethodException("BottomEV boolean contract "+value);
    }

    public boolean owns(int mode)throws Throwable {
        if(!(Boolean)call(family,null,mode)&&mode!=163&&mode!=162&&mode!=175&&mode!=171&&mode!=173
                &&mode!=256&&mode!=232&&mode!=227&&mode!=228)return false;
        if ((Boolean)call(peY,null)) return (Boolean)call(evX,null,mode);
        if (evU!=null) return (Boolean)call(evU,null,mode);
        return currentMode.getInt(null)!=168 && mode!=229 && (Boolean)call(evX,null,mode);
    }
    public boolean available(int mode)throws Throwable {
        if(!owns(mode))return false;
        Object data=call(prefs,null);if(!(Boolean)call(L,data)||!(Boolean)call(R,data))return false;
        Object ev=call(get,call(repo,null),blocked.getDeclaringClass());
        return ev!=null&&!(Boolean)call(blocked,ev,mode);
    }
    public boolean modeUiLambda(Object lambda,Object argument)throws IllegalAccessException {
        // Only the default mode-provider branch returns the bottom toolbar.
        int branch=lambdaCase.getInt(lambda);
        return (branch<0||branch>=alternatives)&&modeProtocol.isInstance(argument);
    }
    public boolean clickAllowed(Object listener)throws Throwable {
        if (clickVariant!=null && clickVariant.getInt(listener)!=variant) return true;
        if((Boolean)call(peY,null))return true;
        return available(currentMode.getInt(null))&&(Boolean)call(J1,null)
                &&!(Boolean)call(Z,null)&&!(Boolean)call(y,null);
    }
    public Object ensure(Object value,Object owner)throws Throwable {
        if(!modeUi.isInstance(owner))return value;
        int mode=(Integer)call(module,owner);if(!available(mode))return value;
        List<?> original=(List<?>)value;
        if(original!=null)for(Object item:original)if(entry.isInstance(item)&&kind.getInt(item)==5)return value;
        Object ev=call(factory,null,context.get(owner),mode);if(ev==null)return value;
        ArrayList<Object> result=new ArrayList<>();result.add(ev);if(original!=null)result.addAll(original);return result;
    }
    public void withoutOldTip(Object value,Object owner)throws Throwable {
        if(!owns((Integer)call(module,owner)))return;
        Iterator<?> iterator=((ArrayList<?>)value).iterator();
        while(iterator.hasNext())if(tip.getInt(iterator.next())==0xb26)iterator.remove();
    }
    public static Object call(Method method,Object receiver,Object...args)throws Throwable {
        try{return method.invoke(receiver,args);}catch(InvocationTargetException e){throw e.getCause();}
    }
}
