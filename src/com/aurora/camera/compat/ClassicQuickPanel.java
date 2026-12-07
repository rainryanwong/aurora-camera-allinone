package com.aurora.camera.compat;

import android.app.Activity;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.LinearLayout;
import android.widget.FrameLayout;
import android.widget.TextView;
import com.aurora.camera.compat.classic.ClassicCatalog239;
import java.util.function.Predicate;

/** A compact picker above the camera's bottom system inset. */
final class ClassicQuickPanel {
    private static final int SHEET = 0xff202020;
    private static final int CHIP = 0xff383838;
    private static final int ACCENT = 0xffffcf38;
    private final String[] labels = ClassicCatalog239.LABELS.clone();
    private FrameLayout openPanel;

    ClassicQuickPanel() {
        labels[ClassicCatalog239.index("12su")] = "12SU";
        labels[ClassicCatalog239.index("fuxi")] = "Mi13";
        labels[ClassicCatalog239.index("13u")] = "13U";
        labels[ClassicCatalog239.index("zizhan")] = "Fold2";
        labels[ClassicCatalog239.index("bixi")] = "Flip2";
    }

    String label(String id) {
        return labels[ClassicCatalog239.index(id)];
    }

    boolean close() {
        if (openPanel == null) return false;
        ((ViewGroup)openPanel.getParent()).removeView(openPanel);
        return true;
    }

    void show(View entry, String current, Predicate<String> select) {
        Context owner = entry.getContext();
        while (owner instanceof ContextWrapper && !(owner instanceof Activity))
            owner = ((ContextWrapper)owner).getBaseContext();
        if (!(owner instanceof Activity)) throw new IllegalStateException("Camera menu has no activity");
        Activity activity = (Activity)owner;
        if (activity.isFinishing() || activity.isDestroyed()) return;
        FrameLayout root = (FrameLayout)activity.getWindow().getDecorView();
        close();

        Insets safe = root.getRootWindowInsets().getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
        boolean landscape = root.getWidth() > root.getHeight();
        int columns = landscape ? 5 : 3;
        int width = Math.min(dp(activity, landscape ? 464 : 368),
                root.getWidth() - safe.left - safe.right - dp(activity, 16));
        LinearLayout sheet = new LinearLayout(activity);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setPadding(dp(activity, 10), 0, dp(activity, 10), dp(activity, 8));
        sheet.setBackground(shape(activity, SHEET, 16));
        // Share the camera window: a focusable popup suspends the camera's brightness boost.
        FrameLayout overlay = new FrameLayout(activity);
        overlay.setOnClickListener(v -> close());
        sheet.setClickable(true);
        FrameLayout.LayoutParams position = new FrameLayout.LayoutParams(width,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        sheet.setTranslationX((safe.left - safe.right) / 2f);
        position.bottomMargin = safe.bottom + dp(activity, 6);
        overlay.addView(sheet, position);
        LinearLayout header = new LinearLayout(activity);
        sheet.addView(header);
        TextView title = text(activity, "徕卡经典风格", 16);
        title.setPadding(dp(activity, 6), 0, 0, 0);
        title.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        header.addView(title, new LinearLayout.LayoutParams(0, dp(activity, 44), 1));
        LinearLayout switches = new LinearLayout(activity);
        TextView classic = text(activity, "", 13);
        classic.setBackground(button(activity, CHIP));
        LinearLayout.LayoutParams first = new LinearLayout.LayoutParams(0, dp(activity, 40), 1);
        first.setMargins(dp(activity, 2), dp(activity, 2), dp(activity, 4), dp(activity, 2));
        switches.addView(classic, first);
        TextView vignette = text(activity, "", 13);
        vignette.setBackground(button(activity, CHIP));
        vignette.setPadding(dp(activity, 8), 0, dp(activity, 8), 0);
        Runnable refreshSwitch = () -> {
            String state = NewClassicSettings.state();
            boolean classicEnabled = "1".equals(state);
            classic.setText("manual-off".equals(state) ? "新经典：WebUI 已停用" :
                    "新经典：" + (NewClassicSettings.available(state) ? (classicEnabled ? "开启" : "关闭") : "暂不可用"));
            classic.setContentDescription("manual-off".equals(state) ? "新徕卡经典已在 WebUI 挂载管理中停用" : classic.getText());
            classic.setSelected(classicEnabled);
            classic.setTextColor(classicEnabled ? ACCENT : Color.WHITE);
            classic.setEnabled(NewClassicSettings.available(state));
            classic.setAlpha(classic.isEnabled() ? 1f : 0.5f);
            AuthVignette239Hooks.MasterControl master = AuthVignette239Hooks.masterControl;
            boolean enabled = master != null && master.enabled();
            boolean available = master != null && master.available();
            vignette.setText("暗角自定义：" + (enabled ? "开启" : "关闭"));
            vignette.setTextColor(enabled ? ACCENT : Color.WHITE);
            vignette.setEnabled(available);
            vignette.setAlpha(available ? 1f : 0.5f);
        };
        classic.setOnClickListener(v -> NewClassicSettings.request(activity.getApplicationContext(), !"1".equals(NewClassicSettings.state()), refreshSwitch));
        vignette.setOnClickListener(v -> {
            AuthVignette239Hooks.MasterControl master = AuthVignette239Hooks.masterControl;
            if (master != null && master.available()) master.setEnabled(!master.enabled());
        });
        LinearLayout.LayoutParams second = new LinearLayout.LayoutParams(0, dp(activity, 40), 1);
        second.setMargins(dp(activity, 4), dp(activity, 2), dp(activity, 2), dp(activity, 2));
        switches.addView(vignette, second);
        sheet.addView(switches);
        AuthVignette239Hooks.quickPanelRefresh = refreshSwitch;
        refreshSwitch.run();
        overlay.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View view) {}
            @Override public void onViewDetachedFromWindow(View view) {
                if (openPanel == overlay) openPanel = null;
                if (AuthVignette239Hooks.quickPanelRefresh == refreshSwitch)
                    AuthVignette239Hooks.quickPanelRefresh = null;
            }
        });
        TextView done = text(activity, "完成", 14);
        done.setTextColor(ACCENT);
        done.setBackground(button(activity, SHEET));
        done.setOnClickListener(v -> close());
        header.addView(done, dp(activity, 54), dp(activity, 44));

        TextView[] chips = new TextView[labels.length];
        int selected = ClassicCatalog239.index(current);
        for (int start = 0; start < labels.length; start += columns) {
            LinearLayout row = new LinearLayout(activity);
            sheet.addView(row);
            for (int i = start; i < start + columns; i++) {
                LinearLayout.LayoutParams cell = new LinearLayout.LayoutParams(0, dp(activity, 44), 1);
                int gap = dp(activity, 2);
                cell.setMargins(gap, gap, gap, gap);
                if (i >= labels.length) {
                    row.addView(new View(activity), cell);
                    continue;
                }
                int index = i;
                TextView chip = text(activity, labels[i], 14);
                chips[i] = chip;
                mark(activity, chip, i == selected);
                chip.setOnClickListener(v -> {
                    if (select.test(ClassicCatalog239.IDS[index])) {
                        for (int j = 0; j < chips.length; j++) mark(activity, chips[j], j == index);
                    }
                });
                row.addView(chip, cell);
            }
        }
        // Match the top of the visible OEM lens strip while leaving the preview above it clear.
        int zoomId = activity.getResources().getIdentifier("zoom_ratio_toggle_button", "id", activity.getPackageName());
        View zoom = zoomId == 0 ? null : root.findViewById(zoomId);
        if (!landscape && zoom != null && zoom.isShown() && zoom.getHeight() > 0) {
            int[] rootPoint = new int[2], zoomPoint = new int[2];
            root.getLocationInWindow(rootPoint);
            zoom.getLocationInWindow(zoomPoint);
            int targetHeight = root.getHeight() - position.bottomMargin - (zoomPoint[1] - rootPoint[1]);
            sheet.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            if (targetHeight > sheet.getMeasuredHeight() && targetHeight < root.getHeight() / 2) {
                int extra = targetHeight - sheet.getMeasuredHeight();
                int rows = (labels.length + columns - 1) / columns;
                for (int i = 0; i < rows; i++) {
                    LinearLayout row = (LinearLayout) sheet.getChildAt(i + 2);
                    for (int j = 0; j < row.getChildCount(); j++) {
                        View cell = row.getChildAt(j);
                        ViewGroup.LayoutParams cellSize = cell.getLayoutParams();
                        cellSize.height += extra / rows + (i < extra % rows ? 1 : 0);
                        cell.setLayoutParams(cellSize);
                    }
                }
            }
        }
        openPanel = overlay;
        root.addView(overlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private static TextView text(Context context, String label, int sp) {
        TextView view = new TextView(context);
        view.setText(label);
        view.setTextSize(sp);
        view.setGravity(Gravity.CENTER);
        view.setTextColor(Color.WHITE);
        return view;
    }

    private static void mark(Context context, TextView chip, boolean selected) {
        chip.setSelected(selected);
        chip.setBackground(button(context, selected ? ACCENT : CHIP));
        chip.setTextColor(selected ? Color.BLACK : Color.WHITE);
        chip.setTypeface(Typeface.DEFAULT, selected ? Typeface.BOLD : Typeface.NORMAL);
    }

    private static RippleDrawable button(Context context, int color) {
        return new RippleDrawable(ColorStateList.valueOf(0x33777777), shape(context, color, 11), null);
    }

    private static GradientDrawable shape(Context context, int color, int radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(context, radius));
        return drawable;
    }

    private static int dp(Context context, int value) {
        return Math.round(context.getResources().getDisplayMetrics().density * value);
    }
}
