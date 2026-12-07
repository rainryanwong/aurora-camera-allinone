package com.aurora.camera.compat;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.widget.ImageView;
import com.aurora.camera.diagnostics.HookDiagnostics;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.WeakHashMap;

/** Show the preview aperture inside the existing stock AUTO top-bar button. */
final class AutoApertureLabel {
    private final Method bindTop, bindRecycler;
    private final Field topView, recyclerView, icon, disabled;
    private final WeakHashMap<ImageView, CharSequence> originalStates = new WeakHashMap<>();
    private int autoIcon;
    private String fNumber;
    private final HashMap<String, Drawable> artwork = new HashMap<>();
    private String paintedNumber;
    private Bitmap paintedIcon;

    AutoApertureLabel(Host host) throws ReflectiveOperationException {
        Class<?> item = host.type("b5.j");
        bindTop = host.method("ba.f", "g", item);
        topView = host.field("com.android.camera2.compat.theme.custom.mm.top.topbarview.TopBarView$l", "d");
        bindRecycler = host.method("Z9.j", "c", item);
        recyclerView = host.field("androidx.recyclerview.widget.RecyclerView$C", "itemView");
        icon = host.field(item, "a");
        disabled = host.field(item, "k");
    }

    void setValue(float aperture) {
        if (!Float.isFinite(aperture) || aperture <= 0) {
            fNumber = null;
            return;
        }
        fNumber = "F" + Float.toString(Math.round(aperture * 100f) / 100f);
    }

    void install() {
        install(bindTop, topView);
        install(bindRecycler, recyclerView);
    }

    private void install(Method binding, Field viewField) {
        HookDiagnostics.hookMethod(binding, new StrictHook() {
            @Override protected void after(MethodHookParam p) throws Throwable {
                if (p.hasThrowable()) return;
                Object view = viewField.get(p.thisObject);
                if (view instanceof ImageView) bind((ImageView)view, p.args[0]);
            }
        });
    }

    private void bind(ImageView view, Object item) throws IllegalAccessException {
        if (autoIcon == 0) {
            autoIcon = view.getResources().getIdentifier("ic_config_aperture_auto", "drawable",
                    view.getContext().getPackageName());
        }
        boolean show = fNumber != null && item != null && autoIcon != 0
                && icon.getInt(item) == autoIcon && !disabled.getBoolean(item);
        if (!show) {
            // The stock holder has already rebound its drawable, including on recycle.
            if (originalStates.containsKey(view)) view.setStateDescription(originalStates.remove(view));
            return;
        }
        Drawable stock = view.getDrawable();
        if (stock == null) return;
        int size = stock.getIntrinsicWidth();
        if (size <= 0) return;
        if (!fNumber.equals(paintedNumber) || paintedIcon.getWidth() != size) {
            paintedIcon = compose(view.getContext(), fNumber, size);
            paintedNumber = fNumber;
        }
        view.setImageDrawable(new BitmapDrawable(view.getResources(), paintedIcon));
        if (!originalStates.containsKey(view)) originalStates.put(view, view.getStateDescription());
        // Preserve the localized content description and click action belonging to the stock holder.
        view.setStateDescription("AUTO " + fNumber);
    }

    // Coordinates refer to the original 2230 camera artwork's 40 by 40 viewport.
    // Compose at the stock drawable density once per changed value, keeping the glyph proportions.
    private static final class Glyph {
        final String source;
        final float left, width;

        Glyph(String source, float left, float width) {
            this.source = source;
            this.left = left;
            this.width = width;
        }
    }

    private static final String F20 = "ic_config_aperture_v2_f20";
    private static final String F163 = "ic_config_aperture_v2_f163";
    private static final Glyph[] DIGITS = {
            new Glyph(F20, 26, 8), new Glyph(F163, 10.47f, 6),
            new Glyph(F20, 14, 8), new Glyph(F163, 29.47f, 8.06f),
            new Glyph("ic_config_aperture_v2_f40", 14, 8),
            new Glyph("ic_config_aperture_v2_f25", 26, 8),
            new Glyph(F163, 20.47f, 8), new Glyph(null, 0, 8),
            new Glyph("ic_config_aperture_v2_f28", 26, 8),
            new Glyph("ic_config_aperture_f19", 25, 8)
    };
    private static final Glyph F = new Glyph(F20, 6, 7);
    private static final Glyph DOT = new Glyph(F20, 23, 2);
    private static final Glyph AUTO = new Glyph("ic_top_config_hdr_auto", 34, 5.67f);

    private Bitmap compose(Context context, String number, int size) {
        Glyph[] glyphs = new Glyph[number.length() + 1];
        float span = 0;
        for (int i = 0; i < number.length(); i++) {
            char ch = number.charAt(i);
            glyphs[i] = ch == 'F' ? F : ch == '.' ? DOT : DIGITS[ch - '0'];
            span += glyphs[i].width + 1;
        }
        glyphs[number.length()] = AUTO;
        span += AUTO.width;

        Bitmap icon = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        icon.setDensity(context.getResources().getDisplayMetrics().densityDpi);
        Canvas canvas = new Canvas(icon);
        float scale = Math.min(1f, 39f / span);
        canvas.scale(size / 40f, size / 40f);
        canvas.translate((40f - span * scale) / 2f, 20f * (1f - scale));
        canvas.scale(scale, scale);
        for (Glyph glyph : glyphs) {
            if (glyph.source == null) drawSeven(canvas);
            else {
                Drawable vector = artwork.get(glyph.source);
                if (vector == null) {
                    int id = context.getResources().getIdentifier(glyph.source, "drawable", context.getPackageName());
                    vector = context.getDrawable(id).mutate();
                    vector.setBounds(0, 0, 40, 40);
                    artwork.put(glyph.source, vector);
                }
                canvas.save();
                // The stock HDR subscript begins at y=19.79. Crop out the neighbouring R.
                if (glyph == AUTO) canvas.clipRect(0, 19.7f, glyph.width + 0.25f, 26.25f);
                else canvas.clipRect(-0.35f, 12.5f, glyph.width + 0.35f, 27.5f);
                canvas.translate(-glyph.left, 0);
                vector.draw(canvas);
                canvas.restore();
            }
            canvas.translate(glyph.width + 1, 0);
        }
        return icon;
    }

    // 2230's top-bar f-number vectors contain every digit except 7. Match their 14-unit
    // cap height, 1.52-unit horizontal stroke and flat stroke ends for intermediate values.
    private static void drawSeven(Canvas canvas) {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(Color.WHITE);
        Path path = new Path();
        path.moveTo(0, 13);
        path.lineTo(8, 13);
        path.lineTo(8, 14.52f);
        path.lineTo(3.4f, 27);
        path.lineTo(1.6f, 27);
        path.lineTo(6.24f, 14.52f);
        path.lineTo(0, 14.52f);
        path.close();
        canvas.drawPath(path, paint);
    }
}
