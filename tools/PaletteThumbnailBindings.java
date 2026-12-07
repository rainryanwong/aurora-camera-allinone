import com.aurora.camera.compat.editor.abi250.Dex250;
import com.aurora.camera.compat.editor.abi250.Dex250.Field;
import com.aurora.camera.compat.editor.abi250.Dex250.Index;
import com.aurora.camera.compat.editor.abi250.Dex250.Method;
import java.io.IOException;

final class PaletteThumbnailBindings {
    static void emit(Index dex) throws IOException {
        Method early=DirectorBindings.find(dex,"L",null,"generateEarlyPictureData: filter id > ",false);
        String task=early.descriptor.substring(early.descriptor.indexOf(')')+1);
        Method parser=DirectorBindings.find(dex,"L","("+task+")Z","parser Preview ",false);
        String base=dex.clazz(parser.owner).superType;
        var gates=dex.clazz(base).methods.stream().filter(m->(m.flags&8)!=0 && m.descriptor.equals(parser.descriptor)).toList();
        if(gates.size()!=1)throw new IOException("Preview effect gate: "+gates.size());
        Method gate=gates.get(0);
        Field effect=null,scripts=null,shot=null,kind=null,mode=null;
        int[] code=early.code();
        for(int pc=0;pc<code.length;pc+=Dex250.width(code,pc)) {
            Method m=early.methodAt(pc);
            if(m!=null && m.id().equals("Lcom/xiaomi/camera/mivi/filter/MIVIRenderTag;->getCandyParams()Ljava/util/ArrayList;")){
                int result=pc+Dex250.width(code,pc),get=result+1,put=get+2;
                if((code[result]&255)==0x0c && (code[get]&255)==0x54 && (code[put]&255)==0x5b){
                    effect=early.fieldAt(get);scripts=early.fieldAt(put);
                }
            }
            if((code[pc]&255)!=0x54 || pc+5>=code.length)continue;
            int literal=pc+2,put=pc+3;
            if((code[literal]&0xf0ff)==0xf012 && (code[put]&255)==0x59
                    && (code[literal]>>>8&15)==(code[put]>>>8&15)
                    && early.fieldAt(pc).owner.equals(task) && early.fieldAt(put).owner.equals(early.fieldAt(pc).type)){
                // The stock builder marks the quick-view task as -1, then sets its module id.
                for(int at=put+2;at<code.length && at<put+20;at+=Dex250.width(code,at)){
                    Field next=early.fieldAt(at);
                    if(next!=null && (code[at]&255)==0x59 && next.owner.equals(early.fieldAt(put).owner)){
                        shot=early.fieldAt(pc);kind=early.fieldAt(put);mode=next;break;
                    }
                }
            }
        }
        if(effect==null || scripts==null || !effect.owner.equals(task) || !scripts.owner.equals(effect.type)
                || !scripts.type.equals("Ljava/util/ArrayList;") || shot==null || kind==null || mode==null)
            throw new IOException("Preview task style script or shot metadata changed");
        Method overlay=DirectorBindings.find(dex,"L",null,"apply effect For AIWatermark start",false);
        String request=overlay.descriptor.substring(1,overlay.descriptor.indexOf(';')+1);
        Method render=DirectorBindings.find(dex,"L","()V","CopyInput@",false);
        var makers=dex.clazz(base).methods.stream().filter(m->m.descriptor.contains(task+")L")).toList();
        Method maker=null;
        Field pairField=null,buffer=null,size=null,format=null,luts=null;
        for(Method m:makers) {
            String pair=m.descriptor.substring(m.descriptor.indexOf(')')+1);
            boolean constructs=false;
            for(int pc=0, ins[]=m.code();pc<ins.length;pc+=Dex250.width(ins,pc)) {
                Method call=m.methodAt(pc);
                if(call!=null && call.owner.equals(request) && call.name.equals("<init>")) constructs=true;
                Field f=m.fieldAt(pc);
                if(constructs && f!=null && f.owner.equals(pair) && (ins[pc]&255)==0x5b) {maker=m;pairField=f;}
            }
        }
        boolean seenBitmap=false;
        for(int pc=0,ins[]=render.code();pc<ins.length;pc+=Dex250.width(ins,pc)) {
            Field f=render.fieldAt(pc);
            if(f==null || !f.owner.equals(request)) continue;
            if(f.type.equals("Landroid/hardware/HardwareBuffer;"))buffer=f;
            if(f.type.equals("Landroid/util/Size;") && size==null)size=f;
            if(f.type.equals("Z") && seenBitmap && format==null)format=f;
            if(f.type.equals("Ljava/util/ArrayList;") && format==null){luts=f;seenBitmap=true;}
        }
        if(maker==null || pairField==null || buffer==null || size==null || format==null || luts==null)
            throw new IOException("Stock JPEG preview GPU request fields changed");
        CameraRole.emit("PALETTE_THUMB_MAKER",maker);
        CameraRole.emit("PALETTE_THUMB_OVERLAY",overlay);
        System.out.println("PALETTE_THUMB_RENDER_REQUEST\t"+CameraRole.binary(request));
        for(Object[] pair:new Object[][]{{"PAIR",pairField},{"BUFFER",buffer},{"SIZE",size},{"FORMAT",format},{"LUTS",luts}}){
            Field f=(Field)pair[1]; System.out.println("PALETTE_THUMB_"+pair[0]+"\t"+f.name);
        }
        CameraRole.emit("PALETTE_THUMB_GATE",gate);
        System.out.println("PALETTE_THUMB_TASK\t"+CameraRole.binary(task));
        for(Object[] pair:new Object[][]{{"EFFECT",effect},{"SCRIPTS",scripts},{"SHOT",shot},{"KIND",kind},{"MODE",mode}}){
            Field f=(Field)pair[1];System.out.println("PALETTE_THUMB_"+pair[0]+"\t"+f.name);
        }
    }
}
