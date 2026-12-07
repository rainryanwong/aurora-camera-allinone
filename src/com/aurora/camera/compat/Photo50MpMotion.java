package com.aurora.camera.compat;

import com.aurora.camera.diagnostics.HookDiagnostics;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;

/** Allow 50 MP Live Shot wherever both components offer the corresponding options. */
final class Photo50MpMotion implements HookPlan {
    private static final int LIVE_SHOT = 206, ULTRA_PIXEL = 209;
    private static final String FIFTY_MP = "REARx5";
    private final Method findRules, config, component, selectedPixel, findOption;
    private final Field sourceId, sourceValue, targetId, currentMode;
    private final Class<?> pixel, liveShot;

    Photo50MpMotion(Host host) throws ReflectiveOperationException {
        Class<?> event = host.type("v3.a");
        findRules = host.method("v3.e", "b", event);
        sourceId = host.field(event, "a");
        sourceValue = host.field(event, "c");
        targetId = host.field("v3.f", "b");
        currentMode = host.field("com.android.camera.data.data.c", "mCurrentMode");
        findOption = host.method("com.android.camera.data.data.c", "findIndexOfValue", String.class);
        config = host.method("g2.a", "a");
        component = host.method("Xh.b", "x", Class.class);
        pixel = host.type("r2.e0");
        liveShot = host.type("r2.C");
        selectedPixel = host.method(pixel, "getComponentValue", int.class);
    }

    public String id() { return "photo-50mp-motion"; }

    public void install() {
        HookDiagnostics.hookMethod(findRules, new StrictHook() {
            @Override protected void after(MethodHookParam p) throws ReflectiveOperationException {
                if (p.hasThrowable()) return;
                Object event = p.args[0];
                int source = sourceId.getInt(event);
                if (source != LIVE_SHOT && source != ULTRA_PIXEL) return;
                Object value = sourceValue.get(event);
                if (!(source == LIVE_SHOT ? "true" : FIFTY_MP).equals(value)) return;
                Object repository = config.invoke(null);
                Object pixels = component.invoke(repository, pixel);
                Object live = component.invoke(repository, liveShot);
                if ((int) findOption.invoke(pixels, FIFTY_MP) < 0
                        || (int) findOption.invoke(live, "ON") < 0) return;
                if (source == LIVE_SHOT && !FIFTY_MP.equals(
                        selectedPixel.invoke(pixels, currentMode.getInt(pixels)))) return;
                int other = source == LIVE_SHOT ? ULTRA_PIXEL : LIVE_SHOT;
                // The stock resolver allocates this result list for the current event.
                ArrayList<?> rules = (ArrayList<?>) p.getResult();
                for (int i = rules.size() - 1; i >= 0; i--) {
                    if (targetId.getInt(rules.get(i)) == other) rules.remove(i);
                }
            }
        });
    }
}
