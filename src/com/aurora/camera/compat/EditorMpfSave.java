package com.aurora.camera.compat;

import com.aurora.camera.diagnostics.HookDiagnostics;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.reflect.Method;

/** Editor jf.d supplies a bounded in-memory JPEG and pc.b.T emits the final header in one write. */
final class EditorMpfSave {
    static void install(ClassLoader loader) throws ReflectiveOperationException {
        Method write = Class.forName("pc.b", false, loader).getDeclaredMethod("T", InputStream.class, OutputStream.class);
        HookDiagnostics.hookMethod(write, new StrictHook() {
            @Override protected void before(MethodHookParam p) {
                InputStream input = (InputStream) p.args[0];
                OutputStream output = (OutputStream) p.args[1];
                if (input != null && input.getClass() == ByteArrayInputStream.class && output != null) {
                    // The editor has already rendered its result. Only repair the MP index.
                    p.args[1] = new ClassicMpfOutput(output, input, () -> false, null);
                }
            }
        });
    }
}
