import com.aurora.camera.compat.editor.abi250.Dex250;
import com.aurora.camera.compat.editor.abi250.Dex250.*;
import java.io.IOException;
import java.util.*;

/** Recover recipe fields from native photo UI transactions and each named pixel consumer. */
final class FilterRecipeBindings {
    static Method find(Clazz type,String role,FilterPanelBindings.Test match)throws IOException{return FilterPanelBindings.find(type,role,match);}
    static List<Method> targets(Method caller,String owner,String desc)throws IOException{
        Map<String,Method> found=new LinkedHashMap<>();
        for(Method m:FilterWorkspaceBindings.called(caller))if((owner==null||m.owner.equals(owner))&&m.descriptor.equals(desc))found.put(m.id(),m);
        return new ArrayList<>(found.values());
    }
    static Method one(List<Method> found,String role)throws IOException{return FilterWorkspaceBindings.one(found,role);}
    static void emit(Index d)throws IOException{
        Clazz photo=d.clazz("Lcom/android/camera/fragment/j0;"),module=d.clazz("Lcom/android/camera/module/Camera2Module;");
        FilterWorkspaceBindings.method("FR_CHOOSE",find(photo,"choose photo filter",m->m.descriptor.equals("(ILjava/lang/String;Z)V")&&FilterWorkspaceBindings.calls(m,"isEnableClick","()Z")));
        Method capture=find(d.clazz("Lcom/android/camera/features/mode/capture/CaptureModule;"),"open render engine",m->m.name.equals("onRenderEngineCreate"));
        Method destroy=find(d.clazz(capture.owner),"close render engine",m->m.name.equals("onRenderEngineDestroy"));
        Field callback=FilterPanelBindings.fieldRead(capture,f->f.name.equals("mCallback"));
        FilterPanelBindings.type("FR_MODULE",callback.owner);
        Method engine=one(FilterWorkspaceBindings.called(capture).stream().filter(m->m.owner.equals(callback.type)&&m.descriptor.startsWith("()LF8/")).distinct().toList(),"render engine");
        FilterWorkspaceBindings.method("FR_ENGINE",engine);
        String engineType=engine.descriptor.substring(2);
        Method add=one(FilterWorkspaceBindings.called(capture).stream().filter(m->m.owner.equals(engineType)&&m.descriptor.startsWith("(LKu/d;)LTu/")).collect(java.util.stream.Collectors.toMap(Method::id,m->m,(a,b)->a)).values().stream().toList(),"add preview render node");
        FilterWorkspaceBindings.method("FR_ADD",add);
        FilterWorkspaceBindings.method("FR_REMOVE",one(targets(destroy,engineType,"(LKu/d;)V"),"release preview render node"));
        FilterWorkspaceBindings.method("FR_WRITE",find(d.clazz(engineType),"set render attributes",m->m.descriptor.equals("(LKu/d;[Ljava/lang/Object;)V")));
        Clazz protocol=d.clazz("LR6/D;");
        FilterWorkspaceBindings.method("FR_SHOW",find(protocol,"open filter panel",m->m.descriptor.equals("(ILjava/util/List;Ljava/lang/String;)V")));
        List<Method> active=new ArrayList<>(),rows=new ArrayList<>();
        for(Clazz c:d.classes.values()){
            if(c.interfaces.contains(protocol.name)&&c.name.startsWith("Lr6/"))for(Method m:c.methods){
                if(m.descriptor.equals("()Ljava/util/Optional;")&&FilterWorkspaceBindings.calls(m,"ofNullable","(Ljava/lang/Object;)Ljava/util/Optional;"))active.add(m);
            }
            if(c.name.startsWith("Lv2/"))for(Method m:c.methods){
                if(m.descriptor.equals("()Lcom/android/camera/data/data/d;")&&m.strings().contains("7")&&reads(m,"ic_filter_tab"))rows.add(m);
            }
        }
        FilterWorkspaceBindings.method("FR_ACTIVE",one(active,"config's active camera module"));
        Method row=one(rows,"photo filter row factory");
        FilterWorkspaceBindings.method("FR_ROW",row);
        List<Method> entry=new ArrayList<>(),basic=new ArrayList<>();
        for(Clazz c:d.classes.values())if(c.name.startsWith("LZ4/"))for(Method m:c.methods){
            if(!m.descriptor.endsWith(")LZ4/g;")||(!m.descriptor.startsWith("(Z)")&&!m.descriptor.startsWith("()")))continue;
            if(!targets(m,row.owner,"(ILjava/util/List;)Z").isEmpty()){
                if(m.descriptor.startsWith("()"))basic.add(m);else entry.add(m);
            }
        }
        FilterWorkspaceBindings.method("FR_FRONT",one(entry,"front photo filter entry"));
        FilterWorkspaceBindings.method("FR_BASIC",one(basic,"basic photo filter entry"));
        String[] updates={"Tone","Tune","Temperature","Texture","Vibrance","Noise","SoftLight","Vignette"};
        for(String name:updates){
            Method mod=find(module,"style "+name,m->m.name.equals("updateStyle"+name)&&m.descriptor.equals("()V"));
            Set<String> components=new LinkedHashSet<>();int[] code=mod.code();
            for(int pc=0;pc<code.length;pc+=Dex250.width(code,pc)){String t=mod.typeAt(pc);if((code[pc]&255)==0x1c&&t!=null&&t.startsWith("Lr2/"))components.add(t);}
            if(components.size()!=1)throw new IOException("style components "+name+" "+components);
            FilterPanelBindings.type("FR_COLOR_"+name.toUpperCase(Locale.ROOT),components.iterator().next());
            if(name.equals("SoftLight")){
                FilterWorkspaceBindings.method("FR_PALETTE",one(FilterWorkspaceBindings.called(mod).stream().filter(m->m.owner.startsWith("Lcom/android/camera/data/data/")&&m.descriptor.equals("()Z")).toList(),"use palette"));
                FilterWorkspaceBindings.method("FR_SOFT",one(FilterWorkspaceBindings.called(mod).stream().filter(m->m.owner.startsWith("Lv2/")&&m.descriptor.equals("(I)Z")).toList(),"soft light"));
            }
        }
    }
    static boolean reads(Method m,String name)throws IOException{
        int[] code=m.code();for(int pc=0;pc<code.length;pc+=Dex250.width(code,pc)){Field f=m.fieldAt(pc);if(f!=null&&f.name.equals(name))return true;}return false;
    }
}
