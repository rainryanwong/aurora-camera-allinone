#!/system/bin/sh
SKIPUNZIP=0
ui_print "========================================"
MODULE_VERSION=$(sed -n 's/^version=//p' "$MODPATH/module.prop")
ui_print " Xiaomi 14 Ultra（6.8相机移植） $MODULE_VERSION"
ui_print "========================================"
[ "$(getprop ro.product.odm.device)" = aurora ] || abort "仅支持小米14Ultra aurora"
sdk=$(getprop ro.build.version.sdk)
case "$sdk" in
  ''|*[!0-9]*) abort "无法识别 Android SDK（${sdk:-未上报}），需要 Android 16 或更高版本" ;;
esac
[ "$sdk" -ge 36 ] || abort "需要 Android 16 或更高版本（SDK 36+），当前 SDK：$sdk"
hyperos=$(getprop ro.mi.os.version.name)
[ -n "$hyperos" ] || hyperos=$(getprop ro.mi.os.version.incremental)
case "$hyperos" in
  OS[0-9]*) major=${hyperos#OS}; major=${major%%.*} ;;
  *) major= ;;
esac
case "$major" in
  ''|*[!0-9]*) abort "无法识别澎湃 OS 版本（${hyperos:-未上报}），需要澎湃 OS 3.0 或更高版本" ;;
esac
[ "$major" -ge 3 ] || abort "仅支持澎湃 OS 3.0 及以上版本，当前为 $hyperos"
ui_print "- 系统版本检查通过：Android SDK $sdk / $hyperos"
file_sha() { sha256sum "$1" 2>/dev/null | cut -d ' ' -f 1; }
ui_print "- [1/8] 核对整合包完整性"
(cd "$MODPATH" && sha256sum -c runtime.sha256) > "$MODPATH/install-audit.log" 2>&1 || abort "整合包文件校验失败，请重新下载"
# Installation does not depend on a ROM hash allowlist or manager branding.
# Native activators keep their own compatibility/ownership guards at boot.
ui_print "- 检查 模块框架 配置"
/system/bin/sh "$MODPATH/lsp-setup.sh" check >> "$MODPATH/install-audit.log" 2>&1 || abort "模块框架 配置检查失败；尚未安装 APK，详见 install-audit.log"
EDITOR_INSTALLED=$(pm path --user 0 com.miui.mediaeditor | sed -n 's/^package://p' | head -n 1)
[ -n "$EDITOR_INSTALLED" ] || abort "未找到系统主用户的相册编辑器（com.miui.mediaeditor），请先安装后重试"
. "$MODPATH/classic-migrate.sh" || abort "无法载入经典风格迁移"
. "$MODPATH/phoenix-conflicts.sh" || abort "无法载入 Phoenix 检测"
phoenix_check_conflicts
phoenix_disable_conflicts
install_abort() {
  classic_restore_provider || ui_print "独立 Provider 状态恢复失败"
  phoenix_restore_conflicts || ui_print "冲突模块状态恢复失败"
  abort "$1"
}
classic_inherit_setting || install_abort "无法保留新徕卡经典或 DCG16 的开关设置"
set_perm_recursive "$MODPATH" 0 0 0755 0644
for f in control.sh service.sh runtime/worker_service runtime/scope_bridge; do
  set_perm "$MODPATH/classic/$f" 0 0 0755
done
set_perm_recursive "$MODPATH/open-gate-sensors" 0 0 0755 0644 u:object_r:vendor_file:s0
for f in dcg16-control.sh lsp-setup.sh lutshare-access.sh natural-activate.sh arcsoft-night-activate.sh root-compat.sh customize.sh service.sh palette-activate.sh post-fs-data.sh m3-relay.sh action.sh account.sh restore.sh uninstall.sh; do
  set_perm "$MODPATH/$f" 0 0 0755
done
set_perm_recursive "$MODPATH/auth239" 0 0 0755 0644
for f in post-fs-data.sh service.sh formula-event.sh init-formula.sh init-photo-formula.sh sync-formula.sh; do
  set_perm "$MODPATH/auth239/$f" 0 0 0755
done
set_perm_recursive "$MODPATH/system/vendor/lib64" 0 0 0755 0644 u:object_r:vendor_file:s0
set_perm_recursive "$MODPATH/payload" 0 0 0755 0644 u:object_r:vendor_file:s0
set_perm "$MODPATH/bin/m3_aux_relay" 0 0 0755
set_perm "$MODPATH/bin/natural-remount-ro" 0 0 0755
set_perm "$MODPATH/bin/odm-compat" 0 0 0755
# All four APKs share the same staging, update and readback contract.
install_apk() {
  local source=$1 package=$2 staged_name=$3 label=$4 expected stage_dir output rc installed
  # The full runtime manifest has already been verified above.
  expected=$(awk -v name="$source" '$2 == name { print $1; exit }' "$MODPATH/runtime.sha256")
  [ "${#expected}" = 64 ] || install_abort "无法读取${label}APK摘要；前面已完成的 APK 安装会保留，本次刷入未完成"
  stage_dir=$(mktemp -d /data/local/tmp/camera68-install.XXXXXXXX 2>&1) || install_abort "无法创建${label}暂存目录：$stage_dir；前面已完成的 APK 安装会保留，本次刷入未完成"
  if ! chmod 0755 "$stage_dir" || ! cp "$MODPATH/$source" "$stage_dir/$staged_name" || ! chmod 0644 "$stage_dir/$staged_name"; then
    rm -f "$stage_dir/$staged_name"
    rmdir "$stage_dir"
    install_abort "暂存${label}失败；前面已完成的 APK 安装会保留，详见install-audit.log"
  fi
  output=$(pm install -r --user 0 "$stage_dir/$staged_name" 2>&1)
  rc=$?
  rm -f "$stage_dir/$staged_name"
  rmdir "$stage_dir"
  printf '%s\n' "$output" >> "$MODPATH/install-audit.log"
  if [ "$rc" -ne 0 ] || ! printf '%s\n' "$output" | grep -qx Success; then
    ui_print "$output"
    install_abort "${label}覆盖安装失败；前面已完成的 APK 安装会保留，请按上方系统错误处理后重试，不要卸载相机"
  fi
  installed=$(pm path --user 0 "$package" | sed -n 's/^package://p' | head -n 1)
  [ -n "$installed" ] && [ "$(file_sha "$installed")" = "$expected" ] || install_abort "${label}安装后APK缺失或哈希不一致；本次刷入未完成"
  INSTALLED_APK=$installed
}
ui_print "- [2/8] 安装/更新M3保存桥"
install_apk m3-save-editor.apk com.prometheus.camera.m3v16save m3.apk M3保存桥
LSP_INSTALLED=$INSTALLED_APK
ui_print "- [3/8] 安装/更新实况运镜0.5.5"
install_apk live-motion.apk com.aurora.camera.livemotion live-motion.apk 实况运镜
LIVE_INSTALLED=$INSTALLED_APK
ui_print "- [4/8] 安装/更新原包适配模块"
install_apk camera-compat.apk com.aurora.camera.compat camera-compat.apk 原包适配
COMPAT_INSTALLED=$INSTALLED_APK
# Enable Cam18 alerts on the initial install while preserving a user's notification choice.
notify_state=$(dumpsys package com.aurora.camera.compat | awk '
  /^[[:space:]]*User [0-9]+:/ { owner = ($2 == "0:") }
  owner && !found && /android\.permission\.POST_NOTIFICATIONS: granted=/ { print; found=1 }')
case "$notify_state" in
  *USER_SET*|*USER_FIXED*|*POLICY_FIXED*|*SYSTEM_FIXED*) ;;
  *granted=false*)
    pm grant --user 0 com.aurora.camera.compat android.permission.POST_NOTIFICATIONS >> "$MODPATH/install-audit.log" 2>&1 ||
      ui_print "- 异常通知权限未开启，可在 WebUI 的通知设置中开启"
    ;;
esac
ui_print "- [5/8] 安装整包预置的原厂相机，保留应用数据"
ui_print "- 若当前相机签名不同，需 CorePatch 允许覆盖安装；请勿卸载相机"
install_apk camera.apk com.android.camera camera.apk 原版相机
ui_print "- [6/8] 配置 M3 保存桥、实况运镜和原包适配的 模块框架 作用域"
classic_retire_provider || install_abort "迁移独立 Provider 失败"
/system/bin/sh "$MODPATH/lsp-setup.sh" apply "$LSP_INSTALLED" "$LIVE_INSTALLED" "$COMPAT_INSTALLED" >> "$MODPATH/install-audit.log" 2>&1 || install_abort "模块框架 配置失败；四个 APK 已安装，模块刷入未完成，详见 install-audit.log"
ui_print "- 已保存三个LSP的启用与作用域；重启后加载，无需手动勾选"
ui_print "- [7/8] 原生组件已就绪，重启时按各自兼容条件加载"
ui_print "- 请禁用独立 Q0Fix 等重复功能模块"
ui_print "- [8/8] 设置相机的小米账号访问权限"
ACCOUNT_OUTPUT=$(/system/bin/sh "$MODPATH/account.sh" auto 2>&1)
ACCOUNT_RC=$?
printf '%s\n' "$ACCOUNT_OUTPUT" >> "$MODPATH/install-audit.log"
if [ "$ACCOUNT_RC" = 0 ]; then
  ui_print "- $(printf '%s\n' "$ACCOUNT_OUTPUT" | tail -n 1)"
else
  ui_print "- 账号权限暂未设置；重启解锁后会重试，也可登录后点击模块操作按钮"
fi
ui_print "- 安装完成，请重启并解锁手机"
