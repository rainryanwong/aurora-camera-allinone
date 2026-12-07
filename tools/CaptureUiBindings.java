import com.aurora.camera.compat.editor.abi250.Dex250;
import com.aurora.camera.compat.editor.abi250.Dex250.Index;
import com.aurora.camera.compat.editor.abi250.Dex250.Method;
import java.io.IOException;
import java.util.List;

final class CaptureUiBindings {
    static void emit(Index dex) throws IOException {
        CameraRole.emit("AI_ASD", CameraRole.find(dex,"Ls6/","(Landroid/hardware/camera2/CaptureResult;)V",
                "1b8d2a956055397b0ca500d371b3d15cd9c3c6af7c27cb753a6c7112051c95c9", "ultra_tele", "ultra_wide"));
        CameraRole.emit("AI_PARAMS", CameraRole.find(dex,"Lz3/","(I)V",null,"Manual","pref_beautify_skin_smooth_ratio_key"));
        CameraRole.emit("SPLIT_ENTRY", CameraRole.find(dex,"Lr6/","(Ljava/lang/String;Landroid/content/Context;ZLjava/lang/Runnable;)Lmiuix/appcompat/app/l;",
                null, "check networkError", "attr_feature_install_from"));
        CameraRole.emit("SPLIT_INSTALL", CameraRole.find(dex,"Lr6/","(Ljava/lang/String;)Z",null, "startInstall :", "AccessibilityAnnounce"));
        CameraRole.emit("STALE_ZOOM", CameraRole.find(dex,"Lk6/","()Z","f5551320a31e11d2f131b60e944230c41b300d1cb86f4991e2e8c35982264c9e"));
        CameraRole.emit("SDSR_OPTIONS", CameraRole.find(dex,"Lr2/","(Ljava/lang/Object;)V",null,"ComponentConfigSdsr","mZoomRatioThreshold = "));
        CameraRole.emit("SDSR_DETECT", CameraRole.find(dex,"Ls6/","()Z",null,"SdsrMultipleASD","initAndGetPriorCondition : sdsrSupported = "));
        CameraRole.emit("ZOOM_WHEEL", CameraRole.find(dex,"LJ9/","()V",null,"initOpticalZoomRange: ", "StopPointScaleZoomSliderDrawAdapter"));
        Method beauty = null, smart = null, layout = null, sat = null;
        for (var c : dex.classes.values()) {
            if ("Lcom/android/camera/data/data/c;".equals(c.superType)) for (var m : c.methods) {
                if (!m.descriptor.startsWith("(Ljava/lang/String;)L") ||
                        !m.strings().containsAll(List.of("ComponentRunningShine", "current scene is not supported!"))) continue;
                if (beauty != null) throw new IOException("Ambiguous rear beauty parser");
                beauty = m;
            }
            for (var m : c.methods) {
                if (c.name.equals("Lcom/android/camera/Camera;") && m.descriptor.equals("()V") && m.strings().contains("5.1:surfaceViewCreate")) {
                    if (layout != null) throw new IOException("Ambiguous camera preview layout");
                    layout = m;
                }
                if (m.descriptor.equals("(Landroid/hardware/camera2/CaptureResult;)I") &&
                        m.strings().contains("getSatMasterCameraId: not found, default to WIDE")) {
                    if (sat != null) throw new IOException("Ambiguous capture metadata role reader");
                    sat = m;
                }
            }
            if (!c.name.equals("Lcom/android/camera/features/mode/ai/FragmentAi;")) continue;
            for (var m : c.methods) {
                if (!m.descriptor.equals("(ILandroid/view/View;)Landroid/view/View;")) continue;
                boolean find = false, click = false;
                int[] code = m.code();
                for (int pc = 0; pc < code.length; pc += Dex250.width(code, pc)) {
                    Method call = m.methodAt(pc);
                    if (call == null || !call.owner.equals("Landroid/view/View;")) continue;
                    if (call.name.equals("findViewById")) find = true;
                    if (call.name.equals("setOnClickListener")) click = true;
                }
                if (!find || !click) continue;
                if (smart != null) throw new IOException("Ambiguous AI icon binding");
                smart = m;
            }
        }
        if (beauty == null || smart == null || layout == null || sat == null) throw new IOException("Missing camera beauty parser or AI icon binder");
        for (var pair : java.util.Map.of("CAPTURE_BEAUTY", beauty, "AI_ICON_BIND", smart, "PREVIEW_LAYOUT", layout, "SAT_MASTER", sat).entrySet()) {
            var m = pair.getValue();
            System.out.println(pair.getKey()+"\t"+m.owner.substring(1,m.owner.length()-1).replace('/','.')+"\t"+m.name);
        }
    }
}
