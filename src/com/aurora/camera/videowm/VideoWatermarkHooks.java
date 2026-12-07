package com.aurora.camera.videowm;

import android.hardware.camera2.CaptureRequest;
import android.util.Size;
import android.view.Surface;
import com.aurora.camera.compat.BuildInfo;
import com.aurora.camera.compat.HookPlan;
import com.aurora.camera.compat.Host;
import com.aurora.camera.diagnostics.HookDiagnostics;
import com.aurora.camera.diagnostics.ObservedHook;
import de.robv.android.xposed.XposedHelpers;
import java.lang.reflect.Method;

public final class VideoWatermarkHooks {
    private VideoWatermarkHooks() {}

    public static HookPlan resolve(Host host) throws ReflectiveOperationException {
        OfficialTemplate.host = host.loader;
        Class<?> video = host.type("com.android.camera.module.VideoModule");
        Method session = host.method(video, "startRecordSession", Surface.class, Surface.class,
                host.type("l9.a$g"), Size.class, int.class, boolean.class, boolean.class, host.type("l9.a$d"));
        Method start = host.method(BuildInfo.VIDEO_WM_START_OWNER, BuildInfo.VIDEO_WM_START_METHOD, int.class, host.type(BuildInfo.VIDEO_WM_SETTINGS));
        Method release = host.method(BuildInfo.VIDEO_WM_RELEASE_OWNER, BuildInfo.VIDEO_WM_RELEASE_METHOD, host.type(BuildInfo.VIDEO_WM_RELEASE_PARAMETER));
        Method close = host.method(video, "closeCamera");
        Method applyWatermark = host.method(BuildInfo.VIDEO_WM_REQUEST_OWNER, BuildInfo.VIDEO_WM_REQUEST_METHOD, CaptureRequest.Builder.class);
        Class<?> requestCache = host.type("s5.a");
        Method videoWatermarkMode = host.method(BuildInfo.VIDEO_WM_MODE_OWNER, BuildInfo.VIDEO_WM_MODE_METHOD, int.class);
        Method logEnabled = host.method(BuildInfo.VIDEO_WM_LOG_OWNER, BuildInfo.VIDEO_WM_LOG_METHOD, int.class);
        Method frontCamera = host.method(BuildInfo.VIDEO_WM_FRONT_OWNER, BuildInfo.VIDEO_WM_FRONT_METHOD);
        return new HookPlan() {
            public String id() { return "video-watermark"; }

            public void install() {
                AuroraVideoWatermarkBridge.registerDiagnostics();
                HookDiagnostics.hookMethod(videoWatermarkMode, new ObservedHook() {
                    @Override protected void runBefore(MethodHookParam p) {
                        if ((Integer) p.args[0] == 164) {
                            p.args[0] = 180;
                            p.setObjectExtra("directorWatermark", Boolean.TRUE);
                        }
                    }
                    @Override protected boolean countsAsRun(MethodHookParam p) {
                        return Boolean.TRUE.equals(p.getObjectExtra("directorWatermark"));
                    }
                });
                HookDiagnostics.hookMethod(start, new ObservedHook() {
                    @Override protected void runBefore(MethodHookParam p) {
                        int angle = (Integer) XposedHelpers.getObjectField(p.args[1], "t");
                        AuroraVideoWatermarkBridge.setOrientationHint(angle);
                    }
                    @Override protected void runAfter(MethodHookParam p) {
                        AuroraVideoWatermarkBridge.setRecording(!p.hasThrowable() && Boolean.TRUE.equals(p.getResult()));
                    }
                });
                HookDiagnostics.hookMethod(release, new ObservedHook() {
                    @Override protected void runBefore(MethodHookParam p) { AuroraVideoWatermarkBridge.setRecording(false); }
                });
                HookDiagnostics.hookMethod(applyWatermark, new ObservedHook() {
                    @Override protected void runAfter(MethodHookParam p) {
                        if (!p.hasThrowable()) AuroraVideoWatermarkBridge.useCameraRequest(requestCache);
                    }
                });
                HookDiagnostics.hookMethod(close, new ObservedHook() {
                    @Override protected void runAfter(MethodHookParam p) { AuroraVideoWatermarkBridge.close(); }
                });
                HookDiagnostics.hookMethod(session, new ObservedHook() {
                    @Override protected void runBefore(MethodHookParam p) throws Throwable {
                        if (!(Boolean) XposedHelpers.callMethod(OfficialTemplate.manager(), "g")) {
                            AuroraVideoWatermarkBridge.useOriginalOutput();
                            return;
                        }
                        Object record = XposedHelpers.getObjectField(p.thisObject, "mUserRecordSetting");
                        int fps = (Integer) XposedHelpers.getObjectField(record, "B");
                        int mode = (Integer) XposedHelpers.getObjectField(p.thisObject, "mModuleIndex");
                        int angle = (Integer) XposedHelpers.getObjectField(record, "t");
                        Object global = XposedHelpers.callStaticMethod(OfficialTemplate.type("g2.a"), "g");
                        boolean rear = !((Boolean) frontCamera.invoke(global));
                        boolean dolby = (Boolean) XposedHelpers.callMethod(p.thisObject, "isDolbyVisionPreview");
                        if (dolby || (Boolean) logEnabled.invoke(null, mode)) {
                            AuroraVideoWatermarkBridge.useOriginalOutput();
                            return;
                        }
                        p.args[1] = AuroraVideoWatermarkBridge.prepare((Surface) p.args[1], (Size) p.args[3],
                                (Integer) p.args[4], mode, rear, fps, angle);
                    }
                });
            }
        };
    }
}
