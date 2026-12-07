import com.aurora.camera.compat.editor.abi250.Dex250;
import com.aurora.camera.compat.editor.abi250.Dex250.Index;
import com.aurora.camera.compat.editor.abi250.Dex250.Method;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

final class DirectorMenuBindings {
    static void emit(Index dex) throws IOException {
        String expand = "(Lcom/android/camera/data/data/c;Landroid/view/View;I)V";
        DirectorBindings.emit("EXPAND_MENU_LINE", unique(dex, "LR6/s1;", expand));
        DirectorBindings.emit("EXPAND_TOP_LINE", unique(dex, "LR6/o1;", expand));
        DirectorBindings.emit("MENU_RESOURCE", unique(dex, "Lb5/i$b;", "(I)Lb5/a;"));
        List<Method> masterResources = new ArrayList<>();
        for (var owner : dex.classes.values()) {
            if (!owner.interfaces.contains("Lb5/i$b;")) continue;
            for (Method method : owner.methods) if (method.descriptor.equals("(I)Lb5/a;")) {
                int[] body = method.code();
                for (int pc = 0; pc < body.length; pc += Dex250.width(body, pc)) {
                    Method call = method.methodAt(pc);
                    if (call != null && call.owner.equals("Lr2/i;") && call.descriptor.equals("()I")) {
                        masterResources.add(method);
                        break;
                    }
                }
            }
        }
        if (masterResources.size() != 1) throw new IOException("Master recording format menu renderer: " + masterResources.size());
        DirectorBindings.emit("MASTER_RESOURCE", masterResources.get(0));
        Method build = DirectorBindings.find(dex, "LX9/", "(I)Lb5/i;", "Illegal config item: ", false);
        DirectorBindings.emit("BUILD_ITEM", build);
        Method editor = DirectorBindings.find(dex, "LY9/", "(Ljava/util/ArrayList;)V", "top_edit_menu_tag", false);
        DirectorBindings.emit("BIND_EDITOR", editor);
        DirectorBindings.emit("COLLECT_EDITOR", DirectorBindings.find(dex, editor.owner, "()Ljava/util/ArrayList;",
                "5e8e64c9321b22f85ad7816cca6ae2500c5456a09d73a8812c57046f5db0277f", true));
        Method row = DirectorBindings.find(dex, "LY9/", null,
                "5af9988ad62666010e9bf6e175086fd60cc6a36687bae43ccdcc7c99051d7c2a", true);
        DirectorBindings.emit("BIND_EDITOR_ITEM", row);
        System.out.println("DIRECTOR_EDITOR_HOLDER\t" + DirectorBindings.binary(row.descriptor.substring(1, row.descriptor.indexOf(';') + 1)));
        Method layout = DirectorBindings.find(dex, "LY9/", "(ILjava/util/Optional;)Ljava/util/ArrayList;",
                "initConfigItem: topMenuData = ", false);
        DirectorBindings.emit("DEFAULT_LAYOUT", layout);
        List<Method> editable = dex.clazz(layout.owner).methods.stream().filter(m -> m.descriptor.equals(layout.descriptor) && !m.name.equals(layout.name)).toList();
        if (editable.size() != 1) throw new IOException("Director editable item lookup: " + editable.size());
        DirectorBindings.emit("EDITABLE_IDS", editable.get(0));
        DirectorBindings.emit("MENU_TOPBAR", DirectorBindings.find(dex, "LX9/", "(ILjava/util/Optional;Z)Ljava/util/List;",
                "getTopConfigItemList: topConfigItems = ", false));
        List<Method> candidates = new ArrayList<>();
        for (var owner : dex.classes.values()) if (owner.name.startsWith("Lp5/")) {
            for (Method method : owner.methods) if (method.descriptor.equals("()Ljava/util/List;")) {
                String body = method.fingerprint();
                if (body.equals("9cf8eb9435c4827b40aa169bfff299469c8fe442366bdbb7aa3439bcb7ceb05e")
                        || body.equals("06684411c344c3c9c634879fc5f7a9cd71622e92d30f161b72c5c27fc89cabfb")) candidates.add(method);
            }
        }
        if (candidates.size() != 1) throw new IOException("Director drop-down item list: " + candidates.size());
        DirectorBindings.emit("DROPDOWN", candidates.get(0));
        Method hdr = DirectorBindings.find(dex, "Lcom/android/camera/fragment/settings/CameraCamcorderPreferenceFragment;", "()V", "pref_camera_peak_video_key", false);
        String featureType = dex.clazz("LPe/b;").fields.stream().filter(f -> f.name.equals("e")).findFirst().orElseThrow().type;
        List<Method> feature = new ArrayList<>();
        int[] code = hdr.code();
        for (int pc = 0; pc < code.length; pc += Dex250.width(code, pc)) {
            Method call = hdr.methodAt(pc);
            if (call != null && call.owner.equals(featureType) && call.descriptor.equals("()Z")) feature.add(call);
        }
        if (feature.size() != 1) throw new IOException("Native video peaking availability: " + feature.size());
        System.out.println("DIRECTOR_SUPPORTS_PEAKING\t" + feature.get(0).name);
    }

    static Method unique(Index dex, String owner, String descriptor) throws IOException {
        List<Method> methods = dex.clazz(owner).methods.stream().filter(m -> m.descriptor.equals(descriptor)).toList();
        if (methods.size() != 1) throw new IOException("Director menu " + owner + descriptor + ": " + methods.size());
        return methods.get(0);
    }
}
