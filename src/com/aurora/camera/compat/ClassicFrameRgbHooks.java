package com.aurora.camera.compat;

import android.util.Log;
import com.aurora.camera.diagnostics.HookDiagnostics;
import de.robv.android.xposed.XposedHelpers;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;

final class ClassicFrameRgbHooks implements HookPlan {
    private final Method compose;
    private final Field sidecars, items;
    private final Class<?> frame, original;

    ClassicFrameRgbHooks(Host h) throws ReflectiveOperationException {
        compose = h.method("Ta.a", "h", InputStream.class, OutputStream.class);
        sidecars = h.field("Ta.a", "b");
        items = h.field("Xa.d", "b");
        frame = h.type("eb.d");
        original = h.type("eb.e");
    }

    public String id() { return "new-classic-frame-rgb"; }

    static boolean enabled() {
        try {
            Class<?> properties = Class.forName("android.os.SystemProperties");
            return "1".equals(XposedHelpers.callStaticMethod(properties, "get", "sys.aurora.classic.enabled"));
        } catch (ClassNotFoundException failure) {
            throw new IllegalStateException(failure);
        }
    }

    static ClassicFrameCapture.Reporter reporter(String path) {
        HookDiagnostics.Operation operation = HookDiagnostics.operation(path + " Madrid RGB");
        operation.registered();
        return new ClassicFrameCapture.Reporter() {
            public void converted(int bytes) {
                operation.ran();
                Log.i("AuroraClassicFrame", path + " saved RGB frame gain bytes=" + bytes);
            }
            public void failed(RuntimeException failure) {
                operation.failed(failure);
                Log.e("AuroraClassicFrame", path + " gain map composition failed", failure);
            }
        };
    }

    public void install() {
        ClassicFrameCapture.Reporter report = reporter("Ta.a.h");
        HookDiagnostics.hookMethod(compose, new StrictHook() {
            protected void before(MethodHookParam p) throws Throwable {
                Map<?, ?> records = (Map<?, ?>) items.get(sidecars.get(p.thisObject));
                if (!records.containsKey(frame) || !records.containsKey(original) ||
                        !enabled()) return;
                ClassicFrameCapture capture = new ClassicFrameCapture((OutputStream)p.args[1], ((InputStream)p.args[0]).available(), report);
                p.setObjectExtra("frame-output", capture);
                p.args[1] = capture;
            }
            protected void after(MethodHookParam p) throws Throwable {
                ClassicFrameCapture capture = (ClassicFrameCapture)p.getObjectExtra("frame-output");
                if (capture != null && !p.hasThrowable()) capture.finish(Boolean.TRUE.equals(p.getResult()));
            }
        });
    }
}
