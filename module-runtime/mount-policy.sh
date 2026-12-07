#!/system/bin/sh
# Only root edits the saved policy. A boot takes one immutable snapshot, so a
# service starting later cannot pick up half of a requested reboot transition.
MOUNT_KEYS="hdr m3 natural opengate night palette auth classic dcg16"
dcg_offered() { [ "$(getprop sys.aurora.optional.dcg16)" = 1 ]; }
mount_exposed() { [ "$1" != dcg16 ] || dcg_offered; }
MOUNT_PREFS=/data/adb/camera68_aurora_mount_controls
MOUNT_SNAPSHOT=/dev/.cam18-mount-policy

mount_saved_blocks() {
    local key blocked=
    for key in $MOUNT_KEYS; do
        [ ! -f "$MOUNT_PREFS/$key.off" ] || blocked="$blocked $key"
    done
    printf '%s\n' "$blocked"
}

mount_policy_snapshot() (
    [ ! -f "$MOUNT_SNAPSHOT" ] || exit 0
    umask 077
    mount_saved_blocks > "$MOUNT_SNAPSHOT.tmp" && mv "$MOUNT_SNAPSHOT.tmp" "$MOUNT_SNAPSHOT"
)

mount_policy_load() {
    MOUNT_BLOCKED=
    if [ -f "$MOUNT_SNAPSHOT" ]; then
        IFS= read -r MOUNT_BLOCKED < "$MOUNT_SNAPSHOT"
    else
        MOUNT_BLOCKED=$(mount_saved_blocks)
    fi
}

mount_allowed() {
    case " $MOUNT_BLOCKED " in *" $1 "*) return 1;; esac
    case "$1" in
        dcg16) dcg_offered;;
        opengate) mount_allowed natural;;
        classic) mount_allowed m3;;
        auth) mount_allowed palette;;
        *) return 0;;
    esac
}

classic_wanted() { mount_allowed classic && [ -f "$1/enable-native" ]; }
dcg_wanted() { mount_allowed dcg16 && [ -f "$1/enable-dcg16" ]; }
mount_block_reason() {
    case " $MOUNT_BLOCKED " in *" $1 "*) echo '已在挂载管理中手动停用'; return;; esac
    case "$1" in
        opengate) echo '原色挂载已手动停用，Open Gate 的开机验证随之暂停';;
        classic) echo 'M3 插件合并目录已手动停用，新徕卡经典缺少挂载位置';;
        auth) echo '调色盘底层插件已手动停用，AUTH 拍照滤镜依赖该组件';;
    esac
}

feature_state() {
    if [ "$1" = dcg16 ] && ! dcg_offered; then setprop sys.aurora.dcg16.enabled 0
    elif mount_allowed "$1"; then setprop "sys.aurora.$1.enabled" "$2"
    else setprop "sys.aurora.$1.enabled" manual-off
    fi
}
