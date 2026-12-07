import com.aurora.camera.compat.editor.abi250.Dex250;
import com.aurora.camera.compat.editor.abi250.Dex250.*;
import java.io.IOException;
import java.util.*;
import java.util.function.Predicate;

final class AiMenuBindings {
    static Method select(Method source,String label,Predicate<Method> condition)throws IOException{
        Map<String,Method> hits=new LinkedHashMap<>();
        for(Method m:FilterWorkspaceBindings.called(source))if(condition.test(m))hits.put(m.id(),m);
        return FilterWorkspaceBindings.one(new ArrayList<>(hits.values()),label);
    }
    static void method(String role,Method m){FilterWorkspaceBindings.method("AM_"+role,m);}
    static void text(String role,String val){FilterWorkspaceBindings.text("AM_"+role,val);}
    static void type(String role,String desc){text(role,FilterWorkspaceBindings.binary(desc));}
    static void result(String role,Method m){type(role,m.descriptor.substring(m.descriptor.indexOf(')')+1));}
    static Method find(Clazz c,String label,FilterPanelBindings.Test test)throws IOException{return FilterPanelBindings.find(c,label,test);}
    static void emit(Index d)throws IOException{
        Clazz ai=d.clazz("Lz3/d;"),fragment=d.clazz("Lcom/android/camera/features/mode/ai/FragmentAi;");
        type("BASE",ai.superType);
        Method buttons=find(ai,"native manual top controls",m->m.descriptor.equals("()Ljava/util/List;")&&FilterWorkspaceBindings.calls(m,null,"(I)LZ4/g;"));
        List<Method> manual=FilterWorkspaceBindings.called(buttons);
        Method running=select(buttons,"running settings",m->m.owner.equals("Lg2/a;")&&m.name.equals("j"));result("RUNNING",running);
        Method prefs=select(buttons,"global settings",m->m.owner.equals("Lg2/a;")&&m.name.equals("g"));result("PREFS",prefs);
        Method app=select(buttons,"external beauty app",m->m.owner.equals("Li2/b;"));result("BEAUTY_APP",app);
        Method provider=select(buttons,"raw UI icons",m->m.owner.equals("Lq9/b;"));result("ICON_PROVIDER",provider);
        Method manualRaw=select(buttons,"raw manual control",m->m.owner.startsWith("Lv2/")&&m.descriptor.equals("(I)Z"));method("MANUAL_RAW",manualRaw);
        List<Method> toggles=manual.stream().filter(m->m.owner.startsWith("Lv2/")&&m.descriptor.equals("()Z")).toList();
        if(toggles.size()!=3||!toggles.get(1).owner.equals(toggles.get(2).owner))throw new IOException("native manual/beauty topology");
        method("AUTO",toggles.get(0));method("BEAUTY_FIRST",toggles.get(1));method("BEAUTY_NEXT",toggles.get(2));
        Method cam=select(buttons,"camera repository",m->m.owner.startsWith("Lv6/")&&m.descriptor.equals("()"+m.owner));method("CAMERA",cam);
        Method cap=select(buttons,"beauty capability",m->m.owner.equals("Ll9/h;")&&m.descriptor.equals("(Ll9/g;)Z"));method("CAP",cap);
        int[] bc=buttons.code();Map<Integer,Integer> numbers=new HashMap<>();List<Integer> resources=new ArrayList<>();List<String> clicks=new ArrayList<>();
        String pendingType=null;String bindingType=null;int bindingKind=-1;
        for(int pc=0;pc<bc.length;pc+=Dex250.width(bc,pc)){
            int op=bc[pc]&255;int dest=(bc[pc]>>>8)&255;
            if(op==0x12)numbers.put(dest&15,(int)(short)bc[pc]>>12);
            if(op==0x13)numbers.put(dest,(int)(short)bc[pc+1]);
            if(op==0x14){int val=bc[pc+1]|(bc[pc+2]<<16);if((val>>>24)==127)resources.add(val);}
            if(op==0x22)pendingType=buttons.typeAt(pc);
            Method call=buttons.methodAt(pc);
            if(call==null||!call.name.equals("<init>")||pendingType==null)continue;
            Clazz instance=d.clazz(pendingType);
            if(instance==null)continue;
            if(instance.interfaces.contains("Landroid/view/View$OnClickListener;")&&call.descriptor.equals("(I)V")){
                int argument=(bc[pc+2]>>>4)&15;clicks.add(FilterWorkspaceBindings.binary(pendingType));clicks.add(String.valueOf(numbers.get(argument)));
            }
            if(instance.interfaces.contains("LZ4/c$b;")){
                bindingType=pendingType;if(call.descriptor.equals("(I)V"))bindingKind=numbers.get((bc[pc+2]>>>4)&15);
            }
            pendingType=null;
        }
        if(clicks.size()!=4||bindingType==null||resources.size()!=5)throw new IOException("AI top controls "+clicks+" "+bindingType+" "+resources);
        for(int i=0;i<2;i++){text(i==0?"RAW_CLICK":"AUTO_CLICK",clicks.get(i*2));text(i==0?"RAW_KIND":"AUTO_KIND",clicks.get(i*2+1));}
        type("BINDING",bindingType);text("BINDING_KIND",String.valueOf(bindingKind));
        for(int i=0;i<5;i++)text(new String[]{"RAW_ICON","RAW_TITLE","AUTO_ICON","AUTO_TITLE","FLOATING_LAYOUT"}[i],String.valueOf(resources.get(i)));
        List<Method> gestures=new ArrayList<>(), gates=new ArrayList<>(), itemFactory=new ArrayList<>();
        for(Clazz c:d.classes.values()){
            if(c.name.startsWith("Lr6/")&&c.interfaces.contains("LR6/D;"))for(Method m:c.methods)
                if(m.descriptor.equals("(Landroid/view/MotionEvent;F)Z")&&m.strings().contains("menu_more"))gestures.add(m);
            if(c.name.startsWith("LH4/"))for(Method m:c.methods)if(m.descriptor.equals("(I)Z")&&FilterRecipeBindings.reads(m,"i")
                && FilterWorkspaceBindings.calls(m,"S","()Z")&&FilterWorkspaceBindings.calls(m,"U","()Z"))gates.add(m);
            if(c.name.startsWith("LX9/"))for(Method m:c.methods)if(m.descriptor.startsWith("(I)Lb5/")&&m.strings().containsAll(List.of("TopConfigItemUtil","Illegal config item: ")))itemFactory.add(m);
        }
        Method gesture=FilterWorkspaceBindings.one(gestures,"AI menu gesture");method("GESTURE",gesture);
        method("BUSY",select(gesture,"camera panel busy",m->m.owner.equals(gesture.owner)&&m.descriptor.equals("()Z")));
        boolean next=false;List<Method> zoom=new ArrayList<>();
        for(Method callee:FilterWorkspaceBindings.called(gesture)){
            if(next && callee.name.equals("<init>")){
                for(Method m:d.clazz(callee.owner).methods) if(m.name.equals("apply"))for(Method call:FilterWorkspaceBindings.called(m))
                    if(call.owner.equals("LW6/c;")&&call.descriptor.equals("()Z"))zoom.add(call);
                break;
            }
            if(callee.owner.equals("LW6/c;")&&callee.descriptor.equals("()Ljava/util/Optional;"))next=true;
        }
        method("ZOOM",FilterWorkspaceBindings.one(zoom,"zoom panel is open"));
        method("CLOSE",find(d.clazz("LT6/a;"),"dismiss top menu",m->m.descriptor.equals("(II)Z")));
        method("GATE",FilterWorkspaceBindings.one(gates,"AI menu gate"));
        Method item=FilterWorkspaceBindings.one(itemFactory,"top menu item by ID");method("ITEM",item);result("ITEM_TYPE",item);
        Method st=FilterWorkspaceBindings.fingerprint(fragment,"9cca4c432b36411b484c96145993a4c507ac5625693122570bd90efd740fc17c");
        Method se=FilterWorkspaceBindings.fingerprint(fragment,"8915f4b5b3152ca4bac0ced7c698667731b7dec64173eb2c2d05559f817d037d");method("LAYOUT_ST",st);method("LAYOUT_SE",se);
        method("LAYOUT_SIMPLE",select(st,"screen top AI controls",m->m.owner.equals(fragment.name)&&m.descriptor.equals("()Z")));
        method("LAYOUT_TOP",select(st,"show AI controls",m->m.owner.equals(fragment.name)&&m.descriptor.equals("(Z)V")));
        method("PANEL",find(fragment,"AI panel layout",m->m.descriptor.equals("("+fragment.name+"Z)Z")));
    }
}
