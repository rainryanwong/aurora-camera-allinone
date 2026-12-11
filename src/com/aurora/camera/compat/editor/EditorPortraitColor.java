package com.aurora.camera.compat.editor;

import android.content.Context;
import android.content.pm.PackageManager;
import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.util.Log;
import com.aurora.camera.compat.Host;
import com.aurora.camera.compat.sharedlut.LutShare246;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Restores Color focus on ordinary still photos with the editor's own licensed SDK. */
public final class EditorPortraitColor {
    public static final int ID = 0x246f0001;
    private static final String TAG = "AuroraPortraitColor";
    private static final long EDITOR_VERSION = 211991003;
    private static final String MODEL = "ai_photo_editing_processor_arts_photo.bundle";
    private static final String MODEL_ASSET = "assets/portrait-color/" + MODEL;
    private static final String MODEL_SHA256 = "cc27751863fe7ea9f7e8b9e0f2d87a878baf4eb7664ee25b805b672d1efdd660";
    private static final String RENDER_TYPE = "PORTRAIT_COLOR";

    static final class NoPerson extends IllegalArgumentException {
        NoPerson(String message) { super(message); }
    }

    private final Host host;
    private final Constructor<?> item;
    private final Method coverPath, setup, loadGraphics, loadModel, initialize, segment, update, release;
    private boolean initialized;

    public EditorPortraitColor(Host host) throws ReflectiveOperationException {
        this.host = host;
        Class<?> local = Class.forName("nz.j", false, host.loader);
        item = local.getConstructor(int.class, int.class, String.class, int.class, int.class,
                int.class, String.class, String.class, String.class);
        coverPath = Class.forName("uu.n", false, host.loader).getMethod("a", int.class);
        setup = Class.forName("iq.a", false, host.loader).getMethod("b");
        Class<?> sdk = Class.forName("com.faceunity.wrapper.Faceunity", false, host.loader);
        loadGraphics = sdk.getMethod("LoadBundle", AssetManager.class, String.class, int.class);
        loadModel = sdk.getMethod("LoadBundleLocal", String.class, int.class);
        initialize = sdk.getMethod("PortraitSegmenterInit", String.class);
        segment = sdk.getMethod("PortraitSegmenterSegEnhance", Bitmap.class);
        update = sdk.getMethod("PortraitSegmenterUpdateEnhance", Bitmap.class, float.class);
        release = sdk.getMethod("PortraitSegmenterRelease");
    }

    public static boolean supported(Context context) throws IOException {
        try {
            return context.getPackageManager().getPackageInfo(context.getPackageName(), 0)
                    .getLongVersionCode() == EDITOR_VERSION;
        } catch (PackageManager.NameNotFoundException failure) {
            throw new IOException("无法确认相册编辑版本", failure);
        }
    }

    public Object item(Context context, int category) throws ReflectiveOperationException, IOException {
        int label = context.getResources().getIdentifier("filter_movie_portrait", "string", context.getPackageName());
        int icon = context.getResources().getIdentifier("filter_people_portraitcolor", "drawable", context.getPackageName());
        File cover = new File((String) coverPath.invoke(null, ID));
        if (!cover.isFile()) {
            try (InputStream original = context.getResources().openRawResource(icon)) {
                publish(original, cover.toPath(), null);
            }
        }
        return item.newInstance(ID, icon, context.getString(label), label, category, 100, "", RENDER_TYPE, "");
    }

    public synchronized void apply(Context context, Bitmap bitmap, int degree)
            throws ReflectiveOperationException, IOException {
        if (degree == 0) return;
        if (!bitmap.isMutable() || bitmap.getConfig() != Bitmap.Config.ARGB_8888) {
            throw new IllegalArgumentException("人像留色需要普通 SDR 照片");
        }
        if (!initialized) start(context);
        int people = (Integer) segment.invoke(null, bitmap);
        if (people < 0) throw new IllegalStateException("人像留色处理失败，原厂返回 " + people);
        if (people == 0) {
            int message = context.getResources().getIdentifier("photo_portrait_color_no_face_v2", "string", context.getPackageName());
            throw new NoPerson(context.getString(message));
        }
        update.invoke(null, bitmap, degree / 100.0f);
        Log.i(TAG, "rendered " + bitmap.getWidth() + "x" + bitmap.getHeight() + " strength=" + degree);
    }

    public synchronized void close() throws ReflectiveOperationException {
        if (!initialized) return;
        try {
            release.invoke(null);
        } finally {
            initialized = false;
        }
    }

    private void start(Context context) throws ReflectiveOperationException, IOException {
        File cache = new File(context.getCacheDir(), "face_unity/portrait");
        File model = new File(cache, MODEL);
        if (!model.isFile() || !MODEL_SHA256.equals(LutShare246.sha256(model))) {
            try (ZipFile module = new ZipFile(host.requireModuleResources())) {
                ZipEntry asset = module.getEntry(MODEL_ASSET);
                if (asset == null) throw new IOException("模块缺少原厂人像留色模型");
                try (InputStream source = module.getInputStream(asset)) {
                    publish(source, model.toPath(), MODEL_SHA256);
                }
            }
        }
        if (!(Boolean) setup.invoke(null)) throw new IllegalStateException("相册编辑原厂影像引擎初始化失败");
        int graphicsResult = (Integer) loadGraphics.invoke(null, context.getAssets(), "graphics/image_editor_portrait.bundle", 9);
        int modelResult = (Integer) loadModel.invoke(null, model.getAbsolutePath(), 4);
        int status = (Integer) initialize.invoke(null, cache.getAbsolutePath());
        if (status != 0) throw new IllegalStateException("人像留色初始化失败，原厂返回 " + status);
        initialized = true;
        Log.i(TAG, "initialized graphics=" + graphicsResult + " model=" + modelResult);
    }

    private static void publish(InputStream source, Path destination, String digest) throws IOException {
        Path directory = destination.getParent();
        Files.createDirectories(directory);
        Path pending = Files.createTempFile(directory, "aurora-portrait-", ".tmp");
        try {
            Files.copy(source, pending, StandardCopyOption.REPLACE_EXISTING);
            if (digest != null && !digest.equals(LutShare246.sha256(pending.toFile()))) {
                throw new IOException("原厂人像留色模型校验失败");
            }
            Files.move(pending, destination, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(pending);
        }
    }
}
