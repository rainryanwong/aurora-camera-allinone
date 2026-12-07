import com.aurora.camera.compat.editor.abi250.Dex250;
import com.aurora.camera.compat.editor.abi250.Dex250.Index;
import java.io.IOException;
import java.util.LinkedHashSet;

final class AiResultBindings {
    static void emit(Index dex) throws IOException {
        String owner = "Lcom/android/camera/features/mode/ai/FragmentAi;";
        var result = CameraRole.find(dex,owner,"(Lz3/b;)V",null,"ai_cloud_step6_show_result","onAiEffectResult");
        if(result.strings().contains("onAiEffectResult mIsResumed=")) {
            CameraRole.find(dex,owner,"()V",null,"onPause","AiTunningRequestProcessor","AiPoseRequestProcessor","cancel");
        }
        var start = CameraRole.find(dex,owner,"()V",null,"onFeatureEffectRecommend","ai_mode_guide_bubble");
        var defaults = CameraRole.find(dex,owner,"()Lz3/b;",null,"getAiModePresetEffectNone(...)","-1_1");
        CameraRole.emit("AI_RESULT", result);
        CameraRole.emit("AI_RESULT_OPEN", start);
        CameraRole.emit("AI_RESULT_DEFAULTS", defaults);
        var current = new LinkedHashSet<String>();
        int[] code = result.code();
        for(int pc=0;pc<code.length;pc+=Dex250.width(code,pc)) {
            var f=result.fieldAt(pc);
            if ((code[pc]&255)==0x5b && f.owner.equals(owner) && f.type.equals("Lz3/b;")) current.add(f.name);
        }
        if (current.size()!=1) throw new IOException("Ambiguous AI effect result field "+current);
        System.out.println("AI_RESULT_CURRENT\t"+current.iterator().next());
        var refresh = new LinkedHashSet<String>();
        code=start.code();
        for(int pc=0;pc<code.length;pc+=Dex250.width(code,pc)) {
            var call=start.methodAt(pc);
            if (call!=null && call.owner.equals(owner) && call.descriptor.equals("(IZ)V")) refresh.add(call.name);
        }
        if (refresh.size()!=1) throw new IOException("Ambiguous AI effect selection callback "+refresh);
        System.out.println("AI_RESULT_REFRESH\t"+refresh.iterator().next());
    }
}
