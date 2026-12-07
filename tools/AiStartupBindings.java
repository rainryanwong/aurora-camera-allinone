import com.aurora.camera.compat.editor.abi250.Dex250;
import com.aurora.camera.compat.editor.abi250.Dex250.Field;
import com.aurora.camera.compat.editor.abi250.Dex250.Index;
import com.aurora.camera.compat.editor.abi250.Dex250.Method;
import java.io.IOException;
import java.util.ArrayList;

final class AiStartupBindings {
    static void emit(Index dex) throws IOException {
        Method entry=dex.clazz("Lcom/android/camera/features/mode/ai/AiModuleEntry;").methods.stream()
                .filter(m->m.name.equals("support") && m.descriptor.equals("()Z")).findFirst().orElseThrow();
        Method deviceCheck=entry.methodAt(0);
        if(deviceCheck==null || !deviceCheck.descriptor.equals("()I"))throw new IOException("AI entry model check changed");
        var candidates=new ArrayList<Method>();
        for(var c:dex.classes.values()) {
            if(!c.interfaces.contains("Ljava/lang/Runnable;"))continue;
            for(var m:c.methods) {
                if(!m.name.equals("run") || !m.descriptor.equals("()V"))continue;
                for(int pc=0,code[]=m.code();pc<code.length;pc+=Dex250.width(code,pc)) {
                    Method call=m.methodAt(pc);
                    if(call!=null && call.id().equals(deviceCheck.id())){candidates.add(m);break;}
                }
            }
        }
        if(candidates.size()!=1)throw new IOException("AI startup model check in "+candidates.size()+" runnables");
        Method run=candidates.get(0);
        int[] code=run.code();
        Field variant=null,activity=null,handler=null;
        int branch=-1,sendCount=0;
        for(int pc=0;pc<code.length;pc+=Dex250.width(code,pc)) {
            int op=code[pc]&255;
            if(op==0x2b && pc>=2) {
                int table=pc+code[pc+1]+(code[pc+2]<<16);
                if(code[table]!=0x0100 || code[table+1]!=1 || code[table+2]!=0 || code[table+3]!=0)continue;
                variant=run.fieldAt(pc-2);
                branch=pc+code[table+4]+(code[table+5]<<16);

            }
            Method call=run.methodAt(pc);
            if(call==null || !call.id().equals(deviceCheck.id()))continue;
            // mode == 168, odd model result, then post the mismatch message and return.
            if(branch<0 || pc<branch || code[pc-3]!=168 || (code[pc-2]&255)!=0x33
                    || (code[pc+3]&255)!=0x0a || (code[pc+4]&255)!=0xdc || (code[pc+5]>>>8)!=2
                    || (code[pc+6]&255)!=0x38 || (code[pc+8]&255)!=0x13 || code[pc+9]!=11
                    || (code[pc+13]&255)!=0x0e || pc-2+(short)code[pc-1]!=pc+13
                    || pc+6+(short)code[pc+7]!=pc+13)throw new IOException("AI mode/mismatch decision changed");
            Method send=run.methodAt(pc+10);
            if(send==null || !send.id().equals("Landroid/os/Handler;->sendEmptyMessage(I)Z"))
                throw new IOException("AI mismatch notification changed");
            int receiver=code[pc+12]&15;
            for(int at=branch;at<pc;at+=Dex250.width(code,at)) {
                Field f=run.fieldAt(at);
                if(f!=null && f.owner.equals(run.owner) && f.type.equals("Lcom/android/camera/Camera;"))activity=f;
                if(f!=null && (code[at]&255)==0x54 && ((code[at]>>>8)&15)==receiver
                        && dex.clazz(f.type)!=null && "Landroid/os/Handler;".equals(dex.clazz(f.type).superType))handler=f;
            }
            sendCount++;
        }
        if(sendCount!=1 || variant==null || !variant.type.equals("I") || activity==null
                || !activity.owner.equals(run.owner) || !activity.type.equals("Lcom/android/camera/Camera;") || handler==null)
            throw new IOException("AI startup camera and handler capture changed");
        CameraRole.emit("AI_STARTUP",run);
        System.out.println("AI_STARTUP_VARIANT\t"+variant.name);
        System.out.println("AI_STARTUP_ACTIVITY\t"+activity.name);
        System.out.println("AI_STARTUP_HANDLER\t"+CameraRole.binary(handler.owner)+"\t"+handler.name);
    }
}
