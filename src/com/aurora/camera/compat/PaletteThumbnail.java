package com.aurora.camera.compat;

import com.aurora.camera.diagnostics.HookDiagnostics;
import android.util.Size;
import de.robv.android.xposed.XposedHelpers;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;

/** Include a shot's stock picture-style script in the quick-view effect decision. */
public final class PaletteThumbnail implements HookPlan {
    private final Method needsEffect;
    private static final String STYLE = "aurora.palette.thumbnail.style";
    private final Method maker, beforeWatermark, setScript, processBuffer, release;
    private final Constructor<?> sdk;
    private final Field shot, kind, mode, effect, scripts, request, buffer, size, format, luts;

    public PaletteThumbnail(Host host) throws ReflectiveOperationException {
        Class<?> task = host.type(BuildInfo.PALETTE_THUMB_TASK);
        needsEffect = host.method(BuildInfo.PALETTE_THUMB_GATE_OWNER, BuildInfo.PALETTE_THUMB_GATE_METHOD, task);
        Class<?> gpu = host.type(BuildInfo.PALETTE_THUMB_RENDER_REQUEST);
        maker = host.method(BuildInfo.PALETTE_THUMB_MAKER_OWNER, BuildInfo.PALETTE_THUMB_MAKER_METHOD,
                host.type("Vh.e"), boolean.class, boolean.class, boolean.class, host.type("i3.a"), Size.class, int.class, task);
        request = host.field(maker.getReturnType(), BuildInfo.PALETTE_THUMB_PAIR);
        beforeWatermark = host.method(BuildInfo.PALETTE_THUMB_OVERLAY_OWNER, BuildInfo.PALETTE_THUMB_OVERLAY_METHOD, gpu, boolean.class);
        buffer = host.field(gpu, BuildInfo.PALETTE_THUMB_BUFFER);
        size = host.field(gpu, BuildInfo.PALETTE_THUMB_SIZE);
        format = host.field(gpu, BuildInfo.PALETTE_THUMB_FORMAT);
        luts = host.field(gpu, BuildInfo.PALETTE_THUMB_LUTS);
        Class<?> candy = host.type("com.xiaomi.milab.filtersdk.CandySDK");
        sdk = candy.getDeclaredConstructor(int.class);
        setScript = host.method(candy, "a", String.class);
        processBuffer = host.method(candy, "c", Object.class, float[].class);
        release = host.method(candy, "e");
        shot = host.field(task, BuildInfo.PALETTE_THUMB_SHOT);
        kind = host.field(shot.getType(), BuildInfo.PALETTE_THUMB_KIND);
        mode = host.field(shot.getType(), BuildInfo.PALETTE_THUMB_MODE);
        effect = host.field(task, BuildInfo.PALETTE_THUMB_EFFECT);
        scripts = host.field(effect.getType(), BuildInfo.PALETTE_THUMB_SCRIPTS);
    }

    public String id() { return "photo.palette-thumbnail"; }

    private abstract static class PaletteHook extends StrictHook {
        final void processed(MethodHookParam p) { p.setObjectExtra(STYLE, Boolean.TRUE); }
        @Override protected boolean countsAsRun(MethodHookParam p) {
            return !p.hasThrowable() && Boolean.TRUE.equals(p.getObjectExtra(STYLE));
        }
    }

    public void install() {
        HookDiagnostics.hookMethod(needsEffect, new PaletteHook() {
            @Override protected void after(MethodHookParam p) throws IllegalAccessException {
                if (p.hasThrowable()) return;
                Object task = p.args[0];
                Object info = shot.get(task);
                if (kind.getInt(info) != -1 || mode.getInt(info) != 163) return;
                Object effects = effect.get(task);
                if (effects == null) return;
                List<?> parameters = (List<?>) scripts.get(effects);
                // The GPU's no-LUT fast path skips the first script even when an
                // independent reason has already enabled thumbnail processing.
                if (parameters == null || parameters.isEmpty()) return;
                Object first = parameters.get(0);
                if (first instanceof String && ((String) first).contains("@StyleAdjustEffect;")) {
                    XposedHelpers.setAdditionalInstanceField(task, STYLE, first);
                    if (Boolean.FALSE.equals(p.getResult())) p.setResult(true);
                    processed(p);
                }
            }
        });
        HookDiagnostics.hookMethod(maker, new PaletteHook() {
            @Override protected void after(MethodHookParam p) throws IllegalAccessException {
                if (p.hasThrowable()) return;
                Object style = XposedHelpers.getAdditionalInstanceField(p.args[7], STYLE);
                if (style == null) return;
                Object gpu = request.get(p.getResult());
                List<?> bitmaps = (List<?>) luts.get(gpu);
                // The stock GPU pass already executes the first script when it binds a LUT.
                if (bitmaps == null || bitmaps.isEmpty()) {
                    XposedHelpers.setAdditionalInstanceField(gpu, STYLE, style);
                    processed(p);
                }
            }
        });
        HookDiagnostics.hookMethod(beforeWatermark, new PaletteHook() {
            @Override protected void before(MethodHookParam p) throws Throwable {
                if ((Boolean) p.args[1]) return;
                Object gpu = p.args[0];
                String style = (String) XposedHelpers.removeAdditionalInstanceField(gpu, STYLE);
                if (style == null) return;
                Size extent = (Size) size.get(gpu);
                // Same current EGL context, buffer formats and in-place rect as the stock LUT pass.
                Object renderer = sdk.newInstance(format.getBoolean(gpu) ? 9 : 10);
                try {
                    setScript.invoke(renderer, (style.startsWith("@") ? "CopyInput" : "CopyInput@") + style);
                    processBuffer.invoke(renderer, buffer.get(gpu), new float[]{0, 0, extent.getWidth(), extent.getHeight()});
                } finally {
                    release.invoke(renderer);
                }
                processed(p);
            }
        });
    }
}
