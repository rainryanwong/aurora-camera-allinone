import com.aurora.camera.compat.editor.abi250.Dex250;
import com.aurora.camera.compat.editor.abi250.Dex250.Clazz;
import com.aurora.camera.compat.editor.abi250.Dex250.Field;
import com.aurora.camera.compat.editor.abi250.Dex250.Index;
import com.aurora.camera.compat.editor.abi250.Dex250.Method;
import java.io.IOException;
import java.util.*;
import java.util.function.Predicate;

/** Bind only the filter panel, its declared adapter and its own thumbnail task. */
final class FilterPanelBindings {
    interface Test {boolean matches(Method m)throws IOException;}
    static Method find(Clazz c,String role,Test test)throws IOException {
        List<Method> result=new ArrayList<>();for(Method m:c.methods)if(test.matches(m))result.add(m);
        return FilterWorkspaceBindings.one(result,role);
    }
    static boolean calls(Method m,String name,String desc)throws IOException{return FilterWorkspaceBindings.calls(m,name,desc);}
    static void method(String k,Method m){FilterWorkspaceBindings.method(k,m);}
    static void type(String k,String d){FilterWorkspaceBindings.text(k,FilterWorkspaceBindings.binary(d));}
    static void text(String k,String d){FilterWorkspaceBindings.text(k,d);}
    static Field fieldRead(Method m, Predicate<Field> test)throws IOException{
        Map<String,Field> found=new LinkedHashMap<>();int[] c=m.code();
        for(int pc=0;pc<c.length;pc+=Dex250.width(c,pc)){
            Field f=m.fieldAt(pc);if(f!=null&&test.test(f))found.put(f.id(),f);
        }
        if(found.size()!=1)throw new IOException(m.id()+" fields "+found.keySet());
        return found.values().iterator().next();
    }
    static void emit(Index d)throws IOException {
        Clazz photo=d.clazz("Lcom/android/camera/fragment/j0;"), panel=d.clazz(photo.superType);
        Clazz view=d.clazz("Lcom/android/camera2/compat/theme/custom/cv/FilterSelectViewCV;");
        type("FP_PANEL",panel.name);
        Method adapterFactory=find(photo,"photo filter adapter",m->m.descriptor.startsWith("()Lcom/android/camera/fragment/") &&
            d.clazz(m.descriptor.substring(2))!=null && d.clazz(m.descriptor.substring(2)).superType!=null &&
            d.clazz(d.clazz(m.descriptor.substring(2)).superType)!=null &&
            "Landroidx/recyclerview/widget/RecyclerView$g;".equals(d.clazz(d.clazz(m.descriptor.substring(2)).superType).superType));
        method("FP_CREATE_ADAPTER",adapterFactory);
        String adapterType=adapterFactory.descriptor.substring(2);
        Clazz adapter=d.clazz(d.clazz(adapterType).superType);
        type("FP_ADAPTER",adapter.name);
        Method notify=find(panel,"filter selection notify",m->m.descriptor.equals("(II)V") && calls(m,"findViewHolderForAdapterPosition","(I)Landroidx/recyclerview/widget/RecyclerView$C;"));
        method("FP_NOTIFY",notify);
        text("FP_ROWS",fieldRead(notify,f->f.owner.equals(panel.name)&&f.type.equals("Ljava/util/ArrayList;")).name);
        text("FP_ADAPTER_FIELD",fieldRead(notify,f->f.owner.equals(panel.name)&&f.type.equals(adapterType)).name);
        text("FP_LIST",fieldRead(notify,f->f.owner.equals(panel.name)&&f.type.equals(view.name)).name);
        text("FP_COMPONENT",fieldRead(notify,f->f.owner.equals(panel.name)&&f.type.equals("Lr2/a;")).name);
        Method cloud=find(panel,"cloud refresh",m->m.descriptor.equals("("+panel.name+"Ljava/util/concurrent/ConcurrentHashMap;)V") && m.strings().contains("filterData is null"));
        method("FP_CLOUD",cloud);
        Method select=find(panel,"filter selection",m->m.descriptor.equals("(I)V") && m.strings().contains("selectItem "));
        Set<String> cloudIndices=new HashSet<>();
        int[] code=cloud.code();
        for(int pc=0;pc<code.length;pc+=Dex250.width(code,pc)){
            Field f=cloud.fieldAt(pc);
            if(f!=null && f.owner.equals(panel.name) && f.type.equals("I") && (code[pc]&255)==0x59)cloudIndices.add(f.id());
        }
        text("FP_SELECTED",fieldRead(select,f->cloudIndices.contains(f.id())).name);
        List<Field> click=panel.fields.stream().filter(f->f.type.equals("Ljava/util/concurrent/atomic/AtomicInteger;")).toList();
        if(click.size()!=1)throw new IOException("filter pending click");
        text("FP_CLICK",click.get(0).name);
        method("FP_INDEX",find(panel,"selected filter index",m->m.descriptor.equals("()I") && calls(m,"findIndexOfValue","(Ljava/lang/String;)I")));
        method("FP_VALUE",FilterWorkspaceBindings.fingerprint(panel,"095679383669d45690799b6a10a4afb7f9c81b45ff39e0e6bab499ae526f9f8e"));
        method("FP_SHOW",find(panel,"display filter strength",m->m.descriptor.equals("(ILjava/lang/String;)V") && m.strings().contains("pref_beautify_skin_smooth_ratio_key")));
        method("FP_READ",find(panel,"read filter rows",m->m.descriptor.equals("()V") && calls(m,"getItems","()Ljava/util/List;")));
        method("FP_DESTROY",FilterWorkspaceBindings.fingerprint(panel,"ebcd59e05f1a2645d2c68a6297b774a5f88db6fbecb5329f03728b2fa3a30e4d"));
        method("FP_RESUME",FilterWorkspaceBindings.fingerprint(photo,"a723e01a174e352561da4dc6c9e228fe41e5b3a4ef80bdaf307bf5e55ec35162"));
        Method transaction=find(photo,"photo filter commit",m->m.descriptor.equals("(IZ)V") && FilterWorkspaceBindings.called(m).stream().anyMatch(c->c.owner.equals("LR6/D;") && c.descriptor.equals("(I)V")));
        method("FP_CONFIG",FilterWorkspaceBindings.one(FilterWorkspaceBindings.called(transaction).stream().filter(c->c.owner.equals("LR6/D;")&&c.descriptor.equals("(I)V")).toList(),"filter config protocol"));
        method("FP_RESTORE",find(d.clazz("Lr2/a;"),"restore filter entries",m->m.descriptor.equals("(ILjava/util/ArrayList;)V") && m.strings().contains("restoreItems FilterCateGory: ")));
        List<Method> observers=new ArrayList<>(), labels=new ArrayList<>(), tasks=new ArrayList<>();
        for(Clazz c:d.classes.values()){
            for(Method m:c.methods){
                if(c.name.startsWith("LP9/") && m.descriptor.equals("(Ljava/lang/Object;)V") && calls(m,"getItemAnimator","()Landroidx/recyclerview/widget/RecyclerView$l;") && calls(m,null,"()Ljava/util/Map;"))observers.add(m);
                if(c.name.startsWith("Lcom/android/camera/fragment/") && m.descriptor.equals("(Lcom/android/camera/data/data/d;)V") && calls(m,"setCustomText","(Ljava/lang/CharSequence;)V"))labels.add(m);
                if(m.name.equals("run") && m.strings().contains("FragmentFilter") && calls(m,"getItems","()Ljava/util/List;"))tasks.add(m);
            }
        }
        method("FP_OBSERVER",FilterWorkspaceBindings.one(observers,"filter map observer"));
        method("FP_LABEL",FilterWorkspaceBindings.one(labels,"display filter title"));
        Method thumb=FilterWorkspaceBindings.one(tasks,"native photo thumbnail task");
        method("FP_TASK",thumb);
        List<Integer> discriminators=new ArrayList<>();
        for(Method m:photo.methods){
            int preceding=-1;int[] body=m.code();
            for(int pc=0;pc<body.length;pc+=Dex250.width(body,pc)){
                Method called=m.methodAt(pc);
                if(called!=null && called.owner.equals(thumb.owner) && called.name.equals("<init>") && preceding>=0){
                    int op=body[preceding]&255;
                    if(op==0x12)discriminators.add((short)body[preceding]>>12);
                    if(op==0x13)discriminators.add((int)(short)body[preceding+1]);
                }
                preceding=pc;
            }
        }
        if(discriminators.size()!=1)throw new IOException("native thumbnail task discriminator "+discriminators);
        text("FP_TASK_KIND",Integer.toString(discriminators.get(0)));
        Method strengthSupport=find(panel,"strength supported",m->m.descriptor.equals("()Z") && calls(m,"isSupportMode","(I)Z"));
        method("FS_SUPPORTED",strengthSupport);
        text("FS_COMPONENT",fieldRead(strengthSupport,f->f.owner.equals(panel.name)).name);
        method("FS_CHANGED",find(panel,"manual filter degree",m->m.descriptor.equals("(ILjava/lang/String;)V") && m.strings().contains("onManuallyDataChanged: zoomValue=")));
        List<Method> saves=new ArrayList<>();
        for(Clazz c:d.classes.values())if(c.name.startsWith("Lcom/android/camera/features/mode/capture/"))
            for(Method m:c.methods)if(m.descriptor.equals("(Lcom/android/camera/data/data/c;I)V") && m.strings().contains("saveCurrentItemValueIfChanged: "))saves.add(m);
        Method save=FilterWorkspaceBindings.one(saves,"save CamStyle selection");
        method("FS_SAVE",save);
        Field workspace=fieldRead(save,f->f.type.equals("LU9/a;"));
        text("FS_WORKSPACE",workspace.name);
        Clazz selector=d.clazz(workspace.owner);
        text("FS_CARDS",selector.fields.stream().filter(f->f.type.equals("Landroidx/recyclerview/widget/RecyclerView;")).findFirst().orElseThrow().name);
        method("FS_SELECT",find(selector,"select CamStyle card",m->m.descriptor.startsWith("(LU9/") && m.descriptor.endsWith(";ZI)V")));
        List<Method> slideAdapters=new ArrayList<>();
        for(Method m:panel.methods){
            if(!m.descriptor.equals("(Landroid/view/View;)V"))continue;
            int[] slideCode=m.code();Method constructed=null;
            for(int pc=0;pc<slideCode.length;pc+=Dex250.width(slideCode,pc)){
                Method call=m.methodAt(pc);Field field=m.fieldAt(pc);
                if(call!=null && call.name.equals("<init>") && call.descriptor.startsWith("(Landroid/content/Context;Ljava/lang/String;"))constructed=call;
                if(constructed!=null && (slideCode[pc]&255)==0x5b && field!=null && field.owner.equals(panel.superType)
                        && field.type.equals(d.clazz(constructed.owner).superType)){
                    slideAdapters.add(constructed);text("FS_ADAPTER_FIELD",field.name);constructed=null;
                }
            }
        }
        Method constructor=FilterWorkspaceBindings.one(slideAdapters,"adapter attached by native filter slider");
        type("FS_ADAPTER",constructor.owner);
        type("FS_LISTENER",constructor.descriptor.substring("(Landroid/content/Context;Ljava/lang/String;".length(),constructor.descriptor.indexOf(')')));
        method("FS_THEME",find(d.clazz("Lcom/android/camera/ui/CombineSlideView;"),"filter slide theme",m->m.descriptor.equals("(Z)V")&&calls(m,null,"(LJ8/a;)V")));
        List<Clazz> videos=d.classes.values().stream().filter(c->panel.name.equals(c.superType) && c.fields.stream().anyMatch(f->f.type.equals("Ljava/lang/Integer;"))).toList();
        if(videos.size()!=1)throw new IOException("video filter panel lineage");
        Clazz video=videos.get(0);type("FP_VIDEO",video.name);
        text("FP_VIDEO_PENDING",video.fields.stream().filter(f->f.type.equals("Ljava/lang/Integer;")).findFirst().orElseThrow().name);
    }
}
