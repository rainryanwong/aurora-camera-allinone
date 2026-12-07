import com.aurora.camera.compat.editor.abi250.Dex250;
import com.aurora.camera.compat.editor.abi250.Dex250.Clazz;
import com.aurora.camera.compat.editor.abi250.Dex250.Index;
import com.aurora.camera.compat.editor.abi250.Dex250.Method;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** Discover the native Workspace owners, panel and management grid from what they read or display. */
final class FilterWorkspaceBindings {
    static void emit(Index dex) throws IOException {
        preferences(dex);
        String capture = "Lcom/android/camera/features/mode/capture/";
        Clazz effect = dex.clazz(capture + "e;");
        Clazz row = dex.clazz(effect.superType);
        String parent = dex.clazz(capture + "f;").superType;
        List<Method> show = new ArrayList<>(), grid = new ArrayList<>();
        for (Clazz c : dex.classes.values()) {
            if (!(capture + "f;").equals(c.superType)) continue;
            for (Method m : c.methods) {
                if (m.descriptor.equals("()V") && calls(m, "getComponentValue", "(I)Ljava/lang/String;")
                        && calls(m, "getList", "()Ljava/util/List;") && calls(m, null, "(Z)V")) show.add(m);
                if (m.descriptor.equals("(Ljava/lang/String;Z)I") && c.fields.stream().anyMatch(f -> f.type.equals("Landroidx/recyclerview/widget/GridLayoutManager;"))) grid.add(m);
            }
        }
        Method panelShow = one(show, "photo workspace selection");
        Method gridRestore = one(grid, "filter grid restore");
        method("WS_SHOW", panelShow);
        method("WS_GRID_RESTORE", gridRestore);
        Clazz panel = dex.clazz(panelShow.owner), manager = dex.clazz(gridRestore.owner);
        List<Method> open = new ArrayList<>(), initGrid = new ArrayList<>();
        for (Method m : panel.methods) {
            if (m.descriptor.equals("()V") && calls(m, "setVisibility", "(I)V")
                    && called(m).stream().anyMatch(k -> k.owner.equals(parent) && k.name.equals(m.name))
                    && m.code().length < 30) open.add(m);
        }
        method("WS_OPEN", one(open, "open native filter panel"));
        for (Method m : manager.methods)
            if (m.descriptor.equals("(Landroid/view/View;)V") && !m.name.equals("onClick") && calls(m,"findViewById","(I)Landroid/view/View;")) initGrid.add(m);
        method("WS_GRID_INIT", one(initGrid,"grid init"));
        for (Dex250.Field f : manager.fields) {
            Clazz type = dex.clazz(f.type);
            if(type != null && "LU9/b;".equals(type.superType)) text("WS_GRID_ADAPTER", binary(f.type));
        }
        for (Clazz child : dex.classes.values()) {
            if (!panel.name.equals(child.superType)) continue;
            for (Method m : child.methods) {
                if (!m.descriptor.equals("()Ljava/lang/Class;")) continue;
                int[] code = m.code();
                for(int pc=0;pc<code.length;pc += Dex250.width(code,pc)){
                    String t=m.typeAt(pc);
                    if((capture+"k;").equals(t))text("WS_REAR_PANEL",binary(child.name));
                    if((capture+"i;").equals(t))text("WS_FRONT_PANEL",binary(child.name));
                }
            }
        }
        for (int pc=0, code[]=panelShow.code();pc<code.length;pc+=Dex250.width(code,pc)){
            Dex250.Field f=panelShow.fieldAt(pc);
            if(f!=null && f.name.equals("mCurrentMode")){text("WS_FRAGMENT",binary(f.owner));break;}
        }
        method("WS_ORDER", fingerprint(row,"c43692cf983713e4e60f758ec34c33d95ee1c744a528de11dd8e70f88aed7854"));
        method("WS_MARK", fingerprint(row,"4b209a7179e54c772bf8abc028c635f494f6761279797b34760b476935a5ef64"));
        method("WS_PARAM", fingerprint(row,"7da488447f3f62a41a82560f36c449d44808c09391231c889a02a968ff355b28"));
        method("WS_ORIGINAL", fingerprint(effect,"8af2803bf26024b74607fd7bae6699a1cb0d48720bba36b1fa7510ee247d96b1"));
        method("WS_LABEL",one(effect.methods.stream().filter(m -> m.descriptor.equals("(Landroid/content/Context;)Ljava/lang/String;")).toList(),"row label"));
        Method app=one(dex.clazz(capture+"d;").methods.stream().filter(m->m.descriptor.equals("(Landroid/app/Application;I)V")).toList(),"workspace init");
        List<Method> getMaps=new ArrayList<>(), applyMaps=new ArrayList<>();
        for(Method m:called(app)){
            if(m.descriptor.equals("()Ljava/util/Map;"))getMaps.add(m);
            if(m.descriptor.equals("(ILjava/util/Map;)V"))applyMaps.add(m);
        }
        method("WS_CLOUD",one(getMaps,"cloud catalog"));
        method("WS_APPLY",one(applyMaps,"native catalog update"));
        List<Method> attributes=new ArrayList<>();
        for(Clazz c:dex.classes.values()){
            if(!c.name.startsWith("Lsi/"))continue;
            for(Method m:c.methods)if(m.descriptor.equals("(IIIZ)LMu/d;"))attributes.add(m);
        }
        Method attr=one(attributes,"MIVI filter attributes");
        method("WS_ATTR",attr);
        List<String> sentinels=new ArrayList<>();
        int[] attrCode=attr.code();
        for(int pc=0;pc<attrCode.length;pc+=Dex250.width(attrCode,pc)){
            Dex250.Field f=attr.fieldAt(pc);
            if(f!=null && f.owner.equals("Li3/b;") && f.type.equals("I"))sentinels.add(f.name);
        }
        if(sentinels.size()!=1)throw new IOException("MIVI original-filter sentinel "+sentinels);
        text("WS_NO_FILTER",sentinels.get(0));
        Method mapperGet=one(dex.clazz("Li2/b;").methods.stream().filter(m->m.name.equals("c") && m.descriptor.startsWith("()L")).toList(),"camera filter mapper");
        Clazz mapper=dex.clazz(mapperGet.descriptor.substring(2));
        method("WS_MAPPER",one(mapper.methods.stream().filter(m->m.descriptor.equals("(ILjava/util/ArrayList;Ll9/g;)Ljava/util/ArrayList;")).toList(),"map native filter list"));
        List<Method> deletes=new ArrayList<>();
        for(Method m:row.methods)if(m.descriptor.equals("(Z)V") && calls(m,"exists","()Z") && called(m).stream().anyMatch(c->c.descriptor.contains("Ljava/lang/Runnable;)Lio/reactivex/disposables/")))deletes.add(m);
        method("WS_DELETE",one(deletes,"workspace row delete"));
        Method bind=one(dex.clazz(capture+"d;").methods.stream().filter(m->m.name.equals("f") && m.descriptor.equals("(I)V")).toList(),"workspace bind");
        method("WS_NETWORK",one(called(bind).stream().filter(m->m.owner.equals("LF6/a;") && m.descriptor.equals("()Z")).toList(),"native availability check"));
        Method render=one(dex.clazz("LTu/h;").methods.stream().filter(m->m.name.equals("g") && m.descriptor.matches("\\(L[^;]+;\\)I")).toList(),"renderer input");
        text("WS_RENDER_ARG",binary(render.descriptor.substring(1,render.descriptor.indexOf(')'))));
    }
    private static void preferences(Index dex)throws IOException{
        Clazz pref=dex.clazz("Landroidx/preference/Preference;");
        Method bind=one(pref.methods.stream().filter(m->m.descriptor.equals("(Landroidx/preference/l;)V")).toList(),"bind preference row");
        method("WS_PREF_BIND",bind);
        List<String> layouts=new ArrayList<>();
        for(Clazz c:dex.classes.values())if(c.name.startsWith("Lmiuix/preference/") && c.fields.stream().anyMatch(f->f.name.equals("miuix_preference_flexible_multi_choice"))
                && c.fields.stream().anyMatch(f->f.name.equals("miuix_preference_widget_multichoice")))layouts.add(c.name);
        if(layouts.size()!=1)throw new IOException("MIUIX multichoice layouts: "+layouts);
        text("WS_LAYOUT_RES",binary(layouts.get(0)));
        Method constructor=one(pref.methods.stream().filter(m->m.name.equals("<init>") && m.descriptor.equals("(Landroid/content/Context;Landroid/util/AttributeSet;II)V")).toList(),"preference styled constructor");
        int[] code=constructor.code();
        String role=null;
        for(int pc=0;pc<code.length;pc+=Dex250.width(code,pc)){
            Dex250.Field f=constructor.fieldAt(pc);
            if(f==null)continue;
            if(f.name.equals("Preference_android_layout"))role="WS_PREF_LAYOUT";
            else if(f.name.equals("Preference_android_widgetLayout"))role="WS_PREF_WIDGET";
            else if(role!=null && f.owner.equals(pref.name) && f.type.equals("I") && (code[pc]&255)==0x59){
                text(role,f.name);role=null;
            }
        }
        Method stop=one(dex.clazz("Lcom/android/camera/CameraPreferenceActivity;").methods.stream().filter(m->m.name.equals("onStop")).toList(),"settings stoppage");
        List<String> leaving=new ArrayList<>();int[] body=stop.code();
        for(int pc=0;pc<body.length;pc+=Dex250.width(body,pc)){
            Dex250.Field f=stop.fieldAt(pc);
            if(f!=null && f.owner.equals(stop.owner) && f.type.equals("Z") && (body[pc]&255)==0x55)leaving.add(f.name);
        }
        if(leaving.size()!=1)throw new IOException("settings navigation flag "+leaving);
        text("WS_LEAVING",leaving.get(0));
    }
    static Method one(List<Method> v,String why)throws IOException {
        if(v.size()!=1)throw new IOException(why+": "+v.stream().map(Method::id).toList());
        return v.get(0);
    }
    static Method fingerprint(Clazz c,String f)throws IOException{
        List<Method> found=new ArrayList<>();for(Method m:c.methods)if(m.fingerprint().equals(f))found.add(m);
        return one(found,c.name+" "+f);
    }
    static List<Method> called(Method m)throws IOException{
        List<Method> out=new ArrayList<>();int[] c=m.code();
        for(int pc=0;pc<c.length;pc+=Dex250.width(c,pc)){Method n=m.methodAt(pc);if(n!=null)out.add(n);}return out;
    }
    static boolean calls(Method m,String name,String desc)throws IOException{
        return called(m).stream().anyMatch(c -> (name==null||name.equals(c.name)) && desc.equals(c.descriptor));
    }
    static String binary(String d){return d.substring(1,d.length()-1).replace('/','.');}
    static void text(String key,String value){System.out.println(key+"\t"+value);}
    static void method(String key,Method m){text(key,binary(m.owner)+"\t"+m.name);}
}
