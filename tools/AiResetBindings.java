import com.aurora.camera.compat.editor.abi250.Dex250;
import com.aurora.camera.compat.editor.abi250.Dex250.Index;
import com.aurora.camera.compat.editor.abi250.Dex250.Method;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** Read the OEM cleanup sequence that follows the optional zoom animation. */
final class AiResetBindings {
    static void emit(Index dex) throws IOException {
        String ai = "Lcom/android/camera/features/mode/ai/FragmentAi;";
        Method reset = CameraRole.find(dex, ai, "()V", null, "onAllReset ignore ", "startZoomRatioAnimator: currentZoom=");
        CameraRole.emit("AI_RESET", reset);
        List<Method> calls = new ArrayList<>();
        List<String> fields = new ArrayList<>();
        boolean afterStart = false;
        int literal = -1, constructorTag = -1;
        int[] code = reset.code();
        for (int pc=0; pc<code.length; pc+=Dex250.width(code, pc)) {
            int op = code[pc] & 255;
            var field = reset.fieldAt(pc);
            if (!afterStart && field != null && op == 0x55 && field.owner.equals(ai)) {
                value("READY", field.name);
            }
            if (!afterStart && field != null && field.name.equals("mCurrentMode") && fields.isEmpty()) {
                fields.add(field.owner);
                value("BASE", CameraRole.binary(field.owner));
            }
            var call = reset.methodAt(pc);
            if (!afterStart) {
                if (call != null && call.owner.equals("Landroid/animation/ValueAnimator;") && call.name.equals("start")) {
                    afterStart = true;
                    fields.clear();
                }
                continue;
            }
            if (op == 0x13) literal = (short)code[pc+1];
            if (op == 0x12) literal = (short)code[pc] >> 12;
            if (call != null) {
                calls.add(call);
                if (call.name.equals("<init>")) constructorTag = literal;
            }
            if (field != null && field.owner.equals(ai)) fields.add(field.name);
        }
        List<String> signatures = calls.stream().map(m -> m.descriptor).toList();
        if (calls.size() != 6 || !signatures.get(0).equals("(Z)Z") || !signatures.get(1).equals("(Ljava/lang/Object;I)V")
                || !signatures.get(2).equals("()V") || !signatures.get(3).equals("("+calls.get(1).owner+")V")
                || !signatures.get(4).equals("()V") || !signatures.get(5).equals("()Lv2/e;")
                || fields.size()!=1 || constructorTag<0)
            throw new IOException("Unrecognized AI reset tail " + signatures + " / " + fields);
        String[] roles = {"HIDE","CALLBACK","CLEAR_IMAGE","GUIDE","CLEAR_UI","COMPONENT"};
        for(int i=0;i<roles.length;i++) CameraRole.emit("AI_RESET_"+roles[i],calls.get(i));
        value("TAG", Integer.toString(constructorTag));
        value("RETAINED", fields.get(0));
    }

    private static void value(String name, String value) {
        System.out.println("AI_RESET_"+name+"\t"+value);
    }
}
