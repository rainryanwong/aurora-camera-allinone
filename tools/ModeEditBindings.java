import com.aurora.camera.compat.editor.abi250.Dex250;
import com.aurora.camera.compat.editor.abi250.Dex250.Index;
import com.aurora.camera.compat.editor.abi250.Dex250.Method;
import java.io.IOException;

final class ModeEditBindings {
    static void emit(Index dex) throws IOException {
        Method matched = null, getItem = null;
        String idField = null;
        for (var c : dex.classes.values()) for (var m : c.methods) {
            if (!m.name.equals("getItemViewType") || !m.descriptor.equals("(I)I")) continue;
            boolean photo = false, director = false, mirror = false, fixed = false;
            Method item = null;
            String key = null;
            int[] code = m.code();
            for (int pc = 0; pc < code.length; pc += Dex250.width(code, pc)) {
                int op = code[pc] & 0xff;
                if (op == 0x13) {
                    int value = code[pc+1];
                    photo |= value == 163;
                    director |= value == 164;
                    mirror |= value == 224;
                    fixed |= value == 10 && pc+2 < code.length && (code[pc+2]&255) == 0x0f;
                }
                var call = m.methodAt(pc);
                if (call != null && call.owner.equals(c.name) && call.name.equals("getItem")
                        && call.descriptor.equals("(I)Lcom/android/camera/data/data/d;")) item = call;
                var field = m.fieldAt(pc);
                if (field != null && op == 0x54 && field.owner.equals("Lcom/android/camera/data/data/d;")
                        && field.type.equals("Ljava/lang/String;")) key = field.name;
            }
            if (!photo || !director || !mirror || !fixed || item == null || key == null) continue;
            if (matched != null) throw new IOException("Ambiguous fixed rows in More mode editor");
            matched = m;
            getItem = item;
            idField = key;
        }
        if (matched == null) throw new IOException("Fixed rows in More mode editor not found");
        CameraRole.emit("EDIT_MODE_TYPE", matched);
        CameraRole.emit("EDIT_MODE_ITEM", getItem);
        System.out.println("EDIT_MODE_ID\t" + idField);
        Method exit = CameraRole.find(dex, "L", "(Lcom/android/camera/module/v;)Z", null,
                "VideoCastExitDialogFragment", "camera2Module");
        Method membership = null;
        int[] instructions = exit.code();
        for (int pc = 0; pc < instructions.length; pc += Dex250.width(instructions, pc)) {
            Method call = exit.methodAt(pc);
            if (call == null || !call.descriptor.equals("(I)Z")) continue;
            if (membership != null) throw new IOException("Ambiguous bottom mode membership in " + exit.id());
            membership = call;
        }
        if (membership == null) throw new IOException("Missing bottom mode membership in " + exit.id());
        Method back = CameraRole.find(dex, "L", "()V", null, "configBack");
        CameraRole.emit("PINNED_EXIT", back);
        Method current = null;
        int[] code = back.code();
        for (int pc = 0; pc < code.length; pc += Dex250.width(code, pc)) {
            Method call = back.methodAt(pc);
            if (call != null && call.owner.equals(back.owner) && call.descriptor.equals("()I")) {
                if (current != null) throw new IOException("Multiple current modes in configBack");
                current = call;
            }
        }
        if (current == null) throw new IOException("Missing current mode in configBack");
        CameraRole.emit("PINNED_CURRENT", current);
        CameraRole.emit("PINNED_MEMBER", membership);
        Method saved = CameraRole.find(dex, "L", "(I)I", null, "pref_camera_mode_key_intent_");
        CameraRole.emit("PINNED_SAVED", saved);
        Method write = null, edit = null, apply = null;
        int[] reads = saved.code();
        for (int pc = 0; pc < reads.length; pc += Dex250.width(reads, pc)) {
            Method call = saved.methodAt(pc);
            if (call == null) continue;
            if (call.descriptor.equals("(ILjava/lang/String;)" + call.owner)) write = call;
            if (call.descriptor.equals("()" + call.owner)) edit = call;
            if (write != null && call.owner.equals(write.owner) && call.descriptor.equals("()V")) apply = call;
        }
        if (write == null || edit == null || apply == null || !edit.owner.equals(write.owner))
            throw new IOException("Missing native stored-mode migration in " + saved.id());
        CameraRole.emit("PINNED_WRITE", write);
        CameraRole.emit("PINNED_EDIT", edit);
        CameraRole.emit("PINNED_APPLY", apply);
        Method launch = null;
        for (var c : dex.classes.values()) for (Method m : c.methods) {
            if (!m.descriptor.contains(";ZZZ)") || !m.strings().contains("desk_widget_launch")) continue;
            if (launch != null) throw new IOException("Ambiguous launcher mode parser");
            launch = m;
        }
        if (launch == null) throw new IOException("Missing launcher mode parser");
        CameraRole.emit("PINNED_LAUNCH", launch);
        String info = launch.descriptor.substring(1, launch.descriptor.indexOf(';') + 1);
        System.out.println("PINNED_INTENT_INFO\t" + CameraRole.binary(info));
        var intents = dex.clazz(info).fields.stream().filter(f -> f.type.equals("Landroid/content/Intent;") && (f.flags & 8) == 0).toList();
        if (intents.size() != 1) throw new IOException("Unexpected number of launcher intents: " + intents.size());
        System.out.println("PINNED_INTENT_FIELD\t" + intents.get(0).name);
    }
}
