package com.aurora.camera.compat;

import com.aurora.camera.diagnostics.HookDiagnostics;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import android.content.Intent;
import java.util.concurrent.atomic.AtomicBoolean;

/** Let the stock layout editor move the two built-in camera modes enabled by this port. */
final class MoreModeEditing {
    private MoreModeEditing() {}

    static HookPlan resolve(Host host) throws ReflectiveOperationException {
        Class<?> adapter = host.type(BuildInfo.EDIT_MODE_TYPE_OWNER);
        Method viewType = host.method(adapter, BuildInfo.EDIT_MODE_TYPE_METHOD, int.class);
        Method getItem = host.method(adapter, BuildInfo.EDIT_MODE_ITEM_METHOD, int.class);
        Field modeId = host.field(getItem.getReturnType(), BuildInfo.EDIT_MODE_ID);
        Method exit = host.method(BuildInfo.PINNED_EXIT_OWNER, BuildInfo.PINNED_EXIT_METHOD);
        Method index = host.method(BuildInfo.PINNED_CURRENT_OWNER, BuildInfo.PINNED_CURRENT_METHOD);
        Method isPinned = host.method(BuildInfo.PINNED_MEMBER_OWNER, BuildInfo.PINNED_MEMBER_METHOD, int.class);
        ThreadLocal<Integer> exiting = new ThreadLocal<>();
        Class<?> info = host.type(BuildInfo.PINNED_INTENT_INFO);
        Method launch = host.method(BuildInfo.PINNED_LAUNCH_OWNER, BuildInfo.PINNED_LAUNCH_METHOD,
                info, boolean.class, boolean.class, boolean.class);
        Method savedMode = host.method(BuildInfo.PINNED_SAVED_OWNER, BuildInfo.PINNED_SAVED_METHOD, int.class);
        Method edit = host.method(BuildInfo.PINNED_EDIT_OWNER, BuildInfo.PINNED_EDIT_METHOD);
        Method write = host.method(BuildInfo.PINNED_WRITE_OWNER, BuildInfo.PINNED_WRITE_METHOD, int.class, String.class);
        Method apply = host.method(BuildInfo.PINNED_APPLY_OWNER, BuildInfo.PINNED_APPLY_METHOD);
        Field intent = host.field(info, BuildInfo.PINNED_INTENT_FIELD);
        AtomicBoolean firstLaunch = new AtomicBoolean(true);
        ThreadLocal<Boolean> desktopLaunch = new ThreadLocal<>();
        return new HookPlan() {
            public String id() { return "more-mode-editing"; }
            public void install() {
                HookDiagnostics.hookMethod(exit, new StrictHook() {
                    @Override protected void before(MethodHookParam p) throws ReflectiveOperationException {
                        int mode = (int) index.invoke(p.thisObject);
                        p.setObjectExtra("previous-exit", exiting.get());
                        if (mode == 164 || mode == 224) exiting.set(mode);
                        else exiting.remove();
                    }
                    @Override protected void after(MethodHookParam p) {
                        Integer previous = (Integer) p.getObjectExtra("previous-exit");
                        if (previous == null) exiting.remove(); else exiting.set(previous);
                    }
                });
                HookDiagnostics.hookMethod(launch, new StrictHook() {
                    @Override protected void before(MethodHookParam p) throws IllegalAccessException {
                        if (!firstLaunch.getAndSet(false)) return;
                        Intent source = (Intent) intent.get(p.args[0]);
                        if (source != null && Intent.ACTION_MAIN.equals(source.getAction())
                                && source.hasCategory(Intent.CATEGORY_LAUNCHER)) {
                            desktopLaunch.set(true);
                            p.setObjectExtra("desktop-launch", Boolean.TRUE);
                        }
                    }
                    @Override protected void after(MethodHookParam p) {
                        if (Boolean.TRUE.equals(p.getObjectExtra("desktop-launch"))) desktopLaunch.remove();
                    }
                });
                HookDiagnostics.hookMethod(savedMode, new StrictHook() {
                    @Override protected void after(MethodHookParam p) throws ReflectiveOperationException {
                        if (desktopLaunch.get() != null && (int) p.args[0] == 0 && !p.hasThrowable()
                                && Integer.valueOf(224).equals(p.getResult())) {
                            // The camera reads this key in both the preload and the actual launch.
                            Object editor = edit.invoke(p.thisObject);
                            write.invoke(editor, 163, "pref_camera_mode_key_intent_0");
                            apply.invoke(editor);
                            p.setResult(163);
                            p.setObjectExtra("mirror-cold-start", Boolean.TRUE);
                        }
                    }
                    @Override protected boolean countsAsRun(MethodHookParam p) {
                        return Boolean.TRUE.equals(p.getObjectExtra("mirror-cold-start"));
                    }
                });
                HookDiagnostics.hookMethod(isPinned, new StrictHook() {
                    @Override protected void after(MethodHookParam p) {
                        Integer mode = exiting.get();
                        if (mode != null && mode.equals(p.args[0]) && !p.hasThrowable() && Boolean.TRUE.equals(p.getResult())) {
                            p.setResult(false);
                            p.setObjectExtra("pinned-self-exit", Boolean.TRUE);
                        }
                    }
                    @Override protected boolean countsAsRun(MethodHookParam p) {
                        return Boolean.TRUE.equals(p.getObjectExtra("pinned-self-exit"));
                    }
                });
                HookDiagnostics.hookMethod(viewType, new StrictHook() {
                    @Override protected void after(MethodHookParam p) throws ReflectiveOperationException {
                        if (p.hasThrowable() || (int)p.getResult() != 10) return;
                        Object item = getItem.invoke(p.thisObject, p.args[0]);
                        String id = (String)modeId.get(item);
                        if ("164".equals(id) || "224".equals(id)) {
                            p.setResult(0);
                            p.setObjectExtra("more-mode-unlocked", Boolean.TRUE);
                        }
                    }
                    @Override protected boolean countsAsRun(MethodHookParam p) {
                        return !p.hasThrowable() && Boolean.TRUE.equals(p.getObjectExtra("more-mode-unlocked"));
                    }
                });
            }
        };
    }
}
