package com.aurora.camera.compat;

import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.lang.reflect.Method;

/** The 14 Ultra selector sits inside the top edge of the six live thumbnails. */
final class MultiCameraSaveSelector implements View.OnLayoutChangeListener {
    private final Method readType, config;
    final Method writeType;
    private FrameLayout root;
    private View surface;
    private LinearLayout options;
    private TextView merged, standalone;

    MultiCameraSaveSelector(Host host, Method readType) throws ReflectiveOperationException {
        this.readType = readType;
        config = host.method("R6.D", "b");
        writeType = host.method("r6.f0", "ic", String.class);
    }

    void show(View topBar) throws ReflectiveOperationException {
        FrameLayout container = topBar.getRootView().findViewById(0x7f0b019d);
        View preview = topBar.getRootView().findViewById(0x7f0b08e6);
        if (container == null || preview == null) return;
        if (root != container || surface != preview) {
            hide();
            root = container;
            surface = preview;
            options = new LinearLayout(root.getContext());
            options.setGravity(Gravity.CENTER);
            options.setBackground(pill(0x33000000, 0x66ffffff));
            int inset = dp(2);
            options.setPadding(inset, inset, inset, inset);
            merged = option(0x7f14068f, "MERGED");
            standalone = option(0x7f140691, "STANDALONE");
            FrameLayout.LayoutParams layout = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.LEFT);
            root.addView(options, layout);
            root.addOnLayoutChangeListener(this);
            surface.addOnLayoutChangeListener(this);
            options.addOnLayoutChangeListener(this);
        }
        refresh();
        position();
    }

    void hide() {
        if (root == null) return;
        options.removeOnLayoutChangeListener(this);
        surface.removeOnLayoutChangeListener(this);
        root.removeOnLayoutChangeListener(this);
        root.removeView(options);
        root = null;
        surface = null;
        options = null;
        merged = standalone = null;
    }

    private TextView option(int label, String type) {
        TextView item = new TextView(root.getContext());
        item.setText(label);
        item.setTextSize(13);
        item.setGravity(Gravity.CENTER);
        item.setSingleLine();
        item.setMinWidth(dp(44));
        item.setMinimumHeight(dp(24));
        item.setPadding(dp(7), 0, dp(7), 0);
        item.setOnClickListener(v -> {
            try {
                if (v.isSelected()) return;
                Object target = config.invoke(null);
                if (target != null) {
                    writeType.invoke(target, type);
                }
            } catch (ReflectiveOperationException failure) {
                throw new IllegalStateException("Cannot select multi-camera save mode", failure);
            }
        });
        options.addView(item);
        return item;
    }

    void refresh() throws ReflectiveOperationException {
        if (options == null) return;
        boolean separate = "STANDALONE".equals(readType.invoke(null));
        style(merged, !separate);
        style(standalone, separate);
    }

    private void style(TextView item, boolean selected) {
        item.setSelected(selected);
        item.setTextColor(selected ? Color.BLACK : Color.WHITE);
        item.setTypeface(Typeface.DEFAULT, selected ? Typeface.BOLD : Typeface.NORMAL);
        item.setBackground(selected ? pill(Color.WHITE, 0) : null);
    }

    private GradientDrawable pill(int color, int border) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setCornerRadius(dp(20));
        drawable.setColor(color);
        if (border != 0) drawable.setStroke(dp(1), border);
        return drawable;
    }

    private int dp(int value) {
        return Math.round(value * root.getResources().getDisplayMetrics().density);
    }

    @Override public void onLayoutChange(View view, int l, int t, int r, int b, int ol, int ot, int or, int ob) {
        position();
    }

    private void position() {
        if (root == null || options.getWidth() == 0 || surface.getWidth() == 0) return;
        int[] origin = new int[2], preview = new int[2];
        root.getLocationInWindow(origin);
        surface.getLocationInWindow(preview);
        float left = preview[0] - origin[0] + (surface.getWidth() - options.getWidth()) / 2f;
        options.setX(Math.max(0, Math.min(left, root.getWidth() - options.getWidth())));
        options.setY(preview[1] - origin[1] + dp(8));
    }
}
