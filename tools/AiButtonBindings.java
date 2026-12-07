import com.aurora.camera.compat.editor.abi250.Dex250;
import com.aurora.camera.compat.editor.abi250.Dex250.*;
import java.io.IOException;
import java.util.*;

/** Read targets and R8 discriminators directly from the native AI button dispatcher. */
final class AiButtonBindings {
    static void method(String role,Method m){FilterWorkspaceBindings.method("AC_"+role,m);}
    static void type(String role,String desc){FilterPanelBindings.type("AC_"+role,desc);}
    static void text(String role,String val){FilterWorkspaceBindings.text("AC_"+role,val);}
    static void emit(Index d)throws IOException{
        Clazz ai=d.clazz("Lcom/android/camera/features/mode/ai/FragmentAi;");
        Method click=FilterPanelBindings.find(ai,"AI button transaction",m->m.name.equals("onClick")&&m.strings().containsAll(List.of("onClick ignore while analyzing","onFeatureSmartComposition","onPoseGuideReset")));
        List<Method> actions=new ArrayList<>(),ctor=new ArrayList<>();List<Integer> kinds=new ArrayList<>(),ids=new ArrayList<>();
        Map<Integer,Integer> numbers=new HashMap<>();int[] code=click.code();
        for(int pc=0;pc<code.length;pc+=Dex250.width(code,pc)){
            int op=code[pc]&255,dest=(code[pc]>>>8)&255;
            if(op==0x12)numbers.put(dest&15,(int)(short)code[pc]>>12);
            if(op==0x13)numbers.put(dest,(int)(short)code[pc+1]);
            if(op==0x14){int value=code[pc+1]|(code[pc+2]<<16);if((value>>>16)==0x7f0b)ids.add(value);}
            Method m=click.methodAt(pc);Field f=click.fieldAt(pc);String t=click.typeAt(pc);
            if(op==0x1c && t!=null && t.startsWith("Lu2/"))type("SMART_COMPONENT",t);
            if(f!=null){
                if(f.name.equals("TAG")){if(pc<20)type("TAG",f.owner);}
                if(f.owner.equals(ai.name)){
                    if(op==0x55)text("READY",f.name);
                    if(op==0x5b && f.type.equals("Ljava/lang/Object;"))text("POSES",f.name);
                    if(op==0x5b && f.type.equals(ai.name.replace(";","$c;")))text("STATE",f.name);
                }
                if(op==0x54 && f.owner.equals("Lcom/android/camera/features/mode/ai/c;"))text("POSE_UI",f.name);
                if(op==0x62 && f.owner.startsWith("LA3/"))type("CONTROLLER",f.owner);
            }
            if(m==null)continue;
            if(m.owner.equals(ai.name))actions.add(m);
            if(m.name.equals("<init>")&&m.descriptor.equals("(Ljava/lang/Object;I)V")){
                ctor.add(m);Integer kind=numbers.get((code[pc+2]>>>8)&15);
                if(kind==null)throw new IOException("AI click consumer has no discriminator");kinds.add(kind);
            }
            if(m.owner.startsWith("LV6/")&&m.descriptor.equals("()Z"))method("BUSY",m);
            if(m.owner.startsWith("Lcom/android/camera/data/data/") && m.descriptor.equals("(I)Z"))method("DEFAULT",m);
            if(m.owner.equals("Lcom/android/camera/a;") && m.descriptor.equals("()Lph/b;"))method("MANAGER",m);
            if(m.name.equals("getModuleIndex"))method("MODULE_ID",m);
            if(m.owner.equals("LA3/g;")&&m.descriptor.equals("(I)V"))method("RESET",m);
        }
        String[] expected={"(Z)V","("+ai.name+"Z)Z","(Z)V","()V","(Z)V","("+ai.name.replace(";","$c;")+")V","("+ai.name.replace(";","$c;")+")Z","()V",null,"()V","()Lv2/e;","(Ljava/lang/String;Z)V"};
        String[] roles={"TOGGLE","PANEL","REFRESH","EFFECT","POSE","ENTER","IS_STATE","RESET_POSE","RESET_GUIDE","RESET_UI","POSE_COMPONENT","FINISH"};
        if(actions.size()!=roles.length||ids.size()!=5||ctor.size()!=3)throw new IOException("AI button layout "+actions.size()+"/"+ids+"/"+ctor);
        for(int i=0;i<actions.size();i++){
            Method m=actions.get(i);if(expected[i]!=null && !m.descriptor.equals(expected[i]))throw new IOException("unexpected "+roles[i]+": "+m.id());
            method(roles[i],m);if(i==8)type("GUIDE",m.descriptor.substring(1,m.descriptor.indexOf(')')));
        }
        for(int i=0;i<5;i++)text("ID_"+i,String.valueOf(ids.get(i)));
        for(int i=0;i<3;i++){type("CALLBACK_"+i,ctor.get(i).owner);text("KIND_"+i,String.valueOf(kinds.get(i)));}
    }
}
