package com.aurora.camera.compat;

import com.aurora.camera.diagnostics.HookDiagnostics;
import java.lang.reflect.Method;

/** Supply the missing long-tele transition in the host's professional zoom switch. */
final class ProfessionalTeleSwitch implements HookPlan {
    private final Class<?> componentType;
    private final Method switchLens, reopen, modeIndex, running, front, provider, tele, longTele;
    private final Method teleZoom, longZoom, zoomStops, crop, capabilities, supportsCrop, resetCrop;
    private final Method repository, component, select;

    ProfessionalTeleSwitch(Host h) throws ReflectiveOperationException {
        Class<?> module = h.type(BuildInfo.PRO_MODULE);
        Class<?> roles = h.type(BuildInfo.LENS_PROVIDER_OWNER);
        switchLens = h.method(BuildInfo.PRO_SWITCH_OWNER, BuildInfo.PRO_SWITCH_METHOD,
                float.class, float.class, int.class, int.class, module);
        reopen = h.method(BuildInfo.PRO_REOPEN_OWNER, BuildInfo.PRO_REOPEN_METHOD, module, boolean.class);
        modeIndex = h.method(module, "getModuleIndex");
        running = h.method("g2.a", "g");
        front = h.method(running.getReturnType(), "N");
        provider = h.method(roles, BuildInfo.LENS_PROVIDER_METHOD);
        longTele = h.method(roles, BuildInfo.LONG_TELE_METHOD);
        tele = h.method(roles, "q");
        teleZoom = h.method("Kr.i", "h");
        longZoom = h.method("Kr.i", "i");
        zoomStops = h.method(BuildInfo.ZOOM_STOPS_OWNER, BuildInfo.ZOOM_STOPS_METHOD, int.class, boolean.class);
        crop = h.method(BuildInfo.PRO_CROP_OWNER, BuildInfo.PRO_CROP_METHOD, int.class, boolean.class);
        resetCrop = h.method(BuildInfo.PRO_RESET_CROP_OWNER, BuildInfo.PRO_RESET_CROP_METHOD, int.class);
        capabilities = h.method(roles, "M", int.class);
        supportsCrop = h.method("l9.h", "T0", capabilities.getReturnType());
        componentType = h.type(BuildInfo.PRO_LENS_OWNER);
        repository = h.method("g2.a", "a");
        component = h.method("Xh.b", "x", Class.class);
        select = h.method("com.android.camera.data.data.c", "setComponentValue", int.class, String.class);
    }

    public String id() { return "professional-5x-switch"; }

    public void install() {
        HookDiagnostics.hookMethod(switchLens, new StrictHook() {
            @Override protected void before(MethodHookParam p) throws Throwable {
                int action = (int) p.args[2];
                if (action != 0 && action != 18 && action != 24 && action != 25) return;
                Object module = p.args[4];
                int mode = (int) modeIndex.invoke(module);
                if ((mode != 167 && mode != 180) || (boolean) front.invoke(running.invoke(null))) return;
                Object roles = provider.invoke(null);
                int periscope = (int) longTele.invoke(roles);
                if (periscope < 0) return;
                float to = (float) p.args[1];
                float threshold = (float) longZoom.invoke(null);
                if (!(threshold > 0) || Float.isNaN(to)) return;
                int actual = (int) p.args[3];
                String token;
                int target;
                if (to >= threshold) {
                    if (actual == periscope) { p.setResult(false); return; }
                    if (!ProfessionalLensMenu.containsStop((float[]) zoomStops.invoke(null, mode, false), threshold))
                        return;
                    token = "Standalone";
                    target = periscope;
                } else {
                    // Wide and ultra-wide already have working native branches.
                    if (actual != periscope || to < (float) teleZoom.invoke(null)) return;
                    target = (int) tele.invoke(roles);
                    if (target < 0 || target == periscope) return;
                    token = "tele";
                }
                Object config = component.invoke(repository.invoke(null), componentType);
                if (config == null) return;
                boolean cropActive = (boolean) crop.invoke(null, mode, false);
                if (!(boolean) supportsCrop.invoke(null, capabilities.invoke(roles, target))) resetCrop.invoke(null, mode);
                select.invoke(config, mode, token);
                if (!cropActive) reopen.invoke(null, module, false);
                p.setResult(!cropActive);
                p.setObjectExtra("aurora.pro.lens.selected", Boolean.TRUE);
            }

            @Override protected boolean countsAsRun(MethodHookParam p) {
                return Boolean.TRUE.equals(p.getObjectExtra("aurora.pro.lens.selected"));
            }
        });
    }
}
