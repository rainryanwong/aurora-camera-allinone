import com.aurora.camera.compat.editor.abi250.Dex250.Index;
import com.aurora.camera.compat.editor.abi250.Dex250.Method;
import java.io.IOException;

/** Use the stock recorder and its watermark request rather than a release's R8 names. */
final class VideoWatermarkBindings {
    static void emit(Index dex) throws IOException {
        Method start = DirectorBindings.find(dex, "Lcom/android/camera/module/video/", null,
                "startRecorder: mMediaRecorder is null, skip", false);
        Method release = DirectorBindings.find(dex, start.owner, null, "releaseRecorder", false);
        role("START", start);
        role("RELEASE", release);
        String settings = start.descriptor.substring(2, start.descriptor.indexOf(')'));
        String callback = release.descriptor.substring(1, release.descriptor.indexOf(')'));
        System.out.println("VIDEO_WM_SETTINGS\t" + DirectorBindings.binary(settings));
        System.out.println("VIDEO_WM_RELEASE_PARAMETER\t" + DirectorBindings.binary(callback));
        role("REQUEST", DirectorBindings.find(dex, "Ll9/", "(Landroid/hardware/camera2/CaptureRequest$Builder;)V",
                "applySettingsForMIVIVideoWatermark: null request", false));
        role("MODE", DirectorBindings.find(dex, "Lr2/", "(I)Z",
                "e71e2578fe0a4802271872bc879b17a90390f1bbb01222a7903f9af0b73700af", true));
        role("LOG", DirectorBindings.find(dex, "Lcom/android/camera/data/data/", "(I)Z",
                "pref_camera_pro_video_log_format_cinemaster", false));
        role("FRONT", DirectorBindings.find(dex, "Lu2/", "()Z",
                "c2eba5c908f3d6c31cbce87043896cab1d90036398ebda0e1445b1b0268b6f17", true));
    }

    private static void role(String name, Method method) {
        System.out.println("VIDEO_WM_" + name + "\t" + DirectorBindings.binary(method.owner) + "\t" + method.name);
    }
}
