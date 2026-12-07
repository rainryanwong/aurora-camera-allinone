import com.aurora.camera.compat.editor.abi250.Dex250;
import com.aurora.camera.compat.editor.abi250.Dex250.Clazz;
import com.aurora.camera.compat.editor.abi250.Dex250.Index;
import com.aurora.camera.compat.editor.abi250.Dex250.Method;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** Follow the native quality-list builder and its preference reader to their shared LUT check. */
final class FilterBindings {
    static void emit(Index dex) throws IOException {
        FilterWorkspaceBindings.emit(dex);
        FilterPanelBindings.emit(dex);
        FilterVideoBindings.emit(dex);
        FilterRecipeBindings.emit(dex);
        NaturalStyleBindings.emit(dex);
        ClassicStyleBindings.emit(dex);
        AiMenuBindings.emit(dex);
        AiButtonBindings.emit(dex);
        StreetBindings.emit(dex);
        photoStyle(dex);
        unlimited(dex);
        List<Method> builders = new ArrayList<>();
        for (Clazz type : dex.classes.values()) {
            if (!"Lcom/android/camera/data/data/c;".equals(type.superType)) continue;
            for (Method method : type.methods) {
                if (method.descriptor.matches("\\(L[^;]+;Ljava/util/ArrayList;IL[^;]+;I\\)V")
                        && method.strings().containsAll(List.of("8,120", "3001,24", "6,60"))) {
                    builders.add(method);
                }
            }
        }
        Method builder = single(builders, "video quality list");
        List<Method> preferences = new ArrayList<>();
        for (Method method : dex.clazz(builder.owner).methods) {
            if (method.descriptor.equals("(ILjava/lang/String;Z)Ljava/lang/String;")
                    && method.strings().containsAll(List.of("3001", "6"))) preferences.add(method);
        }
        Method preference = single(preferences, "preferred video quality");
        List<Method> predicates = new ArrayList<>();
        List<String> builderChecks = checks(builder).stream().map(Method::id).toList();
        for (Method check : checks(preference)) if (builderChecks.contains(check.id())) predicates.add(check);
        Method predicate = single(predicates, "shared video LUT predicate");
        emitMethod("VLQ_LIST", builder);
        emitMethod("VLQ_PREF", preference);
        emitMethod("VLQ_FILTER", predicate);
        String[] args = builder.descriptor.split(";");
        System.out.println("VLQ_CONFIG\t" + binary(args[0].substring(1) + ";"));
        System.out.println("VLQ_CAPS\t" + binary(args[2].substring(1) + ";"));
    }
    private static void unlimited(Index dex) throws IOException {
        Clazz menu = dex.clazz("Lcom/android/camera/features/mode/capture/f;");
        Clazz owner = dex.clazz(menu.superType);
        Clazz base = dex.clazz("LU9/a;");
        Clazz row = dex.clazz(dex.clazz("Lcom/android/camera/features/mode/capture/e;").superType);
        System.out.println("FILTER_PANEL" + "\t" + binary(owner.name));
        System.out.println("FILTER_ROW" + "\t" + binary(row.name));
        System.out.println("FILTER_WORKSPACES" + "\t" + binary(base.superType));
        List<Method> selections = new ArrayList<>(), hints = new ArrayList<>(), limits = new ArrayList<>();
        for (Method m : owner.methods) {
            if (m.descriptor.equals("(II)V") && m.strings().contains("notifyItemChanged when mStyleAdapter is null")) selections.add(m);
        }
        emitMethod("FILTER_NOTIFY", single(selections, "filter item change"));
        for (Method m : menu.methods) {
            int[] code = m.code();
            if (m.descriptor.equals("()I") && code.length == 3 && (code[0] & 255) == 0x13 && code[1] == 15) limits.add(m);
            if (!m.descriptor.equals("()Ljava/lang/String;")) continue;
            boolean formatted = false, stockLimit = false;
            for (int pc = 0; pc < code.length; pc += Dex250.width(code, pc)) {
                Method call = m.methodAt(pc);
                if (call != null && call.name.equals("getString") && call.descriptor.equals("(I[Ljava/lang/Object;)Ljava/lang/String;")) formatted = true;
                if ((code[pc] & 255) == 0x13 && code[pc + 1] == 15) stockLimit = true;
            }
            if (formatted && stockLimit) hints.add(m);
        }
        emitMethod("FILTER_LIMIT", single(limits, "camera filter capacity"));
        Method hint = single(hints, "filter capacity hint");
        emitMethod("FILTER_HINT", hint);
        List<Integer> resources = new ArrayList<>();
        int[] code = hint.code();
        for (int pc = 0; pc < code.length; pc += Dex250.width(code, pc)) {
            if ((code[pc] & 255) == 0x14 && (code[pc+2] >>> 8) == 0x7f)
                resources.add(code[pc + 1] | code[pc + 2] << 16);
        }
        if (resources.size() != 1) throw new IOException("filter capacity string: " + resources);
        System.out.println("FILTER_HINT_ID\t" + resources.get(0));
        Method compare = dex.clazz("LU9/a$b;").methods.stream().filter(m -> m.name.equals("compare")).findFirst().orElseThrow();
        String order = null;
        int[] cmp = compare.code();
        for (int pc = 0; pc < cmp.length; pc += Dex250.width(cmp, pc)) {
            Dex250.Field field = compare.fieldAt(pc);
            if (field == null || !field.owner.equals(row.name) || !field.type.equals("I")) continue;
            if (order != null && !order.equals(field.name)) throw new IOException("filter comparator uses multiple fields");
            order = field.name;
        }
        if (order == null) throw new IOException("missing filter ordering field");
        System.out.println("FILTER_ORDER\t" + order);
        List<Method> parsers = row.methods.stream().filter(m -> m.descriptor.equals("(ILjava/lang/String;Ljava/lang/Class;Ljava/lang/String;)" + row.name)).toList();
        emitMethod("FILTER_PARSE", single(parsers, "workspace row parser"));
        List<Method> selected = new ArrayList<>(), vibrate = new ArrayList<>();
        for (Clazz c : dex.classes.values()) {
            if (c.name.startsWith("Lr2/")) {
                for (Method m : c.methods)
                    if (m.name.equals("getKey") && m.strings().contains("pref_camera_style_workspace_used_path_key")) selected.add(m);
            } else if (c.name.startsWith("LRr/")) {
                for (Method m : c.methods)
                    if (m.descriptor.equals("()V") && m.strings().contains("performSwitchFilter")) vibrate.add(m);
            }
        }
        emitMethod("FILTER_SELECTED", single(selected, "active filter preference"));
        Method feedback = single(vibrate, "filter tactile feedback");
        emitMethod("FILTER_FEEDBACK", feedback);
        List<Method> singleton = dex.clazz(feedback.owner).methods.stream().filter(m -> m.descriptor.equals("()" + feedback.owner)).toList();
        emitMethod("FILTER_VIBRATOR", single(singleton, "camera vibrator"));
    }
    private static void photoStyle(Index dex) throws IOException {
        List<Method> clicks = new ArrayList<>();
        for (Clazz owner : dex.classes.values()) {
            if (!owner.name.startsWith("LX9/")) continue;
            for (Method m : owner.methods) {
                if (m.descriptor.equals("(Landroid/view/View;)V")
                        && m.strings().contains("onCvClick: show top choice popup.")) clicks.add(m);
            }
        }
        Method click = single(clicks, "photographic style button");
        emitMethod("STYLE_CLICK", click);
        List<Method> refresh = new ArrayList<>(), next = new ArrayList<>(), mutex = new ArrayList<>();
        List<Method> clear = new ArrayList<>(), apply = new ArrayList<>();
        boolean protocol = false;
        int[] code = click.code();
        for (int pc = 0; pc < code.length; pc += Dex250.width(code, pc)) {
            Method m = click.methodAt(pc);
            if (m == null) continue;
            if (m.owner.equals(click.owner) && m.descriptor.equals("([I)V")) refresh.add(m);
            if (m.owner.equals("Lr2/m;") && !m.name.equals("getComponentValue")
                    && m.descriptor.equals("(I)Ljava/lang/String;")) next.add(m);
            if (m.owner.startsWith("Lcom/android/camera/data/data/")) {
                if (m.descriptor.equals("(I)V")) mutex.add(m);
                if (m.descriptor.equals("()V")) clear.add(m);
            }
            if (m.owner.equals("LR6/D;") && m.descriptor.equals("()Ljava/util/Optional;")) {
                protocol = true;
            } else if (protocol && m.name.equals("<init>")) {
                protocol = false;
                for (Method consumer : dex.clazz(m.owner).methods) {
                    if (!consumer.name.equals("accept")) continue;
                    int[] body = consumer.code();
                    for (int i = 0; i < body.length; i += Dex250.width(body, i)) {
                        Method write = consumer.methodAt(i);
                        if (write != null && write.owner.equals("LR6/D;")
                                && write.descriptor.equals("(Ljava/lang/String;)V")) apply.add(write);
                    }
                }
            }
        }
        emitMethod("STYLE_REFRESH", single(refresh, "style icon refresh"));
        emitMethod("STYLE_NEXT", single(next, "next style value"));
        emitMethod("STYLE_MUTEX", single(mutex, "style conflict reset"));
        emitMethod("STYLE_CLEAR", single(clear, "style reset"));
        emitMethod("STYLE_APPLY", single(apply, "OEM style transaction"));
    }
    private static List<Method> checks(Method m) throws IOException {
        List<Method> result = new ArrayList<>();
        int[] code = m.code();
        for (int pc = 0; pc < code.length; pc += Dex250.width(code, pc)) {
            Method called = m.methodAt(pc);
            if (called != null && called.owner.startsWith("Lcom/android/camera/data/data/")
                    && called.descriptor.equals("(I)Z")) result.add(called);
        }
        return result;
    }
    private static Method single(List<Method> candidates, String role) throws IOException {
        if (candidates.size() != 1) throw new IOException(role + ": expected one match, got " + candidates.size());
        return candidates.get(0);
    }
    private static String binary(String type) {
        return type.substring(1, type.length() - 1).replace('/', '.');
    }
    private static void emitMethod(String role, Method method) {
        System.out.println(role + "\t" + binary(method.owner) + "\t" + method.name);
    }
}
