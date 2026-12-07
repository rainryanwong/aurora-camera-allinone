import com.aurora.camera.compat.editor.abi250.Dex250;
import com.aurora.camera.compat.editor.abi250.Dex250.Method;
import com.aurora.camera.compat.editor.abi250.Dex250.Index;
import java.io.IOException;
import java.util.ArrayList;

final class EvBindings {
    static void emit(Index dex) throws IOException {
        var factory = CameraRole.find(dex, "Lcom/android/camera/features/mode/capture/", "(Landroid/content/Context;I)LZ4/c;", null);
        CameraRole.emit("BOTTOM_EV_FACTORY",factory);
        int[] code=factory.code(); int variant=-1;
        String click=null; int clickVariant=-1;
        for(int pc=0;pc<code.length;pc+=Dex250.width(code,pc)) {
            int op=code[pc]&255;
            if(op==0x22) {
                var type=dex.clazz(factory.typeAt(pc));
                if(type!=null && type.interfaces.contains("Landroid/view/View$OnClickListener;")) {
                    if(click!=null) throw new IOException("Multiple EV click listeners");
                    click=type.name;
                }
            }
            if(op==0x12) variant=(short)code[pc]>>12;
            if(op==0x13) variant=(short)code[pc+1];
            var call=factory.methodAt(pc);
            if(call==null || !call.name.equals("<init>")) continue;
            if(call.owner.equals(click) && call.descriptor.equals("(I)V")) clickVariant=variant;
        }
        if(click==null) throw new IOException("Missing EV click listener");
        System.out.println("BOTTOM_EV_CLICK\t"+CameraRole.binary(click));
        System.out.println("BOTTOM_EV_VARIANT\t"+clickVariant);
        var sources=new ArrayList<Method>();
        for(var clazz:dex.classes.values()){
            if (!clazz.interfaces.contains("Ljava/util/function/Function;")) continue;
            for(var m:clazz.methods) if(m.name.equals("apply") && m.descriptor.equals("(Ljava/lang/Object;)Ljava/lang/Object;")){
                int[] c=m.code();
                for(int pc=0;pc<c.length;pc+=Dex250.width(c,pc)){
                    var call=m.methodAt(pc);
                    if(call!=null && call.owner.equals("Ly3/t;") && call.name.equals("f") && call.descriptor.equals("()Ljava/util/List;")) sources.add(m);
                }
            }
        }
        if(sources.size()!=1) throw new IOException("Ambiguous mode UI list function "+sources.size());
        Method lambda=sources.get(0); CameraRole.emit("BOTTOM_EV_LIST",lambda);
        code=lambda.code();
        for(int pc=0;pc<code.length;pc+=Dex250.width(code,pc)) if((code[pc]&255)==0x2b) {
            int table=pc+code[pc+1]+(code[pc+2]<<16);
            // The direct mode protocol call belongs to the default branch on these stocks.
            for(int at=pc+3;at<code.length;at+=Dex250.width(code,at)){
                var call=lambda.methodAt(at);
                if(call!=null && call.owner.equals("Ly3/t;") && call.name.equals("f") && code[table+2]==0 && code[table+3]==0) {
                    System.out.println("BOTTOM_EV_ALTERNATIVES\t"+code[table+1]); return;
                }
                if((code[at]&255)==0x11)break;
            }
        }
        throw new IOException("Mode UI list moved out of its default branch");
    }
}
