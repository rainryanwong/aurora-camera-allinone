import com.aurora.camera.compat.editor.abi250.Dex250.Index;
import java.io.IOException;

final class NearRangeBindings {
    static void emit(Index dex) throws IOException {
        var click = CameraRole.find(dex, "L", "(Ljava/lang/Object;)V", null, "configNearRangeMode: isNearRangeEnable = ", "pref_camera_near_range_key");
        CameraRole.emit("NEAR_CLICK", click);
        System.out.println("NEAR_CLICK_CASE\t" + CameraRole.switchCaseForString(click, "pref_camera_near_range_key"));
        CameraRole.emit("NEAR_SET",CameraRole.find(dex,"Ll9/", "(Z)V", null, "sendSatFallbackDisableRequest: X."));
    }
}
