package com.aurora.camera.compat;

import com.aurora.camera.diagnostics.HookDiagnostics;

import android.content.Context;
import android.view.View;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;

/** F28: block unsupported cards; use black-white film for an unsaved legendary choice. */
public final class LegendaryClickHooks {
    private LegendaryClickHooks() {}

    public static HookPlan resolve(Host host) throws ReflectiveOperationException {
        final Method click = host.method(BuildInfo.M3_CARD_OWNER, BuildInfo.M3_CARD_METHOD, View.class);
        final Method defaultValue = host.method(BuildInfo.M3_LEGEND, "getDefaultValue", int.class);
        final Method readChoice = host.method("Xh.a", "m", String.class, String.class);
        final Method busy = host.method(BuildInfo.M3_BUSY_OWNER, BuildInfo.M3_BUSY_METHOD);
        final Method showToast = host.method(BuildInfo.BRIGHT_TOAST_OWNER, BuildInfo.BRIGHT_TOAST_METHOD, Context.class, String.class);
        final Method position = host.method(
                "androidx.recyclerview.widget.RecyclerView$C", "getBindingAdapterPosition");
        final Field adapter = host.field(click.getDeclaringClass(), "a");
        final Field holder = host.field(click.getDeclaringClass(), "b");
        final Field selected = host.field(adapter.getType(), "c");
        final Field items = host.field(adapter.getType(), "b");
        final Field token = host.field("com.android.camera.data.data.d", "r");
        final com.aurora.camera.compat.legend.M3Preview260 preview=new com.aurora.camera.compat.legend.M3Preview260(
                host, defaultValue.getDeclaringClass(), host.method(BuildInfo.M3_ENGINE_OWNER, BuildInfo.M3_ENGINE_METHOD),
                host.method(BuildInfo.M3_RENDER_OWNER, BuildInfo.M3_RENDER_METHOD, boolean.class),
                host.method(BuildInfo.M3_SWAP_OWNER, BuildInfo.M3_SWAP_METHOD), BuildInfo.M3_INPUT, BuildInfo.M3_OUTPUT,
                host.method(BuildInfo.M3_RELEASE_OWNER, BuildInfo.M3_RELEASE_METHOD), host.type(BuildInfo.M3_METADATA_OWNER));
        if (click.getReturnType() != void.class || defaultValue.getReturnType() != String.class
                || readChoice.getReturnType() != String.class
                || busy.getReturnType() != boolean.class
                || position.getReturnType() != int.class || selected.getType() != int.class
                || token.getType() != String.class || items.getType() != List.class
                || holder.getType() != host.type(adapter.getType().getName() + "$a")) {
            throw new NoSuchMethodException("F28 legendary card contract differs from stock camera");
        }
        return new HookPlan() {
            public String id() { return "F28.legendary-card-click"; }
            public void install() {
                try{preview.install();}catch(Exception failure){throw new IllegalStateException("M3 preview installation failed",failure);}
                HookDiagnostics.hookMethod(defaultValue, new StrictHook() {
                    @Override protected void after(MethodHookParam p) {
                        // ComponentData computes this default, then reads its key using
                        // the computed fallback. Stored values retain precedence; no
                        // preference write or explicit-selection override occurs here.
                        if (!p.hasThrowable() && ((Integer) p.args[0]) == 256) {
                            p.setResult("M3");
                        }
                    }
                });
                // Supply the effective choice before ComponentData validates the value
                // and potentially resets the stored preference.
                HookDiagnostics.hookMethod(readChoice, new StrictHook() {
                    @Override protected void after(MethodHookParam p) {
                        if ("pref_legendary_mode_key".equals(p.args[0]) && !p.hasThrowable()
                                && blocked((String) p.getResult())) {
                            p.setResult("M3");
                        }
                    }
                });
                HookDiagnostics.hookMethod(click, new StrictHook() {
                    @Override protected void before(MethodHookParam p) throws Throwable {
                        Object owner = adapter.get(p.thisObject);
                        owner.getClass(); // The original callback also requires its captured adapter.
                        // This is the original read-only busy query, before accessing a stale holder.
                        if ((Boolean) busy.invoke(null)) return;
                        int index = (Integer) position.invoke(holder.get(p.thisObject));
                        if (index == -1 || index == selected.getInt(owner)) return;
                        List<?> list = (List<?>) items.get(owner);
                        if (index >= 0 && index < list.size()
                                && blocked((String) token.get(list.get(index)))) {
                            p.setResult(null);
                            showToast.invoke(null, ((View) p.args[0]).getContext(), "本设备不支持");
                        }
                    }
                });
            }
        };
    }

    static boolean blocked(String token) {
        if ("M9".equals(token)) return !"1".equals(System.getProperty("cam18.legendary.v1.M9.ready"));
        if ("M10R".equals(token)) return !"1".equals(System.getProperty("cam18.legendary.v1.M10R.ready"));
        return false;
    }
}
