import com.aurora.camera.compat.editor.abi250.Dex250;
import com.aurora.camera.compat.editor.abi250.Dex250.Index;
import com.aurora.camera.compat.editor.abi250.Dex250.Method;
import java.io.IOException;
import java.util.regex.Pattern;

/** Locate the session reset that removes the motion-capture preference and the physical preview callback. */
final class SessionBindings {
    private static final Pattern RESET = Pattern.compile("\\((L[^;]+;)(L[^;]+;)\\1\\1(L[^;]+;)\\2\\)V");
    private static String binary(String descriptor) {
        return descriptor.substring(1, descriptor.length()-1).replace('/', '.');
    }
    static void emit(Index dex) throws IOException {
        Method reset = null, remove = null, preview = null;
        String config = null, global = null;
        for (var type : dex.classes.values()) for (var method : type.methods) {
            if (method.name.equals("onCaptureCompleted") && method.descriptor.endsWith("Landroid/hardware/camera2/TotalCaptureResult;)V")
                    && method.strings().containsAll(java.util.List.of("preview for camera ", "MiCamera2", "FocusTask"))) {
                if (preview != null) throw new IOException("Multiple physical preview callbacks");
                preview = method;
            }
            var match = RESET.matcher(method.descriptor);
            if (!match.matches() || !method.strings().contains("pref_motion_capture_status")) continue;
            int[] code = method.code();
            for (int pc = 0; pc < code.length; pc += Dex250.width(code, pc)) {
                if (!"pref_motion_capture_status".equals(method.stringAt(pc))) continue;
                int next = pc + Dex250.width(code, pc);
                Method call = next < code.length ? method.methodAt(next) : null;
                if (call == null || !call.owner.equals(match.group(2)) || !call.descriptor.equals("(Ljava/lang/String;)"+call.owner)) continue;
                if (reset != null) throw new IOException("Multiple motion-capture reset sites");
                reset = method; remove = call; config = match.group(1); global = match.group(3);
            }
        }
        if (reset == null || preview == null) throw new IOException("Missing motion-capture reset or preview callback");
        System.out.println("MOTION_CONFIG\t"+binary(config));
        System.out.println("MOTION_GLOBAL\t"+binary(global));
        for (var pair : java.util.Map.of("MOTION_RESET",reset,"MOTION_REMOVE",remove,"PREVIEW_COMPLETED",preview).entrySet())
            System.out.println(pair.getKey()+"\t"+binary(pair.getValue().owner)+"\t"+pair.getValue().name);
    }
}
