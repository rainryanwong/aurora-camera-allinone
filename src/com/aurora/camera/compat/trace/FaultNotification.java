package com.aurora.camera.compat.trace;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.ComponentName;
import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.database.Cursor;
import android.net.Uri;
import android.os.Binder;
import android.os.Bundle;
import com.aurora.camera.compat.R;
import com.aurora.camera.compat.sharedlut.LutShare246Access;

/** Posts a notification on a recorded fault. No service, alarm or journal polling. */
public final class FaultNotification extends ContentProvider {
    private static final String CHANNEL = "module_faults";
    private static final int FAULT_ID = 3101, TEST_ID = 3102;
    private static final String RUNNER = "io.github.a13e300.ksuwebui";
    private static final String MODULE = "camera68_aurora_allinone";
    private static final byte[] XIAOMI_CERT = new Signature(LutShare246Access.CERT_SHA256).toByteArray();

    @Override public boolean onCreate() { return true; }

    @Override public Bundle call(String method, String arg, Bundle data) {
        int uid = Binder.getCallingUid();
        boolean test = "TEST".equals(method);
        if (uid != 0 || (!test && !"BOOT".equals(method))) throw new SecurityException("Root diagnostic command only");
        String group = test ? "test" : arg;
        if (!validGroup(group)) throw new IllegalArgumentException("Invalid diagnostic group");
        long identity = Binder.clearCallingIdentity();
        try { return post(getContext(), "module", group, "boot", test); }
        finally { Binder.restoreCallingIdentity(identity); }
    }

    private static boolean validGroup(String group) {
        return group != null && group.matches("[a-zA-Z0-9_.-]{1,80}");
    }

    /** An explicit signed broadcast works even before Camera can discover the module provider. */
    public static final class Receiver extends android.content.BroadcastReceiver {
        @Override public void onReceive(Context context, Intent intent) {
            if (!"com.aurora.camera.compat.action.REPORT_FAULT".equals(intent.getAction())) return;
            String sender = getSentFromPackage();
            if (!LutShare246Access.CAMERA.equals(sender) && !LutShare246Access.EDITOR.equals(sender)) return;
            PackageManager pm = context.getPackageManager();
            try {
                if (pm.getApplicationInfo(sender, 0).uid != getSentFromUid()
                        || !pm.hasSigningCertificate(sender, XIAOMI_CERT, PackageManager.CERT_INPUT_SHA256)) return;
            } catch (PackageManager.NameNotFoundException missing) { return; }
            String component = intent.getStringExtra("component");
            boolean validComponent = LutShare246Access.CAMERA.equals(sender)
                    ? ("compat".equals(component) || "m3-save".equals(component) || "live-motion".equals(component))
                    : ("editor".equals(component) || "photo-editor".equals(component));
            String group = intent.getStringExtra("group"), stage = intent.getStringExtra("stage");
            if (!validComponent || !validGroup(group) || (!"resolve-error".equals(stage) && !"register-error".equals(stage)
                    && !"install-error".equals(stage) && !"callback-error".equals(stage))) return;
            post(context, component, group, stage, false);
        }
    }

    private static synchronized Bundle post(Context context, String component, String group, String stage, boolean test) {
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        manager.createNotificationChannel(new NotificationChannel(CHANNEL, "模块运行异常", NotificationManager.IMPORTANCE_DEFAULT));
        if (!manager.areNotificationsEnabled() || manager.getNotificationChannel(CHANNEL).getImportance() == NotificationManager.IMPORTANCE_NONE)
            return result("permission", "请在系统设置中允许原包适配组件的模块运行异常通知");

        SharedPreferences history = context.createDeviceProtectedStorageContext()
                .getSharedPreferences("diagnostic_notices", Context.MODE_PRIVATE);
        long now = System.currentTimeMillis();
        String key = "last." + component + "." + group + "." + stage;
        long age = now - history.getLong(key, 0);
        long sinceAny = now - history.getLong("lastAny", 0);
        if (!test && age >= 0 && age < 24 * 3600_000L) return result("duplicate", "同一异常已在最近 24 小时提醒");
        if (!test && sinceAny >= 0 && sinceAny < 6 * 3600_000L) return result("duplicate", "最近 6 小时已发过模块异常提醒");

        boolean direct = webUi(context) != null;
        String action = direct ? "点此打开 Cam18 诊断" : "请在模块管理器中打开 Cam18 WebUI";
        String message = test ? action + "。这是测试提醒。" : source(component) + " · " + group + " · " + description(stage) + "。" + action;
        Notification.Builder note = new Notification.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.camera_notification)
                .setContentTitle(test ? "Cam18 通知测试" : "Cam18 模块运行异常")
                .setContentText(message).setStyle(new Notification.BigTextStyle().bigText(message))
                .setOnlyAlertOnce(true).setAutoCancel(true).setVisibility(Notification.VISIBILITY_PRIVATE);
        Intent open = new Intent(context, OpenDiagnostics.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        note.setContentIntent(PendingIntent.getActivity(context, 0, open,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
        manager.notify(test ? TEST_ID : FAULT_ID, note.build());
        if (!test) history.edit().putLong(key, now).putLong("lastAny", now).apply();
        return result("posted", direct ? "通知已发送，点击可打开 Cam18 WebUI" : "通知已发送，本机需从管理器选择 Cam18 WebUI");
    }

    private static Intent webUi(Context context) {
        Intent open = new Intent().setComponent(new ComponentName(RUNNER, RUNNER + ".WebUIActivity"))
                .putExtra("id", MODULE).putExtra("name", "Cam18");
        return context.getPackageManager().resolveActivity(open,
                PackageManager.MATCH_DIRECT_BOOT_AWARE | PackageManager.MATCH_DIRECT_BOOT_UNAWARE) != null ? open : null;
    }

    /** The notification opens our own visible activity. Xiaomi can show its normal cross-app consent UI from here. */
    public static final class OpenDiagnostics extends android.app.Activity {
        private android.widget.Button openButton;
        @Override public void onCreate(Bundle state) {
            super.onCreate(state);
            setContentView(R.layout.fault_dialog);
            openButton = findViewById(R.id.diagnostics);
            openButton.setOnClickListener(view -> launchWebUi());
            findViewById(R.id.dismiss).setOnClickListener(view -> finish());
            int width = Math.min(getResources().getDisplayMetrics().widthPixels - dp(40), dp(400));
            getWindow().setLayout(width, android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
            android.view.WindowManager.LayoutParams window = getWindow().getAttributes();
            window.gravity = android.view.Gravity.BOTTOM | android.view.Gravity.CENTER_HORIZONTAL;
            window.y = dp(12);
            getWindow().setAttributes(window);
            render(getIntent());
        }

        private int dp(int value) {
            return Math.round(getResources().getDisplayMetrics().density * value);
        }

        @Override protected void onNewIntent(Intent intent) {
            super.onNewIntent(intent);
            setIntent(intent);
            render(intent);
        }

        private void render(Intent intent) {
            String phase = intent.getStringExtra("phase");
            String title = "相机模块运行异常";
            String message = "打开模块运行诊断，查看受影响的功能和处理方法。";
            switch (phase == null ? "" : phase) {
                case "retry": title = "新徕卡经典正在重试"; message = "首次加载失败，正在撤回本次挂载。请稍后再打开相机。"; break;
                case "classic-off": title = "新徕卡经典已关闭"; message = "连续两次加载失败，已撤回挂载。下次开机仍保持关闭。"; break;
                case "restore-error": title = "相机恢复未完成"; message = "暂时无法确认相机可用，请打开模块运行诊断查看详情。"; break;
                case "hdr-rollback": title = "正在恢复相机"; message = "相机底层服务连续异常，正在撤回固定 HDR。恢复期间相机可能暂时打不开。"; break;
                case "hdr-restored": title = "相机服务已恢复"; message = "本次固定 HDR 挂载已撤回，系统已重新识别到镜头。可以再打开相机。"; break;
                case "hdr-skipped": title = "固定 HDR 未启用"; message = "本次开机未能完成固定 HDR 挂载，请到模块运行诊断查看原因。"; break;
                case "natural-rollback": title = "正在恢复相机"; message = "正在检查原色和 Open Gate 挂载。恢复期间请稍后再打开相机。"; break;
                case "natural-restored": title = "相机服务已恢复"; message = "本次已撤回相关挂载，系统已重新识别到镜头。"; break;
                case "classic-restored": title = "新徕卡经典已恢复"; message = "第二次加载成功，相机服务已重新识别到镜头。"; break;
            }
            ((android.widget.TextView)findViewById(R.id.fault_title)).setText(title);
            ((android.widget.TextView)findViewById(R.id.fault_message)).setText(message);
        }

        private void launchWebUi() {
            Intent open = webUi(this);
            if (open == null) {
                for (String pkg : new String[]{"me.weishu.kernelsu", "com.rifsxd.ksunext", "me.bmax.apatch", "com.topjohnwu.magisk"}) {
                    open = getPackageManager().getLaunchIntentForPackage(pkg);
                    if (open != null) break;
                }
            }
            if (open == null) {
                openButton.setText("未找到可打开模块的管理器");
                return;
            }
            try {
                startActivity(open);
            } catch (android.content.ActivityNotFoundException | SecurityException failure) {
                android.util.Log.w("AuroraHookDiagnostics", "Cannot open diagnostics UI", failure);
                openButton.setText("打开失败，点击重试");
            }
        }
    }

    private static String source(String component) {
        switch (component) {
            case "compat": return "相机适配";
            case "live-motion": return "实况运镜";
            case "m3-save": return "M3 保存";
            case "editor": return "相册";
            case "photo-editor": return "相册编辑";
            default: return "底层相机组件";
        }
    }
    private static String description(String stage) {
        switch (stage) {
            case "resolve-error": return "接口定位失败";
            case "register-error": return "注册失败";
            case "install-error": return "功能加载失败";
            case "callback-error": return "功能执行异常";
            default: return "启动检查失败";
        }
    }
    private static Bundle result(String status, String text) {
        Bundle result = new Bundle(); result.putString("status", status); result.putString("text", text); return result;
    }

    @Override public String getType(Uri u) { return null; }
    @Override public Cursor query(Uri u,String[] p,String s,String[] a,String o) { throw new UnsupportedOperationException(); }
    @Override public Uri insert(Uri u,ContentValues v) { throw new UnsupportedOperationException(); }
    @Override public int delete(Uri u,String s,String[] a) { throw new UnsupportedOperationException(); }
    @Override public int update(Uri u,ContentValues v,String s,String[] a) { throw new UnsupportedOperationException(); }
}
