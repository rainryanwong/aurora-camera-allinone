package com.aurora.camera.compat;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.ColorSpace;
import android.graphics.Paint;
import android.graphics.Rect;
import java.io.ByteArrayOutputStream;

/** Gain samples are code values. No display tone map, density scaling or SDR bitmap is involved. */
final class ClassicFrameBitmap {
    static byte[] encode(byte[] data, int outerAt, int outerSize, int innerAt, int innerSize,
                         int x, int y, int width, int height, float scale) {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inScaled = false;
        options.inPreferredConfig = Bitmap.Config.ARGB_8888;
        options.inPreferredColorSpace = ColorSpace.get(ColorSpace.Named.SRGB);
        options.inMutable = true;
        Bitmap outer = BitmapFactory.decodeByteArray(data, outerAt, outerSize, options);
        if (outer == null) throw new IllegalArgumentException("Invalid frame gain JPEG");
        try {
            options.inMutable = false;
            Bitmap inner = BitmapFactory.decodeByteArray(data, innerAt, innerSize, options);
            if (inner == null) throw new IllegalArgumentException("Invalid original gain JPEG");
            try {
                if (width != inner.getWidth() || height != inner.getHeight() ||
                        x > outer.getWidth()-width || y > outer.getHeight()-height) return null;
                outer.setDensity(Bitmap.DENSITY_NONE);
                inner.setDensity(Bitmap.DENSITY_NONE);
                Canvas canvas = new Canvas(outer);
                Paint paint = new Paint(0);
                if (scale != 1f) {
                    ColorMatrix transfer = new ColorMatrix();
                    transfer.setScale(scale, scale, scale, 1f);
                    paint.setColorFilter(new ColorMatrixColorFilter(transfer));
                    // Read only the border strips. Avoid drawing a bitmap into itself.
                    int right = outer.getWidth(), bottom = outer.getHeight();
                    border(canvas, outer, paint, 0, 0, right, y);
                    border(canvas, outer, paint, 0, y + height, right, bottom);
                    border(canvas, outer, paint, 0, y, x, y + height);
                    border(canvas, outer, paint, x + width, y, right, y + height);
                    paint.setColorFilter(null);
                }
                Rect dest = new Rect(x, y, x + width, y + height);
                canvas.drawBitmap(inner, null, dest, paint);
                ByteArrayOutputStream output = new ByteArrayOutputStream(innerSize);
                if (!outer.compress(Bitmap.CompressFormat.JPEG, 100, output))
                    throw new IllegalStateException("Failed to encode frame gain JPEG");
                return output.toByteArray();
            } finally { inner.recycle(); }
        } finally { outer.recycle(); }
    }

    private static void border(Canvas canvas, Bitmap base, Paint paint, int l, int t, int r, int b) {
        if (l == r || t == b) return;
        Bitmap strip = Bitmap.createBitmap(base, l, t, r-l, b-t);
        try {
            canvas.drawBitmap(strip, null, new Rect(l, t, r, b), paint);
        } finally { strip.recycle(); }
    }
}
