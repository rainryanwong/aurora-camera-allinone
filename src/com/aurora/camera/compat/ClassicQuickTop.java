package com.aurora.camera.compat;

import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import com.aurora.camera.diagnostics.HookDiagnostics;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Top-bar appearance and primary click for the same item used by the dropdown. */
final class ClassicQuickTop {
    private static final String TITLE = "徕卡经典风格 · ";
    private final Field alignment, provider, click, builderIcon, builderDisabled, builderDescription;
    private final Field resultIcon, resultDescription, resultDisabled, topView, recyclerView;
    private final Constructor<?> appearance;
    private final Method build, bindTop, bindRecycler, top, redraw;
    private int placeholderIcon;

    ClassicQuickTop(Host h) throws ReflectiveOperationException {
        Class<?> config = h.type("b5.i$a");
        alignment = h.field(config, "b");
        provider = h.field(config, "c");
        click = h.field(config, "e");
        Class<?> style = h.type("b5.j$a");
        appearance = style.getDeclaredConstructor();
        builderIcon = h.field(style, "a");
        builderDescription = h.field(style, "f");
        builderDisabled = h.field(style, "i");
        build = h.method(style, "a");
        Class<?> result = build.getReturnType();
        resultIcon = h.field(result, "a");
        resultDescription = h.field(result, "g");
        resultDisabled = h.field(result, "k");
        bindTop = h.method("ba.f", "g", result);
        topView = h.field("com.android.camera2.compat.theme.custom.mm.top.topbarview.TopBarView$l", "d");
        bindRecycler = h.method("Z9.j", "c", result);
        recyclerView = h.field("androidx.recyclerview.widget.RecyclerView$C", "itemView");
        top = h.method("R6.o1", "a");
        redraw = h.method("R6.o1", "b1", int[].class);
    }

    void configure(Object builder, int iconId, Supplier<String> label, BooleanSupplier active,
                   Consumer<View> open) throws ReflectiveOperationException {
        placeholderIcon = iconId;
        alignment.setInt(builder, Gravity.END);
        Class<?> api = provider.getType();
        provider.set(builder, Proxy.newProxyInstance(api.getClassLoader(), new Class<?>[]{api}, (proxy, method, args) -> {
            if (method.getDeclaringClass() == Object.class) return Options229.objectMethod(proxy, method.getName(), args);
            Object data = appearance.newInstance();
            builderIcon.setInt(data, iconId);
            builderDescription.set(data, TITLE + label.get());
            builderDisabled.setBoolean(data, !active.getAsBoolean());
            return build.invoke(data);
        }));
        click.set(builder, (View.OnClickListener)view -> {
            if (active.getAsBoolean()) open.accept(view);
        });
    }

    void install() {
        bindIcon(bindTop, topView);
        bindIcon(bindRecycler, recyclerView);
    }

    private void bindIcon(Method binding, Field viewField) {
        HookDiagnostics.hookMethod(binding, new StrictHook() {
            @Override protected void after(MethodHookParam p) throws Throwable {
                Object item = p.args[0];
                if (p.hasThrowable() || item == null || resultIcon.getInt(item) != placeholderIcon) return;
                String description = (String)resultDescription.get(item);
                if (description == null || !description.startsWith(TITLE)) return;
                View view = (View)viewField.get(p.thisObject);
                if (view instanceof ImageView) {
                    ClassicQuickIcon.bind((ImageView)view, !resultDisabled.getBoolean(item));
                    view.setContentDescription(description);
                }
            }
        });
    }

    void refresh(int id) {
        try {
            Optional<?> bar = (Optional<?>)top.invoke(null);
            if (bar.isPresent()) redraw.invoke(bar.get(), new int[]{id});
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException("Cannot refresh pinned classic style", failure);
        }
    }
}
