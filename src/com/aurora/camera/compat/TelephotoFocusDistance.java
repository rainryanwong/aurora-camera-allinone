package com.aurora.camera.compat;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Matrix;
import android.graphics.RectF;
import android.graphics.Rect;
import android.hardware.camera2.CaptureResult;
import android.util.TypedValue;
import android.view.View;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.view.HapticFeedbackConstants;
import android.widget.FrameLayout;
import com.aurora.camera.diagnostics.HookDiagnostics;
import com.aurora.camera.diagnostics.ObservedHook;
import de.robv.android.xposed.XposedHelpers;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Locale;

final class TelephotoFocusDistance implements HookPlan {
    private static final String KEY = "aurora_focus_distance_75mm";
    private static final String ANCHOR = "pref_camera_near_range_fallback_key";
    private static final String OVERLAY = "aurora.focus-distance-75mm";
    private static final String HAS_READING = OVERLAY + ".reading";
    private static final int MASTER_LIVE = 231;
    private static final int SAT_TELE = 3;
    private static final int SAT_ULTRA_TELE = 4;
    private static final int TELE_LIMIT_CM = 10;
    private static final int ULTRA_TELE_LIMIT_CM = 30;

    private final Options229 options;
    private final Class<?> photoModule;
    private final Method settings, layout, preview, inactive, activity, alive, mode, cameraId;
    private final Method moduleState, previewRect, appState, cameras, teleId, ultraTeleId, satMaster;
    private final Field orientation;

    TelephotoFocusDistance(Host host) throws ReflectiveOperationException {
        options = new Options229(host);
        photoModule = host.type("com.android.camera.module.Camera2Module");
        Class<?> module = photoModule.getMethod("onPreviewMetaDataUpdate", CaptureResult.class).getDeclaringClass();
        settings = host.method("com.android.camera.fragment.settings.common.AutoFallbackFragment",
                "registerPreferenceListener");
        layout = host.method(BuildInfo.PREVIEW_LAYOUT_OWNER, BuildInfo.PREVIEW_LAYOUT_METHOD);
        preview = host.method(module, "onPreviewMetaDataUpdate", CaptureResult.class);
        inactive = host.method(module, "onInactive");
        activity = host.method(module, "getActivity");
        alive = host.method(module, "isDeviceAndModuleAlive");
        mode = host.method(module, "getModuleIndex");
        cameraId = host.method(module, "getActualCameraId");
        moduleState = host.method(module, "getModuleState");
        previewRect = host.method(moduleState.getReturnType(), "v");
        appState = host.method(module, "getAppStateMgr");
        orientation = host.field("k6.a", "b");
        cameras = host.method(BuildInfo.LENS_PROVIDER_OWNER, BuildInfo.LENS_PROVIDER_METHOD);
        teleId = host.method(BuildInfo.LENS_PROVIDER_OWNER, "q");
        ultraTeleId = host.method(BuildInfo.LONG_TELE_OWNER, BuildInfo.LONG_TELE_METHOD);
        satMaster = host.method(BuildInfo.SAT_MASTER_OWNER, BuildInfo.SAT_MASTER_METHOD, CaptureResult.class);
    }

    @Override public String id() { return "focus-distance-75mm"; }

    @Override public void install() {
        HookDiagnostics.hookMethod(settings, new StrictHook() {
            @Override protected void after(MethodHookParam param) {
                if (param.hasThrowable()) return;
                Object fragment = param.thisObject;
                Object group = XposedHelpers.getObjectField(fragment, "mPreferenceGroup");
                String anchor = XposedHelpers.callMethod(group, "k0", ANCHOR) == null ? null : ANCHOR;
                options.addSwitch(fragment, KEY, "中长焦镜头对焦距离",
                        "普通拍照时显示中长焦镜头的对焦距离。长按距离标签可拖动，松手后记住位置。", anchor, null);
            }
        });
        HookDiagnostics.hookMethod(layout, new ObservedHook() {
            @Override protected void runAfter(MethodHookParam param) {
                if (param.hasThrowable()) return;
                Activity camera = (Activity) param.thisObject;
                FrameLayout surface = camera.findViewById(camera.getResources().getIdentifier("preview_surface_layout", "id", camera.getPackageName()));
                DistanceView previous = (DistanceView) XposedHelpers.getAdditionalInstanceField(camera, OVERLAY);
                if (previous != null && previous.getParent() == surface) return;
                DistanceView view = new DistanceView(camera);
                surface.addView(view, new FrameLayout.LayoutParams(-1, -1));
                XposedHelpers.setAdditionalInstanceField(camera, OVERLAY, view);
            }
        });
        HookDiagnostics.hookMethod(preview, new ObservedHook() {
            @Override protected void runAfter(MethodHookParam param) throws ReflectiveOperationException {
                CaptureResult result = (CaptureResult) param.args[0];
                Object module = param.thisObject;
                if (param.hasThrowable() || result == null || result.getFrameNumber() % 3 != 0
                        || !photoModule.isInstance(module) || (int) mode.invoke(module) == MASTER_LIVE) return;
                DistanceView view = overlay(module);
                if (view == null) return;
                synchronized (view) {
                    if (!view.enabled()) {
                        view.clear(module);
                        return;
                    }
                    if (!(boolean) alive.invoke(module)) return;
                    int nearLimit = nearLimitCm(module, result);
                    Float diopters = nearLimit == 0 ? null : result.get(CaptureResult.LENS_FOCUS_DISTANCE);
                    if (diopters == null || !Float.isFinite(diopters) || diopters < 0f) {
                        view.clear(module);
                        return;
                    }
                    Rect rect = (Rect) previewRect.invoke(moduleState.invoke(module));
                    if (rect == null || rect.isEmpty()) {
                        view.clear(module);
                        return;
                    }
                    int degrees = orientation.getInt(appState.invoke(module));
                    double cm = diopters == 0f ? Double.POSITIVE_INFINITY : 100.0 / diopters;
                    view.show(module, rect, degrees, cm, cm < nearLimit);
                    param.setObjectExtra(HAS_READING, Boolean.TRUE);
                }
            }

            @Override protected boolean countsAsRun(MethodHookParam param) {
                return Boolean.TRUE.equals(param.getObjectExtra(HAS_READING));
            }
        });
        HookDiagnostics.hookMethod(inactive, new ObservedHook() {
            @Override protected void runAfter(MethodHookParam param) throws ReflectiveOperationException {
                if (!photoModule.isInstance(param.thisObject)) return;
                DistanceView view = overlay(param.thisObject);
                if (view != null && view.clear(param.thisObject)) {
                    param.setObjectExtra(HAS_READING, Boolean.TRUE);
                }
            }

            @Override protected boolean countsAsRun(MethodHookParam param) {
                return Boolean.TRUE.equals(param.getObjectExtra(HAS_READING));
            }
        });
    }

    private DistanceView overlay(Object module) throws ReflectiveOperationException {
        Object camera = activity.invoke(module);
        return camera == null ? null : (DistanceView) XposedHelpers.getAdditionalInstanceField(camera, OVERLAY);
    }

    private int nearLimitCm(Object module, CaptureResult result) throws ReflectiveOperationException {
        Object cameraRegistry = cameras.invoke(null);
        int tele = (int) teleId.invoke(cameraRegistry);
        int ultraTele = (int) ultraTeleId.invoke(cameraRegistry);
        String active = result.get(CaptureResult.LOGICAL_MULTI_CAMERA_ACTIVE_PHYSICAL_ID);
        if (active != null) {
            if (tele >= 0 && active.equals(Integer.toString(tele))) return TELE_LIMIT_CM;
            if (ultraTele >= 0 && active.equals(Integer.toString(ultraTele))) return ULTRA_TELE_LIMIT_CM;
            return 0;
        }
        int camera = (int) cameraId.invoke(module);
        if (tele >= 0 && camera == tele) return TELE_LIMIT_CM;
        if (ultraTele >= 0 && camera == ultraTele) return ULTRA_TELE_LIMIT_CM;
        int role = (int) satMaster.invoke(null, result);
        if (role == SAT_TELE) return TELE_LIMIT_CM;
        if (role == SAT_ULTRA_TELE) return ULTRA_TELE_LIMIT_CM;
        return 0;
    }

    private static final class DistanceView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint background = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final SharedPreferences preferences;
        private final float inset;
        private final float padX, padY;
        private final int nearColor;
        private volatile Reading reading;
        private final RectF pill = new RectF();
        private final Rect drawnRect = new Rect();
        private final Matrix touchRotation = new Matrix();
        private final float[] point = new float[2];
        private static final String X = "aurora_focus_distance_x", Y = "aurora_focus_distance_y";
        private int degrees, slop;
        private float positionX, positionY, downX, downY, gripX, gripY, spanX, spanY, minX, minY;
        private boolean tracking, dragging, moved;
        private final Runnable startDrag = () -> {
            if (!tracking || reading == null || !enabled()) return;
            dragging = true;
            performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        };

        DistanceView(Context context) {
            super(context);
            preferences = context.getSharedPreferences(Options229.PREFERENCES, Context.MODE_PRIVATE);
            float density = getResources().getDisplayMetrics().density;
            positionX = preferences.getFloat(X, -1f);
            positionY = preferences.getFloat(Y, -1f);
            slop = ViewConfiguration.get(context).getScaledTouchSlop();
            inset = 12 * density;
            padX = 10 * density;
            padY = 4 * density;
            background.setColor(context.getColor(context.getResources().getIdentifier("zoom_ratio_toggle_view_bg_color", "color", context.getPackageName())));
            nearColor = context.getColor(context.getResources().getIdentifier("leica_red", "color", context.getPackageName()));
            paint.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP,
                    13, getResources().getDisplayMetrics()));
            paint.setShadowLayer(inset / 4, 0, 1, Color.BLACK);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        boolean enabled() { return preferences.getBoolean(KEY, false); }

        void show(Object module, Rect rect, int degrees, double cm, boolean near) {
            Reading current = reading;
            if (current != null && current.module == module && current.degrees == degrees
                    && current.cm == cm && current.near == near && current.rect.equals(rect)) return;
            reading = new Reading(module, new Rect(rect), degrees, cm, near);
            postInvalidateOnAnimation();
        }

        synchronized boolean clear(Object module) {
            Reading current = reading;
            if (current == null || current.module != module) return false;
            reading = null;
            postInvalidateOnAnimation();
            return true;
        }

        @Override protected void onDraw(Canvas canvas) {
            Reading current = reading;
            if (current == null || !enabled()) {
                pill.setEmpty();
                cancelDrag();
                return;
            }
            if (!drawnRect.equals(current.rect) || degrees != current.degrees) {
                cancelDrag();
                drawnRect.set(current.rect);
                degrees = current.degrees;
                touchRotation.setRotate(degrees);
            }
            Rect rect = current.rect;
            boolean landscape = current.degrees % 180 != 0;
            float width = landscape ? rect.height() : rect.width();
            float height = landscape ? rect.width() : rect.height();
            String value = Double.isInfinite(current.cm) ? "∞" : String.format(Locale.ROOT, "%.1f", current.cm);
            String label = "对焦距离（cm）：" + value;
            float pillWidth = paint.measureText(label) + 2 * padX;
            float pillHeight = paint.descent() - paint.ascent() + 2 * padY;
            minX = -width / 2 + inset;
            minY = -height / 2 + inset;
            spanX = Math.max(0, width - pillWidth - 2 * inset);
            spanY = Math.max(0, height - pillHeight - 2 * inset);
            float left = minX + spanX * (positionX < 0 ? (landscape ? 0 : 1) : positionX);
            float top = minY + spanY * (positionY < 0 ? 0 : positionY);
            pill.set(left, top, left + pillWidth, top + pillHeight);
            float radius = pillHeight / 2;
            canvas.save();
            canvas.clipRect(rect);
            canvas.translate(rect.exactCenterX(), rect.exactCenterY());
            canvas.rotate(-current.degrees);
            canvas.drawRoundRect(left, top, left + pillWidth, top + pillHeight, radius, radius, background);
            paint.setColor(current.near ? nearColor : Color.WHITE);
            canvas.drawText(label, left + padX, top + padY - paint.ascent(), paint);
            canvas.restore();
        }

        @Override public boolean onTouchEvent(MotionEvent event) {
            point[0] = event.getX() - drawnRect.exactCenterX();
            point[1] = event.getY() - drawnRect.exactCenterY();
            touchRotation.mapPoints(point);
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    if (reading == null || !enabled() || !pill.contains(point[0], point[1])) return false;
                    downX = point[0];
                    downY = point[1];
                    gripX = downX - pill.left;
                    gripY = downY - pill.top;
                    tracking = true;
                    postDelayed(startDrag, ViewConfiguration.getLongPressTimeout());
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (!tracking) return false;
                    if (dragging) {
                        moveToPointer();
                        moved = true;
                        invalidate();
                    } else if (Math.hypot(point[0] - downX, point[1] - downY) > slop) {
                        removeCallbacks(startDrag);
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                    if (!tracking) return false;
                    if (dragging && moved && reading != null && enabled()) {
                        moveToPointer();
                        preferences.edit().putFloat(X, positionX).putFloat(Y, positionY).apply();
                        moved = false;
                    }
                    cancelDrag();
                    return true;
                case MotionEvent.ACTION_CANCEL:
                case MotionEvent.ACTION_POINTER_DOWN:
                    cancelDrag();
                    return true;
                default:
                    return tracking;
            }
        }

        private void moveToPointer() {
            positionX = spanX == 0 ? 0 : Math.max(0, Math.min(1, (point[0] - gripX - minX) / spanX));
            positionY = spanY == 0 ? 0 : Math.max(0, Math.min(1, (point[1] - gripY - minY) / spanY));
        }

        private void cancelDrag() {
            if (!tracking) return;
            removeCallbacks(startDrag);
            tracking = false;
            dragging = false;
            if (moved) {
                positionX = preferences.getFloat(X, -1f);
                positionY = preferences.getFloat(Y, -1f);
                moved = false;
                invalidate();
            }
        }

        @Override protected void onDetachedFromWindow() {
            cancelDrag();
            super.onDetachedFromWindow();
        }
    }

    private static final class Reading {
        final Object module;
        final Rect rect;
        final int degrees;
        final double cm;
        final boolean near;

        Reading(Object module, Rect rect, int degrees, double cm, boolean near) {
            this.module = module;
            this.rect = rect;
            this.degrees = degrees;
            this.cm = cm;
            this.near = near;
        }
    }
}
