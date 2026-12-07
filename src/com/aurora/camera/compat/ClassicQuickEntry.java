package com.aurora.camera.compat;

import android.view.View;
import android.widget.ImageView;
import com.aurora.camera.diagnostics.HookDiagnostics;
import java.lang.ref.WeakReference;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Shared native dropdown and editable top-bar item for classic style selection. */
final class ClassicQuickEntry {
    private final Method menuItems, clickItem, closeMenu, updateItem, buildAppearance;
    private final Constructor<?> itemBuilder, menuItem, appearanceBuilder;
    private final Field configId, provider, icon, text, enabled, holderView;
    private final Method bindRow, factory;
    private final ClassicQuickPlacement placement;
    private final ClassicQuickTop top;
    private final int menuImage;
    private final Class<?> providerType;
    private final int iconId;
    private WeakReference<Object> owner = new WeakReference<>(null);
    private Object tile;

    ClassicQuickEntry(Host h) throws ReflectiveOperationException {
        menuItems = h.method("p5.T", "Ks");
        clickItem = h.method("p5.T", "Ps", View.class);
        closeMenu = h.method("p5.T", "onBackEvent", int.class);
        updateItem = h.method("p5.T", "A2", int[].class);
        Class<?> builder = h.type("b5.i$a");
        itemBuilder = builder.getDeclaredConstructor();
        menuItem = h.type("b5.i").getDeclaredConstructor(builder);
        configId = h.field(builder, "a");
        provider = h.field(builder, "d");
        providerType = provider.getType();
        Class<?> appearance = h.type("b5.a$a");
        appearanceBuilder = appearance.getDeclaredConstructor();
        buildAppearance = h.method(appearance, "a");
        icon = h.field(appearance, "a");
        text = h.field(buildAppearance.getReturnType(), "f");
        enabled = h.field(buildAppearance.getReturnType(), "h");
        iconId = h.field("Rh.b", "ic_cvtype_item_classic_top_menu_cn").getInt(null);
        Class<?> holder = h.type("androidx.recyclerview.widget.RecyclerView$C");
        holderView = h.field(holder, "itemView");
        menuImage = h.field("com.xiaomi.camera.m", "extra_tootle_item_image").getInt(null);
        bindRow = h.method("p5.c", "onBindViewHolder", holder, int.class);
        factory = h.method(BuildInfo.DIRECTOR_BUILD_ITEM_OWNER, BuildInfo.DIRECTOR_BUILD_ITEM_METHOD, int.class);
        placement = new ClassicQuickPlacement(h, iconId);
        top = new ClassicQuickTop(h);
    }

    void install(Supplier<String> label, Consumer<View> open, BooleanSupplier supported, BooleanSupplier active) {
        try {
                    Object builder = itemBuilder.newInstance();
                    configId.setInt(builder, iconId);
                    Object appearance = appearanceBuilder.newInstance();
                    icon.setInt(appearance, iconId);
                    Object data = buildAppearance.invoke(appearance);
                    provider.set(builder, Proxy.newProxyInstance(providerType.getClassLoader(),
                            new Class<?>[]{providerType}, (proxy, method, args) -> {
                        if (method.getDeclaringClass() == Object.class)
                            return Options229.objectMethod(proxy, method.getName(), args);
                        text.set(data, "徕卡经典风格\n" + label.get());
                        enabled.setBoolean(data, active.getAsBoolean());
                        return data;
                    }));
                    top.configure(builder, iconId, label, active, open);
                    tile = menuItem.newInstance(builder);
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException("Cannot create the classic style menu item", failure);
        }
        placement.install(supported, active);
        top.install();
        HookDiagnostics.hookMethod(factory, new StrictHook() {
            @Override protected void before(MethodHookParam p) {
                if ((Integer)p.args[0] == iconId) p.setResult(tile);
            }
        });
        HookDiagnostics.hookMethod(bindRow, new StrictHook() {
            @Override protected void after(MethodHookParam p) throws Throwable {
                if (p.hasThrowable()) return;
                View row = (View)holderView.get(p.args[0]);
                if (row.getTag() == tile) ClassicQuickIcon.bind((ImageView)row.findViewById(menuImage), active.getAsBoolean());
            }
        });
        HookDiagnostics.hookMethod(menuItems, new StrictHook() {
            @Override protected void after(MethodHookParam p) throws Throwable {
                if (p.hasThrowable()) return;
                List<?> stockItems = (List<?>)p.getResult();
                owner = new WeakReference<>(p.thisObject);
                boolean visible = supported.getAsBoolean() && !placement.isPinned(p.thisObject);
                if (visible != stockItems.contains(tile)) {
                    List<Object> items = new ArrayList<>(stockItems);
                    if (visible) items.add(tile);
                    else items.remove(tile);
                    p.setResult(items);
                }
            }
        });
        HookDiagnostics.hookMethod(clickItem, new StrictHook() {
            @Override protected void before(MethodHookParam p) throws Throwable {
                View view = (View)p.args[0];
                if (tile == null || view.getTag() != tile) return;
                p.setResult(null);
                if (active.getAsBoolean()) {
                    closeMenu.invoke(p.thisObject, 1);
                    open.accept(view);
                }
            }
        });
    }

    void refresh() {
        top.refresh(iconId);
        Object menu = owner.get();
        if (menu == null) return;
        try {
            // Native A2 skips hidden menus; opening them binds fresh data through Ks().
            updateItem.invoke(menu, new int[]{iconId});
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException("Cannot refresh the classic style menu tile", failure);
        }
    }
}
