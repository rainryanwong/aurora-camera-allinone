package com.aurora.camera.compat;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.widget.Toast;
import com.aurora.camera.compat.ui.NativePreferences240;
import de.robv.android.xposed.XposedHelpers;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;

final class NewClassicSettings {
    private static final String KEY = "aurora_new_classic";
    private static final String SUMMARY = "相比旧版，新版在 HDR 照片中可分别调整红、绿、蓝三色的高光亮度，让霓虹灯等明亮色彩保留更多层次。此为实验性开关，可能部分场景存在问题。";
    private static final String CONTROL = "/system/bin/sh /data/adb/modules/camera68_aurora_allinone/classic/control.sh ";
    private static boolean requesting; // Settings callbacks run on the main thread.

    private NewClassicSettings() {}

    static void add(Object fragment, Object group, Host host, NativePreferences240 preferences) {
        Object row = XposedHelpers.callMethod(group, "k0", KEY);
        if (row == null) {
            row = preferences.toggle(fragment);
            XposedHelpers.callMethod(row, "a0", KEY);
            XposedHelpers.callMethod(row, "e0", "启用新徕卡经典（实验性）");
            XposedHelpers.setBooleanField(row, "t", false);
            XposedHelpers.setIntField(row, "g", -1);
            Class<?> listener = type("androidx.preference.Preference$c", host.loader);
            Context context = preferences.context(fragment).getApplicationContext();
            XposedHelpers.setObjectField(row, "e", Proxy.newProxyInstance(host.loader, new Class<?>[]{listener}, (proxy, method, args) -> {
                if (method.getDeclaringClass() == Object.class) return Options229.objectMethod(proxy, method.getName(), args);
                if (!method.getName().equals("onPreferenceChange")) throw new IllegalStateException(method.toString());
                if (!requesting) request(context, args[0], (Boolean) args[1]);
                return false;
            }));
            XposedHelpers.callMethod(group, "j0", row);
        }
        refresh(row);
    }

    private static Class<?> type(String name, ClassLoader loader) {
        try {
            return Class.forName(name, false, loader);
        } catch (ClassNotFoundException error) {
            throw new IllegalStateException(error);
        }
    }

    private static void refresh(Object row) {
        Class<?> properties = type("android.os.SystemProperties", null);
        String state = (String) XposedHelpers.callStaticMethod(properties, "get", "sys.aurora.classic.enabled");
        boolean failed = state.startsWith("failed-");
        boolean ready = state.equals("0") || state.equals("1") || failed;
        XposedHelpers.callMethod(row, "setChecked", state.equals("1"));
        XposedHelpers.callMethod(row, "Y", ready && !requesting);
        XposedHelpers.callMethod(row, "c0", failed ? "上次启动失败，可重新开启。详情见模块运行诊断。" : ready ? SUMMARY : "新徕卡经典正在准备或暂时不可用。");
    }

    private static void request(Context context, Object row, boolean enable) {
        requesting = true;
        XposedHelpers.callMethod(row, "Y", false);
        Toast.makeText(context, "正在切换徕卡经典。首次加载时相机可能关闭，加载后可快速切换。", Toast.LENGTH_LONG).show();
        new Thread(() -> {
            String failure = null;
            try {
                Process proc = new ProcessBuilder("su", "-c", CONTROL + (enable ? "enable" : "disable"))
                    .redirectErrorStream(true).start();
                ByteArrayOutputStream output = new ByteArrayOutputStream();
                try (InputStream in = proc.getInputStream()) {
                    byte[] buffer = new byte[1024];
                    int count;
                    while ((count = in.read(buffer)) != -1) output.write(buffer, 0, count);
                }
                if (proc.waitFor() != 0) throw new java.io.IOException(output.toString(StandardCharsets.UTF_8.name()));
            } catch (java.io.IOException | InterruptedException error) {
                if (error instanceof InterruptedException) Thread.currentThread().interrupt();
                failure = error.toString();
                Log.e("AuroraNewClassic", "Provider switch failed", error);
            }
            String error = failure;
            new Handler(Looper.getMainLooper()).post(() -> {
                requesting = false;
                refresh(row);
                if (error != null) Toast.makeText(context, "切换失败，请检查 Root 授权和模块日志。", Toast.LENGTH_LONG).show();
            });
        }, "AuroraClassicSwitch").start();
    }
}
