import com.aurora.camera.compat.editor.abi250.Dex250;
import com.aurora.camera.compat.editor.abi250.Dex250.Index;
import com.aurora.camera.compat.editor.abi250.Dex250.Method;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

final class GripApertureBindings {
    private record Invocation(int pc,Method target) {}
    static void emit(Index dex)throws IOException{
        Method wheel=DirectorBindings.find(dex,"Lr6/","(Landroid/view/MotionEvent;ZLjava/lang/String;)V","onCustomizeWheelScroll: wheelFunction: ",false);
        DirectorBindings.emit("GRIP_AP_WHEEL",wheel);
        int[] code=wheel.code();List<Invocation> calls=new ArrayList<>();
        for(int pc=0;pc<code.length;pc+=Dex250.width(code,pc)){Method call=wheel.methodAt(pc);if(call!=null)calls.add(new Invocation(pc,call));}
        int manager=-1;
        for(int i=0;i<calls.size();i++)if(calls.get(i).target.name.equals("getApertureManager")){if(manager!=-1)throw new IOException("Grip aperture manager ambiguity");manager=i;}
        if(manager<8)throw new IOException("Grip aperture manager missing");
        DirectorBindings.emit("GRIP_AP_MODULE",calls.get(manager-2).target);
        List<Invocation> section=new ArrayList<>();section.add(calls.get(manager-6));
        for(int i=manager+1;i<calls.size();i++){
            Invocation x=calls.get(i);
            if(x.target.name.equals("<init>"))section.add(x);
            if(section.size()==6)break;
        }
        String[] names={"ENABLED","BUSY","HIDE","APPLY","REFRESH","HINT"};
        String[] signatures={"(I)V","(I)V","(IB)V","(Ljava/lang/String;I)V","(I)V",""};
        int[] args={1,1,1,2,1,2};
        for(int i=0;i<names.length;i++){
            Invocation x=section.get(i);
            if(!x.target.name.equals("<init>") || i<5 && !x.target.descriptor.equals(signatures[i]))throw new IOException("Grip aperture "+names[i]+" constructor "+x.target.id());
            boolean legacyHint=x.target.descriptor.equals("(IILjava/lang/Object;)V");
            if(i==5){
                if(!legacyHint && !x.target.descriptor.equals("(Lv2/k;I)V"))throw new IOException("Grip aperture hint "+x.target.id());
                System.out.println("GRIP_AP_OLD_HINT\t"+legacyHint);
            }
            System.out.println("GRIP_AP_"+names[i]+"\t"+DirectorBindings.binary(x.target.owner));
            if(i==5 && !legacyHint)System.out.println("GRIP_AP_HINT_ARG\t256");
            if(i<5 || legacyHint) {
                int reg=(code[x.pc+2]>>(4*args[i]))&15;
                int last=Integer.MIN_VALUE;
                for(int pc=0;pc<x.pc;pc+=Dex250.width(code,pc)){
                    int op=code[pc]&255;
                    if(op==0x12 && ((code[pc]>>8)&15)==reg)last=(byte)(code[pc]>>>8)>>4;
                    if(op==0x13 && (code[pc]>>>8)==reg)last=(short)code[pc+1];
                }
                if(last<0||last>32)throw new IOException("Grip aperture callback "+names[i]+" discriminator "+last);
                System.out.println("GRIP_AP_"+names[i]+"_ARG\t"+last);
            }
        }
        DirectorBindings.emit("GRIP_AP_MESSAGE",LensRouteBindings.call(wheel,"LR6/m1;","(ILjava/lang/String;J)V"));
    }
}
