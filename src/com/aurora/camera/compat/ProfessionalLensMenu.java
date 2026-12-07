package com.aurora.camera.compat;

import com.aurora.camera.diagnostics.HookDiagnostics;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.LinkedHashMap;

/** Complete the OEM professional-photo/video lens list before its own validation and camera routing. */
public final class ProfessionalLensMenu implements HookPlan {
    private final Method buildEntries, running, front, provider, longTele, zoomStops, longTeleZoom;
    private final Method preferenceKey;
    private final Field activeMode, entries, token, cameraId, label, longTeleLabel;
    private final Constructor<?> newEntry;

    public ProfessionalLensMenu(Host h) throws ReflectiveOperationException {
        Class<?> component = h.type(BuildInfo.PRO_LENS_OWNER);
        activeMode = h.field("com.android.camera.data.data.c", "mCurrentMode");
        preferenceKey = h.method(component, "getKey", int.class);
        buildEntries = h.method(component, BuildInfo.PRO_LENS_METHOD, int.class);
        entries = h.field(buildEntries.getReturnType(), "a");
        Class<?> entry = h.type(component.getName() + "$a");
        newEntry = entry.getDeclaredConstructor();
        newEntry.setAccessible(true);
        token = h.field(entry, "a");
        label = h.field(entry, "b");
        cameraId = h.field(entry, "c");
        longTeleLabel = h.field("Rh.e", "pref_camera_zoom_mode_entry_tele_5X_abbr");
        running = h.method("g2.a", "g");
        front = h.method(running.getReturnType(), "N");
        provider = h.method(BuildInfo.LENS_PROVIDER_OWNER, BuildInfo.LENS_PROVIDER_METHOD);
        longTele = h.method(BuildInfo.LONG_TELE_OWNER, BuildInfo.LONG_TELE_METHOD);
        zoomStops = h.method(BuildInfo.ZOOM_STOPS_OWNER, BuildInfo.ZOOM_STOPS_METHOD, int.class, boolean.class);
        longTeleZoom = h.method("Kr.i", "i");
        if (entries.getType() != LinkedHashMap.class || token.getType() != String.class ||
                label.getType() != int.class || cameraId.getType() != int.class ||
                zoomStops.getReturnType() != float[].class || longTeleZoom.getReturnType() != float.class ||
                front.getReturnType() != boolean.class || longTele.getReturnType() != int.class) {
            throw new NoSuchMethodException("Professional lens entry or camera-role contract changed");
        }
    }

    @Override public String id() { return "professional-physical-lenses"; }

    @Override public void install() {
        HookDiagnostics.hookMethod(buildEntries, new StrictHook() {
            @Override protected void after(MethodHookParam p) throws Throwable {
                if (p.hasThrowable()) return;
                int mode = (int) p.args[0];
                if (mode != 167 && mode != 180) {
                    // Other controls can read the same preference with their own mode during reInit.
                    // Validate that shared setting against the active professional lens configuration.
                    int active = activeMode.getInt(p.thisObject);
                    if (active != 167 && active != 180) return;
                    String key = (String) preferenceKey.invoke(p.thisObject, active);
                    if (!key.equals(preferenceKey.invoke(p.thisObject, mode))) return;
                    mode = active;
                }
                if ((boolean) front.invoke(running.invoke(null))) return;
                @SuppressWarnings("unchecked")
                LinkedHashMap<String, Object> values = (LinkedHashMap<String, Object>) entries.get(p.getResult());
                if (values.containsKey("Standalone")) return;
                int id = (int) longTele.invoke(provider.invoke(null));
                if (id < 0) return;
                float[] stops = (float[]) zoomStops.invoke(null, mode, false);
                if (stops == null || !containsStop(stops, (float) longTeleZoom.invoke(null))) return;
                Object entry = newEntry.newInstance();
                token.set(entry, "Standalone");
                cameraId.setInt(entry, id);
                label.setInt(entry, longTeleLabel.getInt(null));
                values.put("Standalone", entry);
                p.setObjectExtra("aurora.pro.lens.added", Boolean.TRUE);
            }

            @Override protected boolean countsAsRun(MethodHookParam p) {
                return Boolean.TRUE.equals(p.getObjectExtra("aurora.pro.lens.added"));
            }
        });
    }
    static boolean containsStop(float[] stops, float target) {
        if (stops == null || !(target > 0)) return false;
        for (float stop : stops) if (stop == target) return true;
        return false;
    }

}
