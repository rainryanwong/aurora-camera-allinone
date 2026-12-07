package com.aurora.camera.livemotion;

import com.aurora.camera.diagnostics.ObservedHook;

import com.aurora.camera.diagnostics.HookDiagnostics;

import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CaptureResult;
import android.os.Handler;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.function.IntFunction;

/** Joins real final-JPEG handoff and video-save success for the same capture. */
final class CaptureCompletion {
    private final Method snapshot, deliverJpeg, videoSaved, cancelled, failed, jpegReady, type;
    private final Field callbackOwner, imageCallback, currentTask, allImages, handler;
    private final Constructor<?> nativeCompletion;
    private volatile Object active;
    private volatile Shot current;
    private volatile long directionUs;

    CaptureCompletion(ClassLoader cl, Class<?> master, Method type)
            throws ReflectiveOperationException {
        this.type = type;
        Class<?> task = Class.forName(BuildInfo.TASK, false, cl);
        Class<?> manager = Class.forName(BuildInfo.SNAP_OWNER, false, cl);
        Class<?> callback = Class.forName(master.getName() + "$b", false, cl);
        Class<?> saver = Class.forName(BuildInfo.DELIVER_OWNER, false, cl);
        snapshot = manager.getDeclaredMethod(BuildInfo.SNAP_METHOD, task, Class.forName(BuildInfo.CALLBACK, false, cl),
                boolean.class, int.class);
        deliverJpeg = saver.getDeclaredMethod(BuildInfo.DELIVER_METHOD, task, CaptureResult.class,
                CameraCharacteristics.class, String.class, IntFunction.class);
        videoSaved = saver.getDeclaredMethod("i", Object.class, String.class, long.class, int.class);
        cancelled = callback.getDeclaredMethod("j", Object.class);
        failed = callback.getDeclaredMethod("l", Object.class, Exception.class);
        jpegReady = task.getDeclaredMethod("o");
        callbackOwner = LiveMotionModule.field(callback, "a");
        imageCallback = LiveMotionModule.field(manager, BuildInfo.IMAGE_CALLBACK);
        currentTask = LiveMotionModule.field(master, "mParallelTaskData");
        allImages = LiveMotionModule.field(master, "mIsAllImageReceived");
        handler = LiveMotionModule.field(master, "mHandler");
        nativeCompletion = Class.forName(BuildInfo.DONE, false, cl)
                .getDeclaredConstructor(Object.class, int.class);
    }

    void activate(Object module) { directionUs = 0; active = module; }

    void directionChanged() { directionUs = android.os.SystemClock.elapsedRealtimeNanos() / 1000L; }

    long directionUs(Object task) {
        Shot shot = matching(task);
        return shot == null ? 0L : shot.directionUs;
    }

    void deactivate(Object module) {
        if (active == module) { active = null; current = null; }
    }

    void install() {
        HookDiagnostics.hookMethod(snapshot, new ObservedHook() {
            @Override protected void runBefore(MethodHookParam p) throws Throwable {
                Object cb = p.args[1];
                if (!callbackOwner.getDeclaringClass().isInstance(cb)) return;
                Object module = callbackOwner.get(cb);
                String selected = selectedType();
                if (module != active || (!"2".equals(selected) && !"3".equals(selected))
                        || currentTask.get(module) != p.args[0]) return;
                Shot old = current;
                if (old != null && old.module == module && old.task == p.args[0]) return;
                Runnable completion = (Runnable) nativeCompletion.newInstance(
                        imageCallback.get(p.thisObject), Integer.parseInt(BuildInfo.DONE_CASE));
                current = new Shot(module, p.args[0], selected, completion,
                        (Handler) handler.get(module), directionUs);
                LiveMotionModule.log("capture bind task=" + System.identityHashCode(p.args[0])
                        + " type=" + selected);
            }
        });
        HookDiagnostics.hookMethod(deliverJpeg, new ObservedHook() {
            @Override protected void runBefore(MethodHookParam p) throws Throwable {
                Shot shot = matching(p.args[0]);
                if (shot != null && (Boolean) jpegReady.invoke(shot.task)) {
                    p.setObjectExtra("Aurora.finalJpeg", shot);
                }
            }
            @Override protected void runAfter(MethodHookParam p) {
                Shot shot = (Shot) p.getObjectExtra("Aurora.finalJpeg");
                if (shot != null && !p.hasThrowable()) signal(shot, true);
            }
        });
        HookDiagnostics.hookMethod(videoSaved, new ObservedHook() {
            @Override protected void runAfter(MethodHookParam p) {
                Shot shot = matching(p.args[0]);
                if (shot != null && !p.hasThrowable()) signal(shot, false);
            }
        });
        ObservedHook cancel = new ObservedHook() {
            @Override protected void runBefore(MethodHookParam p) {
                Shot shot = matching(p.args[0]);
                if (shot != null) {
                    current = null;
                    LiveMotionModule.log("capture cancelled task=" + System.identityHashCode(shot.task));
                }
            }
        };
        HookDiagnostics.hookMethod(cancelled, cancel);
        HookDiagnostics.hookMethod(failed, cancel);
    }

    private Shot matching(Object task) {
        Shot shot = current;
        return shot != null && shot.task == task && shot.module == active ? shot : null;
    }

    boolean owns(Object task) { return matching(task) != null; }

    private String selectedType() {
        try { return (String) type.invoke(null, 231); }
        catch (ReflectiveOperationException e) {
            throw new IllegalStateException("6.8 movement type contract failed", e);
        }
    }

    private void signal(final Shot shot, boolean jpeg) {
        synchronized (shot) {
            if (current != shot || active != shot.module) return;
            if (jpeg) shot.jpeg = true; else shot.video = true;
            LiveMotionModule.log("capture media task=" + System.identityHashCode(shot.task)
                    + " jpeg=" + shot.jpeg + " video=" + shot.video);
            if (!shot.jpeg || !shot.video || shot.queued) return;
            shot.queued = true;
        }
        if (!shot.handler.post(new Runnable() {
            @Override public void run() {
                if (current != shot || active != shot.module || !shot.type.equals(selectedType())) return;
                try {
                    if (currentTask.get(shot.module) != shot.task || allImages.getBoolean(shot.module)) return;
                } catch (IllegalAccessException e) {
                    throw new IllegalStateException("6.8 capture completion contract failed", e);
                }
                LiveMotionModule.log("capture native completion task=" + System.identityHashCode(shot.task));
                shot.completion.run();
            }
        })) LiveMotionModule.log("capture completion post rejected task=" + System.identityHashCode(shot.task));
    }

    private static final class Shot {
        final Object module, task;
        final String type;
        final Runnable completion;
        final Handler handler;
        final long directionUs;
        boolean jpeg, video, queued;
        Shot(Object module, Object task, String type, Runnable completion, Handler handler, long directionUs) {
            this.module = module; this.task = task; this.type = type;
            this.completion = completion; this.handler = handler;
            this.directionUs = directionUs;
        }
    }
}
