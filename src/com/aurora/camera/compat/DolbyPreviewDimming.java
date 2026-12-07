package com.aurora.camera.compat;

import android.app.Activity;
import android.view.SurfaceControl;
import android.view.View;

import com.aurora.camera.diagnostics.HookDiagnostics;
import com.aurora.camera.diagnostics.ObservedHook;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.WeakHashMap;

/** Pair the 2230 camera's one-way UI dimming override with its Dolby-off first frame. */
final class DolbyPreviewDimming implements HookPlan {
    private final Method firstFrame, viewRoot, surfaceControl, setDimmingEnabled;
    private final Field activity, dolbyEnabled;
    private final WeakHashMap<Activity, SurfaceControl> undimmed = new WeakHashMap<>();

    DolbyPreviewDimming(Host host) throws ReflectiveOperationException {
        Class<?> callback = host.type("E1.R0");
        firstFrame = host.method(callback, "run");
        activity = host.field(callback, "a");
        dolbyEnabled = host.field(callback, "b");
        viewRoot = host.method(View.class, "getViewRootImpl");
        surfaceControl = host.method(viewRoot.getReturnType(), "getSurfaceControl");
        setDimmingEnabled = host.method(SurfaceControl.Transaction.class, "setDimmingEnabled",
                SurfaceControl.class, boolean.class);
    }

    @Override public String id() { return "DolbyPreviewDimming"; }

    @Override public void install() {
        HookDiagnostics.hookMethod(firstFrame, new ObservedHook() {
            @Override protected void runAfter(MethodHookParam param) throws ReflectiveOperationException {
                if (param.hasThrowable()) return;
                Activity owner = (Activity) activity.get(param.thisObject);
                if (dolbyEnabled.getBoolean(param.thisObject)) {
                    Object root = viewRoot.invoke(owner.getWindow().getDecorView());
                    if (root != null) undimmed.put(owner, (SurfaceControl) surfaceControl.invoke(root));
                    return;
                }
                SurfaceControl surface = undimmed.get(owner);
                if (surface == null) return;
                if (surface.isValid()) {
                    try (SurfaceControl.Transaction tx = new SurfaceControl.Transaction()) {
                        setDimmingEnabled.invoke(tx, surface, true);
                        tx.apply();
                    }
                }
                undimmed.remove(owner);
            }
        });
    }
}
