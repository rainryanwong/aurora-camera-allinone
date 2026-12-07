package com.aurora.camera.compat;

import com.aurora.camera.diagnostics.HookDiagnostics;

import com.aurora.camera.diagnostics.ObservedReplacement;
import java.lang.reflect.Method;

/** F30: retain the accepted stale-J2 compatibility behavior and its known tradeoff. */
public final class TargetZoomHooks {
    private TargetZoomHooks() {}
    public static HookPlan resolve(Host host) throws ReflectiveOperationException {
        final Method gate = host.method(BuildInfo.STALE_ZOOM_OWNER, BuildInfo.STALE_ZOOM_METHOD);
        if (gate.getReturnType() != boolean.class)
            throw new NoSuchMethodException("F30 target-zoom gate return type");
        return new HookPlan() {
            public String id() { return "F30.target-zoom-stale-gate"; }
            public void install() {
                HookDiagnostics.hookMethod(gate, ObservedReplacement.returnConstant(false));
            }
        };
    }
}
