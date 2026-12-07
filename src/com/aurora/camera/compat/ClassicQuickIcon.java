package com.aurora.camera.compat;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.widget.ImageView;

/** Two-line mark for the recipe picker, kept distinct from the camera's LEICA switch. */
final class ClassicQuickIcon extends Drawable {
    private static final Typeface BADGE_TYPE = Typeface.create("sans-serif", Typeface.BOLD);
    private static final Typeface STYLE_TYPE = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    private final boolean active;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final int size;
    private int opacity = 255;

    static void bind(ImageView view, boolean active) {
        Drawable original = view.getDrawable();
        if (original instanceof ClassicQuickIcon && ((ClassicQuickIcon)original).active == active) return;
        int size = original != null && original.getIntrinsicWidth() > 0
                ? original.getIntrinsicWidth() : Math.round(40 * view.getResources().getDisplayMetrics().density);
        view.setImageDrawable(new ClassicQuickIcon(size, active));
    }

    private ClassicQuickIcon(int size, boolean active) {
        this.size = size;
        this.active = active;
        paint.setTextAlign(Paint.Align.CENTER);
    }

    @Override public void draw(Canvas canvas) {
        Rect bounds = getBounds();
        if (bounds.isEmpty()) return;
        int state = canvas.save();
        float scale = Math.min(bounds.width(), bounds.height()) / 40f;
        canvas.translate(bounds.exactCenterX() - 20 * scale, bounds.exactCenterY() - 20 * scale);
        canvas.scale(scale, scale);
        color(active ? 0xffcb1425 : 0xff555555);
        canvas.drawRoundRect(5.5f, 7, 34.5f, 19, 2, 2, paint);
        color(Color.WHITE);
        paint.setTypeface(BADGE_TYPE);
        paint.setTextSize(8.6f);
        canvas.drawText("AUTH", 20, 16.1f, paint);

        color(active ? Color.WHITE : 0xffababab);
        paint.setTypeface(STYLE_TYPE);
        paint.setTextSize(11.5f);
        canvas.drawText("STYLE", 20, 34.6f, paint);
        canvas.restoreToCount(state);
    }

    private void color(int color) { paint.setColor(color); paint.setAlpha(opacity); }

    @Override public int getIntrinsicWidth() { return size; }
    @Override public int getIntrinsicHeight() { return size; }
    @Override public void setAlpha(int alpha) { opacity = alpha; invalidateSelf(); }
    // The picker uses its own active/disabled palette; leave the host ImageView's tint intact.
    @Override public void setColorFilter(ColorFilter filter) {}
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
