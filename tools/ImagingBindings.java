import com.aurora.camera.compat.editor.abi250.Dex250;
import com.aurora.camera.compat.editor.abi250.Dex250.Clazz;
import com.aurora.camera.compat.editor.abi250.Dex250.Index;
import com.aurora.camera.compat.editor.abi250.Dex250.Method;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** Locate changing profile queries from the operations that actually consume them. */
final class ImagingBindings {
    private static Method one(List<Method> values, String label) throws IOException {
        if (values.size() != 1) throw new IOException(label + ": expected 1, found " + values.size());
        return values.get(0);
    }
    private static Method method(Index dex, String owner, String name, String signature) throws IOException {
        Clazz type = dex.clazz(owner);
        if (type == null) throw new IOException("Missing " + owner);
        return one(type.methods.stream().filter(m -> m.name.equals(name) && m.descriptor.equals(signature)).toList(), owner + name);
    }
    private static List<Method> calls(Method m, String descriptor) throws IOException {
        List<Method> matches = new ArrayList<>();
        int[] code = m.code();
        for (int pc = 0; pc < code.length; pc += Dex250.width(code, pc)) {
            Method call = m.methodAt(pc);
            if (call != null && call.descriptor.equals(descriptor)) matches.add(call);
        }
        return matches;
    }
    private static void emitMethod(String role, Method m) {
        System.out.println(role + "\t" + m.owner.substring(1,m.owner.length()-1).replace('/','.') + "\t" + m.name);
    }
    private static Method literal(Index dex, String ownerPrefix, String signature, String anchor) throws IOException {
        List<Method> matches = new ArrayList<>();
        for (Clazz c : dex.classes.values()) if (c.name.startsWith(ownerPrefix)) {
            for (Method m : c.methods) if (m.descriptor.equals(signature) && m.strings().contains(anchor)) matches.add(m);
        }
        return one(matches,anchor);
    }

    private static void openGate(Index dex) throws IOException {
        Method ratio = literal(dex, "Lr2/", "(IILl9/g;)V", "open_gate");
        Method row = literal(dex, ratio.owner, "(Ljava/util/ArrayList;)V", "3x2");
        Method icon = one(calls(row, "(Ljava/lang/String;)I").stream().distinct().toList(), "native ratio icon");
        var providers = new java.util.LinkedHashSet<String>();
        int[] code = row.code();
        for (int pc = 0; pc < code.length; pc += Dex250.width(code, pc)) {
            var f = row.fieldAt(pc);
            if (f != null && (code[pc] & 255) == 0x62 && f.type.equals(icon.owner))
                providers.add(f.owner.substring(1,f.owner.length()-1).replace('/','.') + "\t" + f.name);
        }
        if (providers.size()!=1) throw new IOException("native ratio icon provider: "+providers);
        System.out.println("IMAGE_GATE_ICONS\t"+providers.iterator().next());
        emitMethod("IMAGE_GATE_BUILD",ratio);
        emitMethod("IMAGE_GATE_ROW",row);
        emitMethod("IMAGE_GATE_ICON",icon);
        emitMethod("IMAGE_GATE_ACTIVE",literal(dex,"Lcom/android/camera/data/data/", "(I)Z","open_gate"));
        emitMethod("IMAGE_GATE_LAYOUT",literal(dex,"L", "(II)I","configVariables mode:"));
        emitMethod("IMAGE_GATE_TRANSITION",literal(dex,"L", "(IILjava/lang/String;)I","2.39x1_new"));
        emitMethod("IMAGE_GATE_SESSION",literal(dex,"Ly3/", "(Ly3/x;)I","HSR60 eis off."));
    }
    private static Method fingerprint(Clazz c, String value) throws IOException {
        List<Method> out = new ArrayList<>();
        for (Method m : c.methods) if (m.fingerprint().equals(value)) out.add(m);
        return one(out, "fingerprint in " + c.name);
    }

    private static void hdr(Index dex) throws IOException {
        Method key = literal(dex,"Lr2/","()Ljava/lang/String;","ComponentConfigHdr");
        Clazz c = dex.clazz(key.owner);
        List<Method> builders = new ArrayList<>();
        for (Method m : c.methods) if (m.strings().contains("bokeh hdr result = NULL!!!") && m.descriptor.endsWith(";)V")) builders.add(m);
        Method build = one(builders,"still HDR component initializer");
        Method normal = fingerprint(c,"c4ba291f1f5241f13ef197f87af777ee1248dbba6957cb1a7a9d61cad0a713a7");
        Method cycle = fingerprint(c,"7b4789510979503b4e47c38bd41f0bd4b8434c8633166f9099c80d432827147b");
        emitMethod("IMAGE_HDR_BUILD",build);
        System.out.println("IMAGE_HDR_INPUT\t"+build.descriptor.substring(2,build.descriptor.indexOf(';')).replace('/','.'));
        emitMethod("IMAGE_HDR_CYCLE",cycle);
        emitMethod("IMAGE_HDR_NORMAL",normal);
        emitMethod("IMAGE_HDR_ICON",one(calls(normal,"(Ljava/lang/String;)I").stream().distinct().toList(),"still HDR icon provider"));
    }
    private static void render(Index dex) throws IOException {
        String night="Lcom/android/camera/features/mode/night/photo/NightModule;";
        String photo="Lcom/android/camera/features/mode/capture/CaptureModule;";
        Method create=method(dex,night,"onRenderEngineCreate","()V");
        Method destroy=method(dex,night,"onRenderEngineDestroy","()V");
        Method base=one(calls(create,"()V").stream().filter(m -> m.name.equals("onRenderEngineCreate")).toList(),"night base");
        emitMethod("IMAGE_RENDER_BASE",base);
        Method engine=null;
        int[] code=create.code();
        for(int pc=0;pc<code.length;pc+=Dex250.width(code,pc)) {
            Method call=create.methodAt(pc);
            if(call!=null && call.descriptor.startsWith("()L") && call.owner.startsWith("Lcom/android/camera/module/")){
                if(engine!=null)throw new IOException("Multiple preview engines");
                engine=call;
            }
        }
        if(engine==null) throw new IOException("Missing night preview engine");
        emitMethod("IMAGE_RENDER_ENGINE",engine);
        String engineType=engine.descriptor.substring(2);
        for(Method lifecycle:new Method[]{create,destroy}) {
            List<Method> nodes=new ArrayList<>();code=lifecycle.code();
            for(int pc=0;pc<code.length;pc+=Dex250.width(code,pc)){
                Method m=lifecycle.methodAt(pc);
                if(m!=null && m.owner.equals(engineType) && m.descriptor.startsWith("(LKu/d;)"))nodes.add(m);
            }
            emitMethod(lifecycle==create?"IMAGE_RENDER_ADD":"IMAGE_RENDER_REMOVE",one(nodes.stream().distinct().toList(),"render node"));
        }
        emitMethod("IMAGE_RENDER_STYLE",one(calls(method(dex,photo,"onRenderEngineCreate","()V"),"()Z"),"picture style supported"));
    }
    static void emit(Index dex) throws IOException {
        openGate(dex);
        hdr(dex);
        render(dex);
        NightImagingBindings.emit(dex);
        TransitionBindings.emit(dex);
        Method night = method(dex, "Lcom/android/camera/features/mode/night/photo/NightModuleEntry;", "support", "()Z");
        Method video = method(dex, "Lcom/android/camera/features/mode/night/video/NightVideoModuleEntry;", "support", "()Z");
        List<Method> combined = calls(video,"()Z");
        Method photoGate = one(calls(night,"()Z"), "night photo profile");
        if (combined.size()!=2 || !combined.get(0).id().equals(photoGate.id()) || !combined.get(1).owner.equals(photoGate.owner))
            throw new IOException("Night video profile checks changed");
        System.out.println("IMAGE_NIGHT_VIDEO_PROFILE_METHOD\t" + combined.get(1).name);

        Method init = one(calls(method(dex, "Lcom/android/camera/features/mode/night/photo/NightModule;", "supportEvOverlap","()Z"), "()V"),"night EV init");
        List<Method> ev = new ArrayList<>();
        for (Clazz owner : dex.classes.values()) {
            if (!"Lcom/android/camera/data/data/c;".equals(owner.superType)) continue;
            boolean exposure = false;
            for (Method m : owner.methods) if (m.strings().contains("ComponentManuallyEV")) {exposure=true; break;}
            if (!exposure) continue;
            for (Method m : owner.methods) if ((m.flags & 8)!=0 && m.descriptor.equals("(I)Z")
                    && calls(m,"()V").stream().anyMatch(c -> c.id().equals(init.id()))) ev.add(m);
        }
        emitMethod("IMAGE_EV_MODES",one(ev,"night exposure modes"));
        Method audio = method(dex, init.owner, "C1", "()Z");
        List<Method> gates = calls(audio,"()Z");
        if (gates.size()!=3 || !gates.get(0).owner.equals(init.owner) || !gates.get(1).owner.equals(photoGate.owner)
                || !gates.get(2).owner.equals(photoGate.owner)) throw new IOException("Audio profile queries changed");
        System.out.println("IMAGE_AUDIO_EXCLUSION_METHOD\t" + gates.get(1).name);
        System.out.println("IMAGE_AUDIO_PROFILE_METHOD\t" + gates.get(2).name);
    }
}
