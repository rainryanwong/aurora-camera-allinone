package com.aurora.camera.compat.filter;

import com.aurora.camera.compat.BuildInfo;
import com.aurora.camera.compat.HookPlan;
import com.aurora.camera.compat.Host;
import com.aurora.camera.compat.Options229;
import com.aurora.camera.compat.StrictHook;
import com.aurora.camera.diagnostics.HookDiagnostics;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** Keep Pro's native filter cards visible until a card requests its detail page. */
public final class ProPhotoFilterList implements HookPlan {
    public static final String KEY = "aurora_pro_photo_filter_list";
    private final Options229 options;
    private final Method checkDetail, runningData, proDispatch, showList;
    private final Field mode, cardState, requestedMode, requestedPanel, completion;
    private final Constructor<?> listDispatch;

    public ProPhotoFilterList(Host host) throws ReflectiveOperationException {
        options = new Options229(host);
        checkDetail = host.method(BuildInfo.FS_SAVE_OWNER, "av", boolean.class);
        runningData = host.method("g2.a", "j");
        cardState = host.field(runningData.getReturnType(), "E");
        mode = host.field("com.android.camera.fragment.g", "mCurrentMode");
        String capture = "com.android.camera.features.mode.capture.";
        Class<?> pro = host.type(capture + "n");
        proDispatch = host.method(pro, "invoke", Object.class);
        requestedPanel = host.field(pro, "a");
        requestedMode = host.field(pro, "b");
        completion = host.field(pro, "c");
        Class<?> list = host.type(capture + "q");
        listDispatch = list.getDeclaredConstructor(int.class);
        showList = host.method(list, "invoke", Object.class);
    }

    public String id() { return "ProPhotoFilterList"; }

    public void install() {
        HookDiagnostics.hookMethod(proDispatch, new StrictHook() {
            @Override protected void before(MethodHookParam p) throws Throwable {
                if (requestedMode.getInt(p.thisObject) != 167 || completion.get(p.thisObject) != null) return;
                int panel = requestedPanel.getInt(p.thisObject);
                if ((panel != 0xbb1 && panel != 0xbb2) || !options.enabled(KEY)) return;
                // Pro normally replaces the bottom fragment AND hides it (operations 2, 5).
                // Photo's dispatcher performs the same replacement, leaving the cards visible.
                p.setResult(showList.invoke(listDispatch.newInstance(panel), p.args[0]));
            }
        });
        HookDiagnostics.hookMethod(checkDetail, new StrictHook() {
            @Override protected void before(MethodHookParam p) throws Throwable {
                if (mode.getInt(p.thisObject) != 167 || !options.enabled(KEY)) return;
                // The host uses state 5 to restore an already open detail panel.
                // Normal card selection has its own detail transition (Bu).
                if (cardState.getInt(runningData.invoke(null)) != 5) p.setResult(null);
            }
        });
    }
}
