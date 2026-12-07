package com.aurora.camera.livemotion;

import com.aurora.camera.diagnostics.ObservedHook;

import com.aurora.camera.diagnostics.HookDiagnostics;

import android.app.Application;
import android.content.Context;
import android.content.pm.PackageInfo;
import android.util.Log;
import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.callbacks.XC_LoadPackage;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Independent 6.8 experiment. Original camera code owns capture completion and media. */
public final class LiveMotionModule implements IXposedHookLoadPackage {
    private static final String TAG = "AuroraLiveMotion";
    private static final String PKG = "com.android.camera";
    private static final String MASTER = "com.android.camera.features.mode.masterlive.MasterLiveModule";

    @Override public void handleLoadPackage(final XC_LoadPackage.LoadPackageParam lp) throws Throwable {
        if (!PKG.equals(lp.packageName) || !PKG.equals(lp.processName)) return;
        if (lp.appInfo != null && lp.appInfo.dataDir != null) {
            HookDiagnostics.start(lp.appInfo.dataDir, "live-motion", BuildInfo.VERSION);
        }
        HookDiagnostics.install("LiveMotionAttach", () -> attach(lp));
    }

    private static void attach(XC_LoadPackage.LoadPackageParam lp) throws NoSuchMethodException {
        Method attach = Application.class.getDeclaredMethod("attach", Context.class);
        HookDiagnostics.hookMethod(attach, new ObservedHook() {
            @Override protected void runAfter(MethodHookParam p) throws Throwable {
                if (p.hasThrowable()) return;
                Context context = (Context) p.args[0];
                PackageInfo info = context.getPackageManager().getPackageInfo(PKG, 0);
                if (info.getLongVersionCode() != BuildInfo.CAMERA_CODE) {
                    HookDiagnostics.resolving("LiveMotionModule");
                    HookDiagnostics.resolutionFailed(new IllegalStateException("Unsupported camera version " + info.getLongVersionCode()));
                    log("unsupported camera version=" + info.getLongVersionCode());
                    return;
                }
                HookDiagnostics.install("LiveMotionModule", () -> install(lp.classLoader, context));
            }
        });
    }

    private static void install(ClassLoader cl, Context context) throws ReflectiveOperationException {
        Object feature = Class.forName("Pe.b", true, cl).getDeclaredMethod("D").invoke(null);
        final Object device = field(feature.getClass(), "e").get(feature);
        Class<?> entry = Class.forName(MASTER + "Entry", false, cl);
        Class<?> master = Class.forName(MASTER, false, cl);
        Class<?> bean = Class.forName("Re.a", false, cl);
        final Map<String, Object> profile = profile(bean);
        Method support = method(device.getClass(), "l3");
        Method config = method(device.getClass(), "c0");
        Method entrySupport = entry.getDeclaredMethod("support");
        Method active = master.getDeclaredMethod("onActive");
        Method inactive = master.getDeclaredMethod("onInactive");
        final Method type = Class.forName(BuildInfo.MODE_OWNER, false, cl)
                .getDeclaredMethod(BuildInfo.MODE_METHOD, int.class);
        final CaptureCompletion completionBridge = new CaptureCompletion(cl, master, type);
        // Resolve the entire required contract before installing feature hooks.
        HookDiagnostics.hookMethod(support, new ObservedHook() {
            @Override protected void runBefore(MethodHookParam p) {
                if (p.thisObject == device) p.setResult(true);
            }
        });
        HookDiagnostics.hookMethod(config, new ObservedHook() {
            @Override protected void runBefore(MethodHookParam p) {
                if (p.thisObject == device) p.setResult(profile);
            }
        });
        HookDiagnostics.hookMethod(entrySupport, new ObservedHook() {
            @Override protected void runBefore(MethodHookParam p) { p.setResult(true); }
        });
        HookDiagnostics.hookMethod(active, new ObservedHook() {
            @Override protected void runAfter(MethodHookParam p) throws Throwable {
                if (!p.hasThrowable()) {
                    completionBridge.activate(p.thisObject);
                }

            }
        });
        HookDiagnostics.hookMethod(inactive, new ObservedHook() {
            @Override protected void runBefore(MethodHookParam p) {
                completionBridge.deactivate(p.thisObject);
            }
            @Override protected void runAfter(MethodHookParam p) {
                log("inactive error=" + p.hasThrowable());
            }
        });
        completionBridge.install();
        HookDiagnostics.tryInstall("MasterDirectionPreview", () -> installDirectionPreview(cl, completionBridge));
        HookDiagnostics.tryInstall("MasterVideoWindow", () -> new VideoWindow(cl, completionBridge).install());
        HookDiagnostics.tryInstall("MasterTargetZoom", () -> {
            TargetZoom zoom = new TargetZoom(cl, master, type);
            zoom.install();
            HookDiagnostics.hookMethod(active, new ObservedHook() {
                @Override protected void runAfter(MethodHookParam p) {
                    if (!p.hasThrowable()) zoom.activate(p.thisObject);
                }
            });
            HookDiagnostics.hookMethod(inactive, new ObservedHook() {
                @Override protected void runBefore(MethodHookParam p) { zoom.deactivate(p.thisObject); }
            });
        });
        HookDiagnostics.tryInstall("MasterAntibanding", () ->
                new MasterAntibanding(cl, context, master, type).install());
        log("installed v" + BuildInfo.VERSION + " camera=" + BuildInfo.CAMERA_CODE + " device=" + device.getClass().getName()
                + " types=" + profile.keySet() + " lenses=wide,tele,Standalone");
    }

    private static void installDirectionPreview(ClassLoader cl, CaptureCompletion captures) throws ReflectiveOperationException {
        Method toggle = Class.forName(BuildInfo.DIRECTION_OWNER, false, cl).getDeclaredMethod(BuildInfo.DIRECTION_METHOD);
        Method saveRange = Class.forName(BuildInfo.SAVE_RANGE_OWNER, false, cl).getDeclaredMethod(
                BuildInfo.SAVE_RANGE_METHOD, String.class, String.class, String.class);
        Class<?> zoom = Class.forName(BuildInfo.PREVIEW_ZOOM_OWNER, false, cl);
        Method protocol = zoom.getDeclaredMethod(BuildInfo.ZOOM_PROTOCOL);
        Method setZoom = zoom.getMethod(BuildInfo.PREVIEW_ZOOM_METHOD, float.class, int.class);
        // The range writer is shared with initialization and the range editor. Only follow a direction click.
        ThreadLocal<Boolean> switching = new ThreadLocal<>();
        HookDiagnostics.hookMethod(saveRange, new ObservedHook() {
            @Override protected void runAfter(MethodHookParam p) throws Throwable {
                if (switching.get() == null || p.hasThrowable()) return;
                String range = (String) p.args[2];
                float start = Float.parseFloat(range.substring(0, range.indexOf(':')));
                Object controller = protocol.invoke(null);
                if (controller == null) throw new IllegalStateException("MasterLive zoom controller unavailable");
                setZoom.invoke(controller, start, 12);
                captures.directionChanged();
                log("direction preview range=" + range + " start=" + start);
            }
        });
        HookDiagnostics.hookMethod(toggle, new ObservedHook() {
            @Override protected void runBefore(MethodHookParam p) { switching.set(true); }
            @Override protected void runAfter(MethodHookParam p) { switching.remove(); }
        });
    }

    private static Map<String, Object> profile(Class<?> bean) throws ReflectiveOperationException {
        // Experimental Aurora control intervals. Camera IDs and physical routing stay native.
        // b/c/e retain native indexing; d retains the bean layout (no direct reader found).
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("2", movement(bean, "2", true));
        map.put("3", movement(bean, "3", false));
        Object still = bean.getConstructor().newInstance();
        field(bean, "a").set(still, "0");
        map.put("0", still);
        return Collections.unmodifiableMap(map);
    }

    private static Object movement(Class<?> bean, String id, boolean main)
            throws ReflectiveOperationException {
        Object value = bean.getConstructor().newInstance();
        field(bean, "a").set(value, id);
        field(bean, "b").set(value, Arrays.asList("wide", "tele", "Standalone"));
        field(bean, "c").set(value, Arrays.asList(1.0f, 3.1f, 3.2f, 4.9f, 5.0f, 12.0f));
        field(bean, "d").set(value, main
                ? Arrays.asList(true, true, true, true, true, true)
                : Arrays.asList(false, true, false, true, false, true));
        field(bean, "e").set(value, Arrays.asList("1.0:3.1", "3.2:4.9", "5.0:12.0"));
        field(bean, "f").setBoolean(value, main);
        field(bean, "g").set(value, "wide");
        return value;
    }

    private static Method method(Class<?> owner, String name) throws NoSuchMethodException {
        for (Class<?> c = owner; c != null; c = c.getSuperclass()) {
            try { return c.getDeclaredMethod(name); }
            catch (NoSuchMethodException e) { /* 6.8 device profiles inherit Common methods. */ }
        }
        throw new NoSuchMethodException(owner.getName() + "." + name);
    }

    static Field field(Class<?> owner, String name) throws NoSuchFieldException {
        for (Class<?> c = owner; c != null; c = c.getSuperclass()) {
            try {
                Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                return f;
            } catch (NoSuchFieldException e) { /* Fields on known camera superclass. */ }
        }
        throw new NoSuchFieldException(owner.getName() + "." + name);
    }

    static void log(String message) {
        Log.i(TAG, message);
    }
}
