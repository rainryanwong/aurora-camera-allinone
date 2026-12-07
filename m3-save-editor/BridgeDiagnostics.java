package com.prometheus.camera.m3;

import com.aurora.camera.diagnostics.HookDiagnostics;
import com.aurora.camera.diagnostics.ObservedHook;
import java.io.OutputStream;
import java.lang.reflect.Method;

/** Record eligible M3 writer calls separately from successful JPEG + auxiliary commits. */
public abstract class BridgeDiagnostics extends ObservedHook {
    private static HookDiagnostics.Operation commit;

    public static void install(String dataDir, ClassLoader loader, String owner, String method,
                               BridgeDiagnostics callback) throws ReflectiveOperationException {
        HookDiagnostics.start(dataDir, "m3-save", "Aurora-M3-v16-save-editor-v0.10");
        HookDiagnostics.install("M3SaveBridge", () -> {
            Method write = Class.forName(owner, false, loader).getDeclaredMethod(method, OutputStream.class);
            write.setAccessible(true);
            commit = HookDiagnostics.operation("M3 JPEG + auxiliary image");
            if (HookDiagnostics.hookMethod(write, callback) == null)
                throw new IllegalStateException("LSPosed returned no M3 writer hook");
            commit.registered();
        });
    }

    @Override protected boolean countsAsRun(MethodHookParam param) {
        return param.getObjectExtra("phoenix.m3.jpeg.save") != null;
    }

    public static void committed() { commit.ran(); }
    public static void failed(Throwable error) { commit.failed(error); }
}
