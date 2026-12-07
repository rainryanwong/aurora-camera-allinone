package com.aurora.camera.compat;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.widget.Toast;
import com.aurora.camera.compat.ui.NativePreferences240;
import de.robv.android.xposed.XposedHelpers;
import java.io.IOException;
import java.lang.ref.WeakReference;
import java.lang.reflect.Proxy;

final class Dcg16Settings {
    private static final String KEY = "aurora_dcg16";
    private static final String SUMMARY = "仅适用于主摄+普通拍照+小于2x变焦场景，且实际是否生效取决于光线、画面明暗反差和相机选择的传感器模式。此为实验性开关，部分场景可能存在问题。";
    private static final String CONTROL = "/system/bin/sh /data/adb/modules/camera68_aurora_allinone/dcg16-control.sh ";
    private static WeakReference<Object> currentRow = new WeakReference<>(null);
    private static Class<?> systemProperties;
    private static boolean changing;

    private Dcg16Settings() {}

    static void add(Object fragment, Options229 options, NativePreferences240 preferences) {
        if (!AuthorOptions273.offered(options.type("android.os.SystemProperties"), "dcg16")) return;
        Object root = XposedHelpers.getObjectField(fragment, "mPreferenceGroup");
        Object group = XposedHelpers.callMethod(root, "k0", "category_advance_setting");
        if (group == null) group = root;
        Object row = XposedHelpers.callMethod(group, "k0", KEY);
        if (row == null) {
            row = preferences.toggle(fragment);
            XposedHelpers.callMethod(row, "a0", KEY);
            XposedHelpers.callMethod(row, "e0", "主摄DCG16（实验性）");
            XposedHelpers.setIntField(row, "g", -4); // Fixed 50 Hz has order -3.
            XposedHelpers.setBooleanField(row, "t", false);
            Context context = preferences.context(fragment).getApplicationContext();
            Class<?> listener = options.type("androidx.preference.Preference$c");
            XposedHelpers.setObjectField(row, "e", Proxy.newProxyInstance(listener.getClassLoader(),
                    new Class<?>[]{listener}, (proxy, method, args) -> {
                if (method.getDeclaringClass() == Object.class) return Options229.objectMethod(proxy, method.getName(), args);
                if (!"onPreferenceChange".equals(method.getName())) throw new IllegalStateException(method.toString());
                if (!changing) request(context, (Boolean) args[1]);
                return false;
            }));
            XposedHelpers.callMethod(group, "j0", row);
        }
        systemProperties = options.type("android.os.SystemProperties");
        currentRow = new WeakReference<>(row);
        refresh();
    }

    private static void refresh() {
        Object row = currentRow.get();
        if (row == null) return;
        String state = (String) XposedHelpers.callStaticMethod(systemProperties, "get", "sys.aurora.dcg16.enabled");
        boolean ready = "0".equals(state) || "1".equals(state);
        boolean failed = state.startsWith("failed-");
        String summary = SUMMARY;
        if (changing || "pending".equals(state)) summary = "正在切换 DCG16，相机服务将重新加载。";
        else if ("manual-off".equals(state)) summary = "已在 WebUI 挂载管理中停用。";
        else if (failed) summary = "DCG16 未启用。请查看模块运行诊断。";
        else if (!ready) summary = "DCG16 控制组件尚未就绪。";
        XposedHelpers.callMethod(row, "setChecked", "1".equals(state));
        XposedHelpers.callMethod(row, "Y", !changing && (ready || failed));
        XposedHelpers.callMethod(row, "c0", summary);
    }

    private static void request(Context context, boolean enable) {
        changing = true;
        refresh();
        Toast.makeText(context, "正在切换 DCG16，相机可能暂时关闭。", Toast.LENGTH_LONG).show();
        new Thread(() -> {
            boolean success = false;
            try {
                RootCameraSwitch.run(CONTROL + (enable ? "on" : "off"));
                success = true;
            } catch (IOException | InterruptedException error) {
                if (error instanceof InterruptedException) Thread.currentThread().interrupt();
                Log.e("AuroraDCG16", "DCG16 switch failed", error);
            }
            boolean completed = success;
            new Handler(Looper.getMainLooper()).post(() -> {
                changing = false;
                refresh();
                if (!completed) Toast.makeText(context, "DCG16 切换失败，请检查相机 Root 权限", Toast.LENGTH_SHORT).show();
            });
        }, "AuroraDcg16Switch").start();
    }
}
