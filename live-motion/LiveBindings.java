import com.aurora.camera.compat.editor.abi250.Dex250;
import com.aurora.camera.compat.editor.abi250.Dex250.*;
import java.io.IOException;
import java.util.*;

/** Follow the stock MasterLive capture, recorder and completion contracts while building its companion APK. */
class LiveBindings {
    private static Method find(Index dex,String prefix,String descRegex,String word,String fp)throws IOException {
        List<Method> found=new ArrayList<>();
        for(var c:dex.classes.values()) if(c.name.startsWith(prefix)) for(var m:c.methods) {
            if(!m.descriptor.matches(descRegex))continue;
            if(word!=null&&!m.strings().contains(word))continue;
            if(fp!=null&&!fp.equals(m.fingerprint()))continue;
            found.add(m);
        }
        if(found.size()!=1)throw new IOException(prefix+" "+word+" matches "+found.size());
        return found.get(0);
    }
    private static String bin(String desc){return CameraRole.binary(desc);}
    private static void val(String k,String v){System.out.println(k+"\t"+v);}
    private static void role(String k,Method m){val(k+"_OWNER",bin(m.owner));val(k+"_METHOD",m.name);}
    private static Method uniqueCall(Method caller, String owner, String descriptor) throws IOException {
        List<Method> matches = new ArrayList<>();
        int[] code = caller.code();
        for (int pc = 0; pc < code.length; pc += Dex250.width(code, pc)) {
            Method call = caller.methodAt(pc);
            if (call != null && call.descriptor.equals(descriptor) && (owner == null || owner.equals(call.owner))) {
                matches.add(call);
            }
        }
        if (matches.size() != 1) throw new IOException(caller.id() + " expected one call " + descriptor + ", found " + matches.size());
        return matches.get(0);
    }
    private static Field onlyField(Clazz c,String type)throws IOException{
        var fields=c.fields.stream().filter(f->f.type.equals(type)).toList();
        if(fields.size()!=1)throw new IOException(c.name+" fields of "+type+": "+fields.size());
        return fields.get(0);
    }
    public static void main(String[] args)throws Exception{
        Index dex=Dex250.readApk(args[0]);
        Method direction = find(dex, "L", "\\(\\)V", "updateMasterLiveZoomInOut: ", null);
        role("DIRECTION", direction);
        role("SAVE_RANGE", uniqueCall(direction, null, "(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)V"));
        Clazz master = dex.clazz("Lcom/android/camera/features/mode/masterlive/MasterLiveModule;");
        Method frame = master.methods.stream().filter(m -> m.descriptor.equals("(Landroid/util/Range;ILandroid/animation/ValueAnimator;)V")).findFirst().orElseThrow();
        Method zoom = uniqueCall(frame, null, "(FI)V");
        role("PREVIEW_ZOOM", zoom);
        val("ZOOM_PROTOCOL", uniqueCall(frame, zoom.owner, "()" + zoom.owner).name);
        Method type=CameraRole.find(dex,"Lcom/android/camera/data/data/","(I)Ljava/lang/String;",
                "09e2e55c7edd073c289d260b28c1dcbb535b70f8486b045279c6862de79ee435");
        role("MODE",type);
        Method snap=find(dex,"LGm/","\\(L[^;]+;L[^;]+;ZI\\)V","snapshot err = ",null);
        role("SNAP",snap);
        var fields=snap.descriptor.substring(1).split(";",3);
        val("TASK",bin(fields[0]+";"));val("CALLBACK",bin(fields[1]+";"));
        val("IMAGE_CALLBACK",onlyField(dex.clazz(snap.owner),"Lcom/android/camera/features/mode/masterlive/MasterLiveModule$a;").name);
        role("DELIVER",find(dex,"Ll7/","\\(L[^;]+;Landroid/hardware/camera2/CaptureResult;Landroid/hardware/camera2/CameraCharacteristics;Ljava/lang/String;Ljava/util/function/IntFunction;\\)V","onParallelProcessFinish: pending: ",null));
        Method done=find(dex,"L","\\(\\)V","onLivePhotoImageAllReceive",null);
        val("DONE",bin(done.owner));val("DONE_CASE",""+CameraRole.switchCaseForString(done,"onLivePhotoImageAllReceive"));
        Method rec=find(dex,"LGm/","\\(IL[^;]+;Ljava/lang/Object;IZZLjava/lang/String;ZI\\)Z","snapshot use hal timestamp",null);
        val("REC_EVENT",bin(rec.descriptor.substring(2,rec.descriptor.indexOf(';')+1)));
        val("REC_CONFIG",onlyField(dex.clazz(rec.owner),"LGm/c;").name);
        Method base=find(dex,"LHm/","\\(IJZZZ\\)L[^;]+;","MediaCodec has not been started yet","2f349b92c43f522ec4580c09eafa9ad9d15edf2be6ff190779c2b19be95b03ca");
        val("ENC_BASE",bin(base.owner));val("WINDOW",bin(base.descriptor.substring(base.descriptor.indexOf(')')+1)));
        val("ENC_VIDEO",bin(find(dex,"LHm/","\\(IJZZZ\\)L[^;]+;","CircularVideoEncoderV2","d692b05c447578485de86e8231caf022cb63a31efc1d8b0c8173e8113053b517").owner));
        Method apply=find(dex,"Ll9/","\\(Landroid/hardware/camera2/CaptureRequest\\$Builder;L[^;]+;L[^;]+;\\)V","applyTargetZoom:",null);
        role("APPLY_ZOOM",apply);
        String values=apply.descriptor.split(";")[2]+";";val("VALUES",bin(values));
        Method transform=CameraRole.find(dex,"LW6/","(F)F","f3d34f805d32752bcdfc0284fb55fd91d03eeeb4dce06e004e20a4e9ce0801c1");
        role("ZOOM_TRANSFORM",transform);
        List<String> consumers=new ArrayList<>();
        for(var c:dex.classes.values())if(c.name.startsWith("Ll9/"))for(var m:c.methods)
            if(m.descriptor.equals("(Ljava/lang/Object;)V")&&m.strings().contains("isMasterLiveFeatureSwitchOn targetZoomRatio = "))consumers.add(bin(c.name));
        if(consumers.size()!=2)throw new IOException("Expected both still request builders: "+consumers);val("CONSUMERS",String.join(",",consumers));
        Clazz consumer=dex.clazz("L"+consumers.get(0).replace('.','/')+";");
        var shot=consumer.fields.stream().filter(f->f.name.equals("a")).findFirst().orElseThrow();
        for(Clazz c=dex.clazz(shot.type);c!=null;c=dex.clazz(c.superType))for(var f:c.fields){
            if(!f.name.equals("b"))continue;
            var device=dex.clazz(f.type);if(device==null)continue;
            for(var field:device.fields)if(field.name.equals("E")){
                var config=dex.clazz(field.type);
                if(config!=null && config.fields.stream().anyMatch(v->v.name.equals("a")&&v.type.equals(values))) {
                    val("SHOT_BASE",bin(c.name));val("PHYSICAL",bin(device.name));return;
                }
            }
        }
        throw new IOException("Missing native still request owner for target zoom");
    }
}
