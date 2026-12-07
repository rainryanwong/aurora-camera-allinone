#!/system/bin/sh
MODDIR=${0%/*}
LOG="$MODDIR/boot.log"
umask 077
: > "$LOG"
[ ! -f "$MODDIR/disable" ] && [ ! -f "$MODDIR/remove" ] || exit 0
. "$MODDIR/root-compat.sh" || exit 1
root_init >> "$LOG" 2>&1 || exit 1
root_log_context >> "$LOG" 2>&1
. "$MODDIR/mount-policy.sh" || exit 1
mount_policy_load
. "$MODDIR/fault-dialog.sh"

# Activate at the same early service stage as the accepted module. Do not wait
# for account unlock before mounting libraries used by the camera provider.
PALETTE_RC=0
if mount_allowed palette; then /system/bin/sh "$MODDIR/palette-activate.sh" || PALETTE_RC=$?; fi
echo "palette_activation_exit=$PALETTE_RC; details: $MODDIR/activation.log" >> "$LOG"
M3_RC=0
if mount_allowed m3; then
    root_check_m3_visibility >> "$LOG" 2>&1 || M3_RC=$?
    [ -x "$MODDIR/bin/m3_aux_relay" ] || M3_RC=1
fi
echo "m3_visibility_exit=$M3_RC; details: $MODDIR/mount.log" >> "$LOG"
# Both workers require the same credential-encrypted camera directory.
(
    mount_allowed m3 || mount_allowed auth || exit 0
    while [ ! -d /data/user/0/com.android.camera/files ]; do
        [ ! -e "$MODDIR/disable" ] && [ ! -e "$MODDIR/remove" ] || exit 0
        sleep 1
    done
    [ ! -e "$MODDIR/disable" ] && [ ! -e "$MODDIR/remove" ] || exit 0
    if mount_allowed m3 && [ "$M3_RC" = 0 ]; then
        /system/bin/sh "$MODDIR/m3-relay.sh" &
        echo 'M3 auxiliary relay launched; details: aux-relay.log' >> "$LOG"
    else
        echo 'M3 auxiliary relay skipped or unavailable' >> "$LOG"
    fi
    mount_allowed auth || exit 0
    exec /system/bin/sh "$MODDIR/auth239/service.sh"
) &

# Native failures remain separate from the account task. Preserve its opt-out,
# snapshot, bounded retry and rollback behavior.
n=0
while [ "$(getprop sys.boot_completed)" != 1 ] && [ "$n" -lt 120 ]; do
    sleep 5
    n=$((n+1))
done
[ "$(getprop sys.boot_completed)" = 1 ] || { echo '系统启动未完成，停止账号任务' >> "$LOG"; exit 1; }
# Check early mounts before Classic deliberately restarts the same provider.
NATURAL_RC=0
if mount_allowed natural; then
    /system/bin/sh "$MODDIR/natural-activate.sh" check || NATURAL_RC=$?
    if [ "$NATURAL_RC" = 1 ]; then show_fault_dialog natural-restored >> "$LOG" 2>&1; fi
    if [ "$NATURAL_RC" = 0 ] && grep -Eq '^natural_activation_exit=[1-9]' "$MODDIR/mount.log"; then NATURAL_RC=1; fi
fi
echo "natural_health_exit=$NATURAL_RC; details: natural-activation.log" >> "$LOG"
HDR_RC=0
camera_available=1
[ "$NATURAL_RC" != 2 ] || camera_available=0
if mount_allowed hdr; then
    if grep -qx 'fixed_hdr_mount=failed' "$MODDIR/mount.log"; then
        HDR_RC=3
        show_fault_dialog hdr-skipped >> "$LOG" 2>&1
    elif grep -qx 'fixed_hdr_mount=active' "$MODDIR/mount.log"; then
        { . "$MODDIR/provider-health.sh" && . "$MODDIR/fixed-hdr.sh" && hdr_check; } >> "$LOG" 2>&1 || HDR_RC=$?
        case "$HDR_RC" in 1) camera_available=1; show_fault_dialog hdr-restored >> "$LOG" 2>&1;; 2) camera_available=0;; esac
    fi
fi
CLASSIC_RC=0
if [ "$camera_available" = 1 ]; then
    /system/bin/sh "$MODDIR/classic/control.sh" boot >> "$LOG" 2>&1 || CLASSIC_RC=$?
else
    show_fault_dialog restore-error >> "$LOG" 2>&1
    echo 'Camera unavailable after boot recovery; deferring optional Classic and DCG16 activation' >> "$LOG"
    feature_state classic failed-provider
    if dcg_wanted "$MODDIR/classic"; then
        feature_state dcg16 failed-provider
    else
        feature_state dcg16 0
    fi
fi
[ "$CLASSIC_RC" = 0 ] || echo "Classic boot request failed ($CLASSIC_RC)" >> "$LOG"

POLICY_RC=0
root_apply_policy "$MODDIR/sepolicy.rule" >> "$LOG" 2>&1 || POLICY_RC=$?
echo "policy_refresh_exit=$POLICY_RC" >> "$LOG"
AUTH_RC=0
if mount_allowed auth && [ -f "$MODDIR/auth239/mount_failed" ]; then AUTH_RC=1; fi
if [ "$HDR_RC" != 0 ] || [ "$AUTH_RC" != 0 ] || [ "$NATURAL_RC" != 0 ] || [ "$CLASSIC_RC" != 0 ] || [ "$PALETTE_RC" != 0 ] || [ "$M3_RC" != 0 ] || [ "$POLICY_RC" != 0 ]; then
    status=Boot
    [ "$HDR_RC" = 0 ] || status="$status.FixedHDR"
    [ "$AUTH_RC" = 0 ] || status="$status.AUTH"
    [ "$NATURAL_RC" = 0 ] || status="$status.Natural"
    [ "$CLASSIC_RC" = 0 ] || status="$status.Classic"
    [ "$PALETTE_RC" = 0 ] || status="$status.Palette"
    [ "$M3_RC" = 0 ] || status="$status.M3"
    [ "$POLICY_RC" = 0 ] || status="$status.Policy"
    /system/bin/content call --user 0 --uri content://com.aurora.camera.compat.diagnostics --method BOOT --arg "$status" >> "$LOG" 2>&1
fi
n=0
while [ "$n" -lt 12 ]; do
    [ ! -f "$MODDIR/disable" ] && [ ! -f "$MODDIR/remove" ] || exit 0
    if /system/bin/sh "$MODDIR/account.sh" auto >> "$LOG" 2>&1; then
        echo "boot_result: auth=$AUTH_RC palette=$PALETTE_RC m3=$M3_RC policy=$POLICY_RC account=0" >> "$LOG"
        [ "$AUTH_RC" = 0 ] && [ "$PALETTE_RC" = 0 ] && [ "$M3_RC" = 0 ] && [ "$POLICY_RC" = 0 ]
        exit $?
    fi
    n=$((n+1))
    [ "$n" -ge 12 ] || sleep 10
done
echo '账号授权未完成；解锁并登录后点击模块操作按钮。详见/data/adb/camera68_aurora_account/account.log' >> "$LOG"
exit 1
