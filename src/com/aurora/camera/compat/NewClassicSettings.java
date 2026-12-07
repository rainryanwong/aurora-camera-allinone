package com.aurora.camera.compat;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.widget.Toast;
import com.aurora.camera.compat.ui.NativePreferences240;
import de.robv.android.xposed.XposedHelpers;
import java.lang.reflect.Proxy;

final class NewClassicSettings {
    private static final String KEY = "aurora_new_classic";
    private static final String SUMMARY = "Xiaomi18 Pro系列风味版新徕卡经典。照片格式需设置为JPG，保持HDR开启，推荐普通拍照模式下拍摄，效果最佳。此为实验性开关，部分场景可能存在问题。";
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
                Object preference = args[0];
                request(context, (Boolean) args[1], () -> refresh(preference));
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
        String state = state();
        XposedHelpers.callMethod(row, "setChecked", state.equals("1"));
        XposedHelpers.callMethod(row, "Y", available(state));
        XposedHelpers.callMethod(row, "c0", "manual-off".equals(state) ? "已在 WebUI 挂载管理中停用。" :
                state.startsWith("failed-") ? "新徕卡经典上次启动失败。可重新开启，或到模块 WebUI 的运行诊断查看原因。" :
                available(state) ? SUMMARY : "新徕卡经典正在准备或暂时不可用。");
    }

    static String state() {
        return (String) XposedHelpers.callStaticMethod(type("android.os.SystemProperties", null), "get", "sys.aurora.classic.enabled");
    }

    static boolean available(String state) {
        return !requesting && ("1".equals(state) || "0".equals(state) || state.startsWith("failed-"));
    }

    static void request(Context context, boolean enable, Runnable refresh) {
        if (!available(state())) {
            refresh.run();
            return;
        }
        requesting = true;
        refresh.run();
        Toast.makeText(context, "正在切换新徕卡经典，首次加载时相机可能暂时关闭。", Toast.LENGTH_LONG).show();
        new Thread(() -> {
            String failure = null;
            try {
                RootCameraSwitch.run(CONTROL + (enable ? "enable" : "disable"));
            } catch (java.io.IOException | InterruptedException error) {
                if (error instanceof InterruptedException) Thread.currentThread().interrupt();
                failure = error.toString();
                Log.e("AuroraNewClassic", "Provider switch failed", error);
            }
            String error = failure;
            new Handler(Looper.getMainLooper()).post(() -> {
                requesting = false;
                refresh.run();
                if (error != null) Toast.makeText(context, "新经典切换失败，请检查相机 Root 权限", Toast.LENGTH_SHORT).show();
            });
        }, "AuroraClassicSwitch").start();
    }
}
