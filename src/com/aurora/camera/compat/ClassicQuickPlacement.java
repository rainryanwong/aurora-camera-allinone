package com.aurora.camera.compat;

import android.content.Context;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import com.aurora.camera.compat.classic.ClassicCatalog239;
import com.aurora.camera.diagnostics.HookDiagnostics;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.BooleanSupplier;

/** Edits one 2230 menu row using the host's own layout normalization and save path. */
final class ClassicQuickPlacement {
    private static final int SLOTS = 6, EMPTY = 216;
    private static final String TITLE = "徕卡经典风格";
    private final int id, textRes, menuImage;
    private final String key;
    private final Method available, defaults, saved, rows, normalize, store, repo, component;
    private final Method bindEditor;
    private final Constructor<?> dragView;
    private final Class<?> menuType;
    private final Field fragmentMode, currentMode, items, rowKey, rowIcon, rowTitle, itemView, editorIcon, editorLabel;
    private final ThreadLocal<Layout> building = new ThreadLocal<>();

    private static final class Layout {
        final Object menu;
        final ArrayList<Integer> desired;
        final int blankOrdinal;
        Layout(Object menu, ArrayList<Integer> desired, int blankOrdinal) {
            this.menu = menu;
            this.desired = desired;
            this.blankOrdinal = blankOrdinal;
        }
    }

    ClassicQuickPlacement(Host h, int id) throws ReflectiveOperationException {
        this.id = id;
        key = Integer.toString(id);
        textRes = h.field("Rh.e", "equip_street_cvtype_classic").getInt(null);
        menuImage = h.field("com.xiaomi.camera.m", "extra_tootle_item_image").getInt(null);
        menuType = h.type("u2.u");
        Class<?> data = h.type("com.android.camera.data.data.c");
        Class<?> row = h.type("com.android.camera.data.data.d");
        fragmentMode = h.field("com.android.camera.fragment.g", "mCurrentMode");
        currentMode = h.field(data, "mCurrentMode");
        items = h.field(data, "mItems");
        rowKey = h.field(row, "r");
        rowIcon = h.field(row, "c");
        rowTitle = h.field(row, "l");
        available = h.method("Y9.K", "b", int.class, Optional.class);
        defaults = h.method("Y9.K", "f", int.class, Optional.class);
        saved = h.method(menuType, "U", int.class);
        rows = h.method(menuType, "Y", ArrayList.class, boolean.class);
        normalize = h.method(menuType, "c0", ArrayList.class);
        store = h.method(data, "setComponentValue", int.class, String.class);
        repo = h.method("g2.a", "g");
        component = h.method("Xh.b", "u", Class.class);
        Class<?> holder = h.type("androidx.recyclerview.widget.RecyclerView$C");
        bindEditor = h.method("Y9.w", "onBindViewHolder", holder, int.class);
        dragView = h.type("Y9.z").getDeclaredConstructor(Context.class, row, String.class);
        itemView = h.field(holder, "itemView");
        editorIcon = h.field("Y9.P", "a");
        editorLabel = h.field("Y9.P", "b");
    }

    boolean isPinned(Object fragment) throws ReflectiveOperationException {
        Optional<?> value = (Optional<?>)component.invoke(repo.invoke(null), menuType);
        if (!value.isPresent()) return false;
        List<?> layout = (List<?>)saved.invoke(value.get(), fragmentMode.getInt(fragment));
        int slot = layout.indexOf(id);
        return slot >= 0 && slot < SLOTS;
    }

    @SuppressWarnings("unchecked")
    void install(BooleanSupplier supported, BooleanSupplier active) {
        HookDiagnostics.hookMethod(available, new StrictHook() {
            @Override protected void after(MethodHookParam p) {
                if (p.hasThrowable() || !supported.getAsBoolean() || !ClassicCatalog239.supportsMode((Integer)p.args[0])) return;
                List<Integer> allowed = (List<Integer>)p.getResult();
                if (!allowed.contains(id)) {
                    ArrayList<Integer> withEntry = new ArrayList<>(allowed);
                    withEntry.add(id);
                    p.setResult(withEntry);
                }
            }
        });
        StrictHook addToLayout = new StrictHook() {
            @Override protected void after(MethodHookParam p) {
                if (p.hasThrowable()) return;
                List<Integer> layout = (List<Integer>)p.getResult();
                if (layout.isEmpty()) return; // The host uses empty to initialize defaults.
                boolean present = supported.getAsBoolean() && ClassicCatalog239.supportsMode((Integer)p.args[0]);
                int at = layout.indexOf(id);
                if (present && at < 0) p.setResult(withDefaultEntry(layout));
                else if (!present && at >= 0) {
                    ArrayList<Integer> filtered = new ArrayList<>(layout);
                    if (at < SLOTS) filtered.set(at, EMPTY);
                    else filtered.remove(at);
                    p.setResult(filtered);
                }
            }
        };
        HookDiagnostics.hookMethod(defaults, addToLayout);
        HookDiagnostics.hookMethod(saved, addToLayout);
        HookDiagnostics.hookMethod(rows, new StrictHook() {
            @Override protected void before(MethodHookParam p) throws Throwable {
                if (!supported.getAsBoolean() || !ClassicCatalog239.supportsMode(currentMode.getInt(p.thisObject))) return;
                List<Integer> input = (List<Integer>)p.args[0];
                ArrayList<Integer> desired = (ArrayList<Integer>)normalize.invoke(null, withDefaultEntry(input));
                int index = desired.indexOf(id);
                int ordinal = 0;
                for (int i = 0; i < index; i++) if (desired.get(i) == EMPTY) ordinal++;
                Layout layout = new Layout(p.thisObject, desired, ordinal);
                p.setObjectExtra("classicLayout", layout);
                p.setObjectExtra("previousLayout", building.get());
                building.set(layout);
                // Stock Y only constructs known config IDs. Request its ordinary empty item
                // at our position, then configure that same item before the editor sees it.
                ArrayList<Integer> nativeRows = new ArrayList<>(desired);
                nativeRows.set(index, EMPTY);
                p.args[0] = nativeRows;
            }
            @Override protected void after(MethodHookParam p) throws Throwable {
                Layout layout = (Layout)p.getObjectExtra("classicLayout");
                if (layout == null) return;
                Layout previous = (Layout)p.getObjectExtra("previousLayout");
                if (previous == null) building.remove(); else building.set(previous);
                if (p.hasThrowable()) return;
                int ordinal = 0;
                for (Object row : (List<?>)items.get(p.thisObject)) {
                    if (!"216".equals(rowKey.get(row)) || ordinal++ != layout.blankOrdinal) continue;
                    rowKey.set(row, key);
                    rowIcon.setInt(row, id);
                    rowTitle.setInt(row, textRes);
                    return;
                }
                throw new IllegalStateException("Classic style editor row missing");
            }
        });
        HookDiagnostics.hookMethod(store, new StrictHook() {
            @Override protected void before(MethodHookParam p) {
                if (!menuType.isInstance(p.thisObject)) return;
                Layout layout = building.get();
                // Save the user's actual arrangement in the host's single normal write.
                if (layout != null && layout.menu == p.thisObject) p.args[1] = layout.desired.toString();
            }
        });
        HookDiagnostics.hookMethod(bindEditor, new StrictHook() {
            @Override protected void after(MethodHookParam p) throws Throwable {
                if (p.hasThrowable()) return;
                View view = (View)itemView.get(p.args[0]);
                if (!key.equals(view.getTag())) return;
                ClassicQuickIcon.bind((ImageView)editorIcon.get(p.args[0]), active.getAsBoolean());
                ((TextView)editorLabel.get(p.args[0])).setText(TITLE);
                view.setContentDescription(TITLE);
            }
        });
        HookDiagnostics.hookMethod(dragView, new StrictHook() {
            @Override protected void after(MethodHookParam p) throws Throwable {
                if (p.hasThrowable() || !key.equals(rowKey.get(p.args[1]))) return;
                View drag = (View)p.thisObject;
                ClassicQuickIcon.bind((ImageView)drag.findViewById(menuImage), active.getAsBoolean());
            }
        });
    }

    private ArrayList<Integer> withDefaultEntry(List<Integer> layout) {
        ArrayList<Integer> result = new ArrayList<>(layout);
        if (!result.contains(id)) {
            while (result.size() < SLOTS) result.add(EMPTY);
            result.add(id);
        }
        return result;
    }
}
