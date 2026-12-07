import com.aurora.camera.compat.editor.abi250.Dex250;
import com.aurora.camera.compat.editor.abi250.Dex250.Clazz;
import com.aurora.camera.compat.editor.abi250.Dex250.Method;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Resolve the host camera menu and lifecycle entry points used for brightness. */
public final class BrightnessBindings {
    public static void emit(Dex250.Index dex) throws IOException {
        List<Method> toast = new ArrayList<>(), factory = new ArrayList<>(), available = new ArrayList<>();
        List<Method> defaults = new ArrayList<>(), modeChange = new ArrayList<>(), dispatch = new ArrayList<>();
        for (Clazz c : dex.classes.values()) {
            boolean isToast = false;
            if (c.name.startsWith("LE1/")) {
                for (Method m : c.methods) {
                    if (m.strings().contains("camera.debug.toast.always_use_view_toast")) {
                        isToast = true;
                        break;
                    }
                }
            }
            for (Method m : c.methods) {
                String sig = m.descriptor;
                if (isToast && (m.flags & 8) != 0 && sig.equals("(Landroid/content/Context;Ljava/lang/String;)V")) {
                    toast.add(m);
                } else if (c.name.startsWith("LX9/") && sig.equals("(I)Lb5/i;")
                        && m.strings().contains("Illegal config item: ")) {
                    factory.add(m);
                } else if (c.name.startsWith("Lu2/") && sig.equals("(ILjava/util/ArrayList;)V")
                        && m.strings().contains("migrated") && m.strings().contains("default")) {
                    available.add(m);
                } else if (c.name.startsWith("LY9/") && sig.equals("(ILjava/util/Optional;)Ljava/util/ArrayList;")
                        && m.strings().contains("initConfigItem: topBarItems = ")) {
                    defaults.add(m);
                } else if (c.name.equals("Lcom/android/camera/Camera;")
                        && sig.equals("(Lcom/android/camera/module/loader/base/StartControl;)V")
                        && m.strings().contains("MediaRecorderExecutor")) {
                    modeChange.add(m);
                } else if (c.name.startsWith("Lr6/") && sig.equals("(I)V") && isConfigDispatch(m)) {
                    dispatch.add(m);
                }
            }
        }
        write("BRIGHT_TOAST", toast);
        write("BRIGHT_FACTORY", factory);
        write("BRIGHT_AVAILABLE", available);
        write("BRIGHT_DEFAULTS", defaults);
        write("BRIGHT_MODE_CHANGE", modeChange);
        write("BRIGHT_DISPATCH", dispatch);
    }

    private static boolean isConfigDispatch(Method m) throws IOException {
        boolean mapsCurrentModule = false;
        Map<String,Integer> routed = new HashMap<>();
        int[] code = m.code();
        for (int pc = 0; pc < code.length; pc += Dex250.width(code, pc)) {
            Method callee = m.methodAt(pc);
            if (callee == null) continue;
            if (callee.owner.equals("Ljava/util/Optional;") && callee.name.equals("map")) mapsCurrentModule = true;
            if (callee.owner.equals(m.owner) && callee.descriptor.equals("(II)V")) {
                routed.merge(callee.name, 1, Integer::sum);
            }
        }
        return mapsCurrentModule && routed.values().stream().anyMatch(n -> n >= 3);
    }

    private static void write(String role, List<Method> candidates) throws IOException {
        if (candidates.size() != 1) throw new IOException(role + ": expected one method, found " + candidates.size());
        Method m = candidates.get(0);
        System.out.println(role + "\t" + m.owner.substring(1, m.owner.length()-1).replace('/', '.') + "\t" + m.name);
    }
}
