package com.aurora.camera.compat;

import android.graphics.Matrix;
import android.graphics.Rect;
import android.hardware.camera2.CaptureResult;
import android.hardware.camera2.params.Face;
import android.hardware.camera2.params.MeteringRectangle;
import android.util.Log;
import android.view.View;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.concurrent.atomic.AtomicBoolean;

/** Feeds the retained 2230 grid view while the native grip lock is held. */
final class GripFocusGrid {
    private static final CaptureResult.Key<int[]> MULTI_ROI =
            new CaptureResult.Key<>("com.xiaomi.AFPdGridResults.ResultMultipleROI", int[].class);
    private final Method useGrid, capabilities, activeArray, orientation, cameraId, sensorMap, previewMap, cropZoom;
    private final Field grid, region, sensorMatrix, viewMatrix, skip;
    private volatile Press press;

    GripFocusGrid(Host h, Class<?> module) throws ReflectiveOperationException {
        useGrid = h.method(module, "needShowAfGridView", boolean.class);
        capabilities = h.method(module, "getCameraCapabilities");
        activeArray = h.method("l9.h", "d", capabilities.getReturnType());
        orientation = h.method(module, "getCameraDisplayOrientation");
        cameraId = h.method(module, "getActualCameraId");
        cropZoom = h.method("Gp.j", "U0", Rect.class, Rect.class);
        sensorMap = h.method("Gp.j", "S0", Matrix.class, Rect.class, float.class);
        previewMap = h.method("sm.b", "e", Matrix.class, boolean.class, boolean.class,
                int.class, int.class, int.class, int.class, int.class, int.class, int.class);
        grid = h.field("com.android.camera.fragment.q0", "o");
        Class<?> view = grid.getType();
        region = h.field(view, "g");
        skip = h.field(view, "f");
        sensorMatrix = h.field(view, "j");
        viewMatrix = h.field(view, "i");
    }

    void begin(Object module, Object ui) throws ReflectiveOperationException {
        Press previous = press;
        if (previous != null) end(previous.module);
        if (!grid.getDeclaringClass().isInstance(ui)) return;
        View view = (View) grid.get(ui);
        Rect sensor = (Rect) activeArray.invoke(null, capabilities.invoke(module));
        if (view != null && sensor != null && !sensor.isEmpty()) press = new Press(module, view, sensor);
    }

    void end(Object module) {
        Press p = press;
        if (p == null || p.module != module) return;
        press = null;
        Runnable clear = () -> {
            Press current = press;
            if (current != null && current.view == p.view) return;
            p.view.removeCallbacks(p);
            try {
                region.set(p.view, null);
                p.view.setVisibility(p.originalVisibility);
                p.view.invalidate();
            } catch (IllegalAccessException e) { Log.e("AuroraN1G", "Clear grip region", e); }
        };
        if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) clear.run();
        else p.view.post(clear);
    }

    void preview(Object owner, CaptureResult result) {
        Press p = press;
        if (p == null || p.module != owner || result == null) return;
        p.latest = result;
        if (p.queued.compareAndSet(false, true)) p.view.postOnAnimation(p);
    }

    private final class Press implements Runnable {
        final Object module;
        final View view;
        final Rect sensor;
        final int originalVisibility;
        Rect lastCrop;
        int lastWidth, lastHeight, lastAngle;
        final AtomicBoolean queued = new AtomicBoolean();
        volatile CaptureResult latest;

        Press(Object module, View view, Rect sensor) {
            this.module = module;
            this.view = view;
            this.sensor = sensor;
            originalVisibility = view.getVisibility();
        }

        @Override public void run() {
            queued.set(false);
            if (press != this || !view.isAttachedToWindow()) return;
            CaptureResult r = latest;
            try {
                Face[] faces = r.get(CaptureResult.STATISTICS_FACES);
                Rect box = null;
                if ((Boolean) useGrid.invoke(module, faces != null && faces.length > 0)) {
                    int[] area = r.get(MULTI_ROI);
                    if (area != null && area.length >= 4 && area[0] != 0 && area[1] != 0
                            && area[2] > 0 && area[3] > 0)
                        box = new Rect(area[0], area[1], area[0] + area[2], area[1] + area[3]);
                } else {
                    MeteringRectangle[] areas = r.get(CaptureResult.CONTROL_AF_REGIONS);
                    if (areas != null && areas.length > 0) box = areas[0].getRect();
                }
                if (box == null || box.isEmpty()) {
                    if (region.get(view) != null) { region.set(view, null); view.invalidate(); }
                    return;
                }
                view.setVisibility(View.VISIBLE);
                int w = view.getWidth(), h = view.getHeight();
                if (w == 0 || h == 0) return;
                Rect crop = r.get(CaptureResult.SCALER_CROP_REGION);
                int angle = (Integer) orientation.invoke(module);
                if (box.equals(region.get(view)) && java.util.Objects.equals(crop, lastCrop)
                        && lastWidth == w && lastHeight == h && lastAngle == angle && !skip.getBoolean(view)) return;
                lastCrop = crop;
                lastWidth = w;
                lastHeight = h;
                lastAngle = angle;
                float zoom = crop == null || crop.isEmpty() ? 1f : (Float) cropZoom.invoke(null, sensor, crop);
                Matrix s = (Matrix) sensorMatrix.get(view), v = (Matrix) viewMatrix.get(view);
                s.reset();
                v.reset();
                sensorMap.invoke(null, s, sensor, zoom);
                previewMap.invoke(null, v, (Integer) cameraId.invoke(module) == 1, false,
                        angle, w, h, w / 2, h / 2, sensor.width(), sensor.height());
                region.set(view, box);
                skip.setBoolean(view, false);
                view.invalidate();
            } catch (ReflectiveOperationException | IllegalArgumentException e) {
                Log.e("AuroraN1G", "Show grip region", e);
                end(module);
            }
        }
    }
}
