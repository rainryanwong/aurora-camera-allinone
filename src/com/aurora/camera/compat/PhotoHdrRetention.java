package com.aurora.camera.compat;

import com.aurora.camera.diagnostics.HookDiagnostics;
import java.lang.reflect.Method;

/** Preserve explicit HDR-on values when the native HDR reset removes their keys. */
final class PhotoHdrRetention implements HookPlan {
    private final Method reset, read, remove, loadMode, hdrKey, restoreWorkspace, setHdr;
    private final java.lang.reflect.Field parentData;
    private final ThreadLocal<ModeLoad> loading = new ThreadLocal<>();

    private static final class ModeLoad {
        Object data;
        String key;
        boolean restoringAi;
    }
    private final ThreadLocal<Object> resetting = new ThreadLocal<>();

    PhotoHdrRetention(Host host) throws ReflectiveOperationException {
        Class<?> data = host.type("Xh.a");
        loadMode = host.method("u6.b", "a", host.type("com.android.camera.module.X"));
        hdrKey = host.method("r2.A", "getKey", int.class);
        parentData = host.field("com.android.camera.data.data.c", "mParentDataItem");
        reset = host.method("r2.A", "x", data);
        read = host.method(data, "m", String.class, String.class);
        restoreWorkspace = host.method("z3.b", "M", int.class, host.type("z3.c"), boolean.class);
        setHdr = host.method("r2.A", "setComponentValue", int.class, String.class);
        remove = host.method(data, "s", String.class);
    }

    private static boolean isOn(String value) {
        return "normal".equals(value) || "on".equals(value);
    }

    @Override public String id() { return "photo-hdr-retention"; }

    @Override public void install() {
        HookDiagnostics.hookMethod(reset, new StrictHook() {
            @Override protected void before(MethodHookParam param) {
                param.setObjectExtra("outerHdrReset", resetting.get());
                resetting.set(param.args[0]);
            }
            @Override protected void after(MethodHookParam param) {
                Object outer = param.getObjectExtra("outerHdrReset");
                if (outer == null) resetting.remove();
                else resetting.set(outer);
            }
        });
        // The mode loader can reset flash and remove that mode's HDR key directly.
        HookDiagnostics.hookMethod(loadMode, new StrictHook() {
            @Override protected void before(MethodHookParam p) {
                p.setObjectExtra("outerModeLoad", loading.get());
                loading.set(new ModeLoad());
            }
            @Override protected void after(MethodHookParam p) {
                ModeLoad outer = (ModeLoad) p.getObjectExtra("outerModeLoad");
                if (outer == null) loading.remove();
                else loading.set(outer);
            }
        });
        // Startup replays an AI shooting workspace containing its own HDR default.
        // Explicit preset selection outside the mode loader still applies all values.
        HookDiagnostics.hookMethod(restoreWorkspace, new StrictHook() {
            @Override protected void before(MethodHookParam p) {
                ModeLoad load = loading.get();
                if (load == null) return;
                p.setObjectExtra("previousAiRestore", load.restoringAi);
                load.restoringAi = (int) p.args[0] == 168;
            }
            @Override protected void after(MethodHookParam p) {
                ModeLoad load = loading.get();
                if (load != null) load.restoringAi = Boolean.TRUE.equals(p.getObjectExtra("previousAiRestore"));
            }
        });
        HookDiagnostics.hookMethod(setHdr, new StrictHook() {
            @Override protected void before(MethodHookParam p) throws ReflectiveOperationException {
                ModeLoad load = loading.get();
                if (load == null || !load.restoringAi || (int) p.args[0] != 168
                        || !"auto".equals(p.args[1])) return;
                Object data = parentData.get(p.thisObject);
                String key = (String) hdrKey.invoke(p.thisObject, p.args[0]);
                String value = (String) read.invoke(data, key, null);
                if (isOn(value)) p.args[1] = value;
            }
        });
        HookDiagnostics.hookMethod(hdrKey, new StrictHook() {
            @Override protected void after(MethodHookParam p) throws IllegalAccessException {
                ModeLoad load = loading.get();
                if (load == null || p.hasThrowable()) return;
                load.key = (String) p.getResult();
                load.data = parentData.get(p.thisObject);
            }
        });
        HookDiagnostics.hookMethod(remove, new StrictHook() {
            @Override protected void before(MethodHookParam param) throws Throwable {
                if (resetting.get() != param.thisObject) {
                    ModeLoad load = loading.get();
                    if (load == null || load.data != param.thisObject || !param.args[0].equals(load.key)) return;
                    load.key = null;
                }
                String value = (String) read.invoke(param.thisObject, param.args[0], null);
                if (isOn(value)) param.setResult(param.thisObject);
            }
        });
    }
}
