package com.aurora.camera.compat.style;

import com.aurora.camera.compat.BuildInfo;
import com.aurora.camera.compat.Host;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;

/** Fixed, eagerly resolved stock-1770 links for F25. No discovery/fallback. */
public final class StyleRuntime {
    public final Host host;
    private final Map<String, Method> methods = new HashMap<>();
    private final Map<String, Field> fields = new HashMap<>();
    private final Map<String, Constructor<?>> constructors = new HashMap<>();
    private Object unsafe;
    private Method allocate;

    private StyleRuntime(Host host) throws ReflectiveOperationException {
        this.host = host;
        link("repo.a","g2.a","a",BuildInfo.NS_REPOSITORY);
        link("repo.get","Xh.b","x","java.lang.Object","java.lang.Class");
        field("fragment.mode",BuildInfo.WS_FRAGMENT,"mCurrentMode","int");
    }

    public static StyleRuntime forStyle(Host host) throws ReflectiveOperationException {
        StyleRuntime runtime = new StyleRuntime(host);
        runtime.bindStyle();
        return runtime;
    }

    public static StyleRuntime forAi(Host host) throws ReflectiveOperationException {
        StyleRuntime runtime = new StyleRuntime(host);
        runtime.bindAi();
        return runtime;
    }

    private void bindStyle() throws ReflectiveOperationException {
        link("style.init",BuildInfo.NS_INIT_OWNER,BuildInfo.NS_INIT_METHOD,"void",BuildInfo.NS_INPUT);
        link("style.default","r2.m","getDefaultValue","java.lang.String","int");
        link("style.value","r2.m","getComponentValue","java.lang.String","int");
        link("style.set","r2.m","setComponentValue","void","int","java.lang.String");
        link("style.empty","com.android.camera.data.data.c","isEmpty","boolean");
        link("style.supported","r2.m","w","boolean");
        link("style.active","r2.m","t","boolean","int");
        link("style.o",BuildInfo.NS_ICON_OWNER,BuildInfo.NS_ICON_METHOD,"int");
        link("style.p","r2.m","p","int","java.lang.String");
        link("style.r","r2.m","r","int","java.lang.String");
        link("style.icon","r2.m","q","int","int","java.lang.String");
        link("cap.resources","l9.h","E2","boolean","l9.g");
        link("raw",BuildInfo.NS_RAW_OWNER,BuildInfo.NS_RAW_METHOD,"boolean","int");
        link("ultraRaw",BuildInfo.NS_ULTRA_OWNER,BuildInfo.NS_ULTRA_METHOD,"boolean","int","l9.g");
        link("fragment.string","androidx.fragment.app.Fragment","getString","java.lang.String","int");
        link("context.string","android.content.Context","getString","java.lang.String","int");
        link("dropdown.bind",BuildInfo.NS_DROPDOWN_OWNER,BuildInfo.NS_DROPDOWN_METHOD,"java.lang.Object","java.lang.Object");
        link("editor.item",BuildInfo.NS_EDITOR_OWNER,BuildInfo.NS_EDITOR_METHOD,BuildInfo.NS_UNIT,BuildInfo.NS_EDITOR_OWNER,"java.util.List","r2.m");
        link("style.view","p5.u","initView","void","android.view.View");
        link("preview","m6.n","m","int","boolean");
        field("mode","com.android.camera.data.data.c","mCurrentMode","int");
        field("items","com.android.camera.data.data.c","mItems","java.util.List");
        field("cap","r2.m","b","l9.g");
        field("style.portrait","r2.m","c","boolean");
        for(String n:new String[]{"c","g","h","j"})field("item."+n,"com.android.camera.data.data.d",n,"int");
        field("input.mode",BuildInfo.NS_INPUT,"a","int");
        field("input.front",BuildInfo.NS_INPUT,"b","int");
        field("input.cap",BuildInfo.NS_INPUT,"c","l9.g");
        field("item.value","com.android.camera.data.data.d","r","java.lang.String");
        field("item.title","com.android.camera.data.data.d","l","int");
        field("item.text","com.android.camera.data.data.d","o","java.lang.String");
        field("style.component","p5.u","b","com.android.camera.data.data.c");
        field("dropdown.owner",BuildInfo.NS_DROPDOWN_OWNER,"b","java.lang.Object");
        field("editor.cap","com.android.camera.data.data.c","mCapabilities","l9.g");
        field("preview.state","m6.n","E","m6.n$a");
        field("preview.mode","m6.n$a","d","int");
        field("preview.front","m6.n$a","l","int");
    }

    private void bindAi() throws ReflectiveOperationException {
        link("repo.g","g2.a","g",BuildInfo.AM_PREFS);
        link("repo.j","g2.a","j",BuildInfo.AM_RUNNING);
        link("prefs.bool","Xh.a","h","boolean","java.lang.String","boolean");
        link("property.bool","miuix.core.util.SystemProperties","getBoolean","boolean","java.lang.String","boolean");
        link("settings.add","com.android.camera.fragment.settings.CameraAdvancePreferenceFragment","addCurrentPreferences","void");
        link("fragment.activity","androidx.fragment.app.Fragment","requireActivity","androidx.fragment.app.m");
        link("fragment.resources","androidx.fragment.app.Fragment","getResources","android.content.res.Resources");
        link("pref.find","androidx.preference.PreferenceGroup","k0","androidx.preference.Preference","java.lang.CharSequence");
        link("pref.key","androidx.preference.Preference","a0","void","java.lang.String");
        link("pref.title","androidx.preference.Preference","e0","void","java.lang.String");
        link("pref.summary","androidx.preference.Preference","c0","void","java.lang.CharSequence");
        link("pref.checked","androidx.preference.TwoStatePreference","setChecked","void","boolean");
        link("pref.add","androidx.preference.PreferenceGroup","j0","boolean","androidx.preference.Preference");
        field("pref.order","androidx.preference.Preference","g","int");
        ctor("preference","com.android.camera.preferences.AccessibleCheckBoxPreference","androidx.fragment.app.m");
        link("menu.enabled",BuildInfo.AM_GATE_OWNER,BuildInfo.AM_GATE_METHOD,"boolean","int");
        for(String name:new String[]{"W","R","S","U","P"})link("screen."+name,"K2.b",name,"boolean");
        link("screen.z","K2.b","z","int");
        link("device.special","Pe.c","d","boolean");
        link("ai.ks","com.android.camera.features.mode.ai.FragmentAi",BuildInfo.AM_LAYOUT_SIMPLE_METHOD,"boolean");
        link("ai.rt","com.android.camera.features.mode.ai.FragmentAi",BuildInfo.AM_LAYOUT_TOP_METHOD,"void","boolean");
        link("ai.se","com.android.camera.features.mode.ai.FragmentAi",BuildInfo.AM_LAYOUT_SE_METHOD,"void","boolean");
        link("ai.st","com.android.camera.features.mode.ai.FragmentAi",BuildInfo.AM_LAYOUT_ST_METHOD,"void","boolean","boolean");
        link("ai.resume","com.android.camera.features.mode.ai.FragmentAi","onResume","void");
        link("fragment.layout","com.android.camera.fragment.a","baseUpdateView","void","android.view.View","android.os.Bundle");
        link("fragment.view","androidx.fragment.app.Fragment","getView","android.view.View");
        link("fragment.args","androidx.fragment.app.Fragment","getArguments","android.os.Bundle");
        link("ai.view","com.android.camera.features.mode.ai.FragmentAi","updateView","void","android.view.View","android.os.Bundle");
        link("ai.panel","com.android.camera.features.mode.ai.FragmentAi",BuildInfo.AM_PANEL_METHOD,"boolean","com.android.camera.features.mode.ai.FragmentAi","boolean");
        link("view.layout","android.view.View","setLayoutParams","void","android.view.ViewGroup$LayoutParams");
        link("debug.b","z3.d","b","java.util.ArrayList");
        link("debug.e","z3.d","e","java.util.ArrayList");
        link("debug.f","z3.d","f","java.util.List");
        link("debug.h","z3.d","h","android.util.SparseArray");
        link("debug.a","z3.d","a","java.util.List");
        link("debug.l",BuildInfo.AM_BASE,"l","java.util.ArrayList");
        link("menu.item",BuildInfo.AM_ITEM_OWNER,BuildInfo.AM_ITEM_METHOD,BuildInfo.AM_ITEM_TYPE,"int");
        link("menu.n",BuildInfo.AM_BASE,"n","void","int","int[]");
        link("camera.repo",BuildInfo.AM_CAMERA_OWNER,"R",BuildInfo.AM_CAMERA_OWNER);
        link("camera.id",BuildInfo.AM_CAMERA_OWNER,"e","int");
        link("camera.forId",BuildInfo.AM_CAMERA_OWNER,"M","l9.g","int");
        link("prefs.L",BuildInfo.AM_PREFS,"L","boolean");
        link("raw.support","r2.U","p","boolean","int");
        link("manual.q",BuildInfo.AM_MANUAL_RAW_OWNER,BuildInfo.AM_MANUAL_RAW_METHOD,"boolean","int");
        link("manual.n",BuildInfo.AM_AUTO_OWNER,BuildInfo.AM_AUTO_METHOD,"boolean");
        link("beauty.f0",BuildInfo.AM_BEAUTY_FIRST_OWNER,BuildInfo.AM_BEAUTY_FIRST_METHOD,"boolean");
        link("beauty.e0",BuildInfo.AM_BEAUTY_NEXT_OWNER,BuildInfo.AM_BEAUTY_NEXT_METHOD,"boolean");
        link("cap.m5",BuildInfo.AM_CAP_OWNER,BuildInfo.AM_CAP_METHOD,"boolean","l9.g");
        link("pe.j1","Pe.b","j1","void");
        for(String n:new String[]{"F0","a2","Z1"})link("pe."+n,"Pe.b",n,"boolean");
        link("ui.a",BuildInfo.FR_FRONT_OWNER,"a","Z4.g");
        link("ui.i",BuildInfo.FR_FRONT_OWNER,"i","Z4.g","int");
        link("builder.g","Z4.g$a","f","Z4.g");
        link("builder.f","Z4.f$a","f","Z4.c");
        link("icon.provider","q9.b","n",BuildInfo.AM_ICON_PROVIDER);
        link("icon.resource",BuildInfo.AM_ICON_PROVIDER,"a","int","int");
        link("beauty.app","i2.b","a",BuildInfo.AM_BEAUTY_APP);
        link("beauty.external",BuildInfo.AM_BEAUTY_APP,"a","boolean");
        link("orientation.rect",BuildInfo.FR_PALETTE_OWNER,"i","android.graphics.Rect");
        ctor("click.raw",BuildInfo.AM_RAW_CLICK,"int");
        ctor("click.normal",BuildInfo.AM_AUTO_CLICK,"int");
        field("settings.group","com.android.camera.fragment.settings.b","mPreferenceGroup","androidx.preference.PreferenceScreen");
        field("pref.t","androidx.preference.Preference","t","boolean");
        fields.put("pref.K",com.aurora.camera.compat.FilterContract.fieldOfType(host.type("androidx.preference.Preference"),Object.class));
        field("pref.e","androidx.preference.Preference","e","androidx.preference.Preference$c");
        field("ai.g","com.android.camera.features.mode.ai.FragmentAi","g","android.widget.LinearLayout");
        field("ai.H","com.android.camera.features.mode.ai.FragmentAi","H","android.view.View");
        field("debug.original","z3.d","i","boolean");
        field("menu.map",BuildInfo.AM_BASE,"b","android.util.SparseArray");
        field("menu.factory",BuildInfo.AM_BASE,"f",BuildInfo.FR_FRONT_OWNER);
        field("manual.M",BuildInfo.AM_RUNNING,"M","boolean");
        field("pe.instance","Pe.b$b","a","Pe.b");
        field("pe.device","Pe.b","e",null);
        Class<?> device = fields.get("pe.device").getType();
        Method k3 = host.method(device,"k3");
        if(k3.getReturnType()!=boolean.class)throw new NoSuchMethodException("device.k3 boolean");
        methods.put("device.k3",k3);
        field("icon.instance","q9.a","a","q9.b");
        field("external.instance","i2.a","a","i2.b");
        for(String n:new String[]{"c","d","g","o"})field("builder."+n,"Z4.a$a",n,"int");
        for(String n:new String[]{"j","k","l"})field("builder."+n,"Z4.a$a",n,"boolean");
        field("builder.listener","Z4.a$a","a","android.view.View$OnClickListener");
        field("builder.layout","Z4.c$a","t","int");
        field("builder.binding","Z4.c$a","u","Z4.c$b");

        // Three R8 concrete classes have no constructor: two builders invoke
        // only their parent constructor; the A.b callback invokes Object.<init>.
        for(String n:new String[]{"Z4.g$a","Z4.f$a"}) {
            if(host.type(n).getDeclaredConstructors().length!=0)
                throw new NoSuchMethodException("Unexpected R8 constructor shape for "+n);
        }
        if(host.type("Z4.g$a").getSuperclass()!=host.type("Z4.a$a")
                ||host.type("Z4.f$a").getSuperclass()!=host.type("Z4.c$a")
                ||host.type("Z4.c$a").getSuperclass()!=host.type("Z4.a$a")
                ||!host.type("Z4.c$b").isAssignableFrom(host.type(BuildInfo.AM_BINDING)))
            throw new NoSuchFieldException("Style R8 allocator hierarchy/zero-field callback contract changed");
        if(Integer.parseInt(BuildInfo.AM_BINDING_KIND)>=0)ctor("floating.binding",BuildInfo.AM_BINDING,"int");
        Class<?> unsafeClass=Class.forName("sun.misc.Unsafe");
        Field singleton=unsafeClass.getDeclaredField("theUnsafe");singleton.setAccessible(true);
        unsafe=singleton.get(null);
        allocate=unsafeClass.getDeclaredMethod("allocateInstance",Class.class);
        allocate.setAccessible(true);
    }

    public Method method(String key){return methods.get(key);}
    public Field field(String key){return fields.get(key);}
    public Object get(String key,Object receiver)throws IllegalAccessException{return fields.get(key).get(receiver);}
    public int integer(String key,Object receiver)throws IllegalAccessException{return fields.get(key).getInt(receiver);}
    public boolean boolField(String key,Object receiver)throws IllegalAccessException{return fields.get(key).getBoolean(receiver);}
    public void set(String key,Object receiver,Object value)throws IllegalAccessException{fields.get(key).set(receiver,value);}
    public Object call(String key,Object receiver,Object... args)throws Throwable{return invoke(methods.get(key),receiver,args);}
    public boolean bool(String key,Object receiver,Object...args)throws Throwable{return (Boolean)call(key,receiver,args);}
    public Object component(String repo,String name)throws Throwable{return call("repo.get",call(repo,null),host.type(name));}
    public Object construct(String key,Object... args)throws Throwable{
        try{return constructors.get(key).newInstance(args);}catch(InvocationTargetException e){throw e.getCause();}
    }
    public Object builder(boolean floating,int id)throws Throwable{
        Object object=invoke(allocate,unsafe,host.type(floating?"Z4.f$a":"Z4.g$a"));
        // Exact entirety of Z4/a$a.<init>(int): Object ctor + k/l=true + c=id.
        set("builder.k",object,true);set("builder.l",object,true);set("builder.c",object,id);
        return object;
    }
    public Object statelessBinding()throws Throwable{int kind=Integer.parseInt(BuildInfo.AM_BINDING_KIND);
        return kind<0?invoke(allocate,unsafe,host.type(BuildInfo.AM_BINDING)):construct("floating.binding",kind);}
    public boolean debug()throws Throwable{
        boolean fallback=bool("property.bool",null,"camera.debug.ai_mode",false);
        return bool("prefs.bool",call("repo.g",null),"pref_aurora_ai_debug_controls",fallback);
    }
    public Object style()throws Throwable{return component("repo.a","r2.m");}
    public Class<?> type(String name)throws ClassNotFoundException{return host.type(name);}

    private void link(String key,String owner,String name,String result,String... args)throws ReflectiveOperationException{
        Class<?>[] parameters=new Class<?>[args.length];for(int i=0;i<args.length;i++)parameters[i]=resolveType(args[i]);
        Method method=host.method(owner,name,parameters);
        if(method.getReturnType()!=resolveType(result))throw new NoSuchMethodException("Style return contract "+key+": "+method);
        methods.put(key,method);
    }
    private void field(String key,String owner,String name,String expected)throws ReflectiveOperationException{
        Field f=host.field(owner,name);
        if(expected!=null&&f.getType()!=resolveType(expected))throw new NoSuchFieldException("Style field contract "+key);
        fields.put(key,f);
    }
    private void ctor(String key,String owner,String... args)throws ReflectiveOperationException{
        Class<?>[] parameters=new Class<?>[args.length];for(int i=0;i<args.length;i++)parameters[i]=resolveType(args[i]);
        Constructor<?> c=host.type(owner).getDeclaredConstructor(parameters);c.setAccessible(true);constructors.put(key,c);
    }
    private Class<?> resolveType(String name)throws ClassNotFoundException{
        if("int".equals(name))return int.class;if("boolean".equals(name))return boolean.class;
        if("void".equals(name))return void.class;if("int[]".equals(name))return int[].class;
        return host.type(name);
    }
    private static Object invoke(Method method,Object receiver,Object... args)throws Throwable{
        try{return method.invoke(receiver,args);}catch(InvocationTargetException e){throw e.getCause();}
    }
}
