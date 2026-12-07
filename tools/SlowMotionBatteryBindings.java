import com.aurora.camera.compat.editor.abi250.Dex250;
import com.aurora.camera.compat.editor.abi250.Dex250.Clazz;
import com.aurora.camera.compat.editor.abi250.Dex250.Index;
import com.aurora.camera.compat.editor.abi250.Dex250.Method;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** Resolve the high-speed record check and its scoped BatteryDetector call at build time. */
final class SlowMotionBatteryBindings {
    private SlowMotionBatteryBindings() {}

    static void emit(Index dex) throws IOException {
        Clazz slow = dex.clazz("Lcom/android/camera/module/video/SlowMotionModule;");
        List<Method> checks = new ArrayList<>();
        if (slow != null) {
            for (Method m : slow.methods) {
                if (!m.name.equals("superSlowMotionDisableRecord") || !m.descriptor.equals("()Z")) continue;
                int[] code = m.code();
                for (int pc = 0; pc < code.length; pc += Dex250.width(code, pc)) {
                    if ((code[pc] & 255) != 0x72) continue; // invoke-interface
                    Method call = m.methodAt(pc);
                    if (call.descriptor.equals("()Z")) checks.add(call);
                }
            }
        }
        Method contract = unique(checks, "slow-motion record protocol");
        List<Method> gates = new ArrayList<>();
        for (Clazz type : dex.classes.values()) {
            if (!type.interfaces.contains(contract.owner)) continue;
            for (Method candidate : type.methods) {
                if (candidate.name.equals(contract.name) && candidate.descriptor.equals(contract.descriptor)
                        && candidate.codeOffset != 0) gates.add(candidate);
            }
        }
        Method gate = unique(gates, "slow-motion record gate");
        int[] code = gate.code();
        List<Method> battery = new ArrayList<>();
        for (int pc = 0; pc < code.length; pc += Dex250.width(code, pc)) {
            if ((code[pc] & 255) != 0x13 || code[pc + 1] != 20) continue; // const/16 vA, 20
            int invoke = pc + 2;
            if (invoke >= code.length || (code[invoke] & 255) != 0x6e) continue; // invoke-virtual
            int argumentRegister = (code[invoke + 2] >>> 4) & 15;
            Method call = gate.methodAt(invoke);
            if (argumentRegister == (code[pc] >>> 8) && call.descriptor.equals("(I)Z")
                    && isBatteryDetector(dex.clazz(call.owner))) battery.add(call);
        }
        Method predicate = unique(battery, "20 percent battery check");
        print("SLOW_GATE", gate);
        print("SLOW_BATTERY", predicate);
    }

    private static boolean isBatteryDetector(Clazz owner) throws IOException {
        if (owner == null) return false;
        for (Method method : owner.methods) {
            if (method.strings().contains("BatteryDetector")) return true;
        }
        return false;
    }

    private static Method unique(List<Method> methods, String role) throws IOException {
        if (methods.size() != 1) throw new IOException(role + ": expected one method, found " + methods.size());
        return methods.get(0);
    }

    private static void print(String role, Method method) {
        String owner = method.owner.substring(1, method.owner.length() - 1).replace('/', '.');
        System.out.println(role + "\t" + owner + "\t" + method.name);
    }
}
