package com.aurora.camera.compat;

import com.aurora.camera.diagnostics.HookDiagnostics;

import android.view.View;
import java.lang.reflect.Method;

/** F28: keep the existing binding/animation and hide only the exact stock icon. */
public final class AiIconHooks {
    private AiIconHooks() {}

    public static HookPlan resolve(Host host) throws ReflectiveOperationException {
        final Method bind = host.method(BuildInfo.AI_ICON_BIND_OWNER, BuildInfo.AI_ICON_BIND_METHOD, int.class, View.class);
        if (bind.getReturnType() != View.class)
            throw new NoSuchMethodException("F28 FragmentAi.us return type");
        return new HookPlan() {
            public String id() { return "F28.ai-middle-icon"; }
            public void install() {
                HookDiagnostics.hookMethod(bind, new StrictHook() {
                    @Override protected void after(MethodHookParam p) {
                        if (!p.hasThrowable() && p.getResult() instanceof View) {
                            View icon = (View) p.getResult();
                            int smart = icon.getResources().getIdentifier("ai_feature_smart_composition", "id", "com.android.camera");
                            if (smart != 0 && smart == (Integer) p.args[0]) icon.setVisibility(View.GONE);
                        }
                    }
                });
            }
        };
    }
}
