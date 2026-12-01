package com.aurora.camera.compat;

import android.net.LocalServerSocket;
import android.net.LocalSocket;
import com.aurora.camera.diagnostics.HookDiagnostics;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.reflect.Method;

final class NewClassicHooks {
    private NewClassicHooks() {}

    static HookPlan save(Host host) throws ReflectiveOperationException {
        Method write = host.method("vf.b", "S", InputStream.class, OutputStream.class);
        return new HookPlan() {
            public String id() { return "new-classic-save"; }
            public void install() {
                ClassicFrameCapture.Reporter report = ClassicFrameRgbHooks.reporter("vf.b.S");
                HookDiagnostics.hookMethod(write, new StrictHook() {
                    protected void before(MethodHookParam p) {
                        InputStream source = (InputStream) p.args[0];
                        OutputStream destination = (OutputStream) p.args[1];
                        if (source == null || destination == null) return;
                        Class<?> type = source.getClass();
                        if (type == ByteArrayInputStream.class || "Vh.i".equals(type.getName())) {
                            ClassicMpfOutput output = new ClassicMpfOutput(destination, source, ClassicFrameRgbHooks::enabled, report);
                            p.setObjectExtra("classic-mpf-output", output);
                            p.args[1] = output;
                        }
                    }
                    protected void after(MethodHookParam p) throws Throwable {
                        ClassicMpfOutput output = (ClassicMpfOutput)p.getObjectExtra("classic-mpf-output");
                        if (output != null && !p.hasThrowable()) output.finish();
                    }
                });
            }
        };
    }

    static HookPlan providerScope() {
        return new HookPlan() {
            public String id() { return "new-classic-provider"; }
            public void install() {
                HookDiagnostics.Operation scope = HookDiagnostics.operation("@aurora.classic.native");
                Thread worker = new Thread(() -> serve(scope), "AuroraClassicScope");
                worker.setDaemon(true);
                worker.start();
            }
        };
    }

    private static void serve(HookDiagnostics.Operation scope) {
        try (LocalServerSocket server = new LocalServerSocket("aurora.classic.native")) {
            scope.registered();
            while (true) {
                try (LocalSocket peer = server.accept()) {
                    if (peer.getPeerCredentials().getUid() != 0) continue;
                    peer.getOutputStream().write(1);
                    scope.ran();
                    peer.getInputStream().read();
                }
            }
        } catch (IOException failure) {
            scope.failed(failure);
        }
    }
}
