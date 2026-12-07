#!/system/bin/sh
# The detached Provider supervisor owns mount transitions and confirms the
# result even when those transitions close the requesting camera process.
set -eu
CLASSIC=${0%/*}
AIO=${CLASSIC%/*}
STATE=sys.aurora.classic.enabled
PAUSED=/data/vendor/camera/aurora_classic_native/paused
case "${1:-}" in boot|enable|disable|dcg-on|dcg-off) ;; *) exit 2;; esac
[ ! -e "$AIO/disable" ] && [ ! -e "$AIO/remove" ] || exit 1
. "$AIO/root-compat.sh"
root_init
. "$AIO/mount-policy.sh"
mount_policy_load
case "$1" in
    enable) mount_allowed classic || { echo 'Classic blocked by WebUI' >&2; exit 1; };;
    dcg-on) mount_allowed dcg16 || { echo 'DCG16 blocked by WebUI' >&2; exit 1; };;
esac
exec 9>"$CLASSIC/runtime/control.lock"
# Android sh closes its private descriptors on exec. Pass the same open
# file description on stdin so the parent retains the lock through fd 9.
"$BB" flock -x 0 <&9
DCG=sys.aurora.dcg16.enabled
FLAG=$CLASSIC/enable-dcg16
launch() {
    /system/bin/sh "$CLASSIC/service.sh" --start-now 9>&-
}
case "$1" in
    dcg-on|dcg-off)
        state=$(getprop "$DCG")
        [ "$state" != failed-restore ] || { echo "DCG16 cleanup incomplete" >&2; exit 1; }
        case "$state" in 0|1|failed-*) ;; *) exit 1;; esac
        [ "$(getprop "$STATE")" != pending ] || exit 1
        if [ "$1" = dcg-on ]; then
            [ "$state" != 1 ] || exit 0
            touch "$FLAG"
        else
            rm -f "$FLAG"
            case "$state" in 0|failed-*) setprop "$DCG" 0; exit 0;; esac
        fi
        setprop "$DCG" pending
        if [ -n "$(getprop sys.aurora.classic.provider)" ]; then
            touch "$CLASSIC/runtime/reload"
        elif ! launch; then
            rm -f "$FLAG"
            setprop "$DCG" failed-service
            exit 1
        fi
        ;;
    boot)
        rm -f "$CLASSIC/runtime/reload"
        if dcg_wanted "$CLASSIC"; then feature_state dcg16 pending; else feature_state dcg16 0; fi
        if ! classic_wanted "$CLASSIC" && ! dcg_wanted "$CLASSIC"; then
            feature_state classic 0
            exit 0
        fi
        feature_state classic pending
        /system/bin/sh "$CLASSIC/service.sh" 9>&-
        ;;
    enable)
        [ "$(getprop "$DCG")" != pending ] || exit 1
        current=$(getprop "$STATE")
        [ "$current" != 1 ] || exit 0
        case "$current" in 0|failed-*) ;; *) exit 1;; esac
        touch "$CLASSIC/enable-native"
        resident=$(getprop sys.aurora.classic.provider)
        if [ -n "$resident" ]; then
            if [ "$resident" != "$(getprop init.svc_debug_pid.vendor.camera-provider)" ]; then
                rm -f "$CLASSIC/enable-native"
                exit 1
            fi
            if [ ! -e "$CLASSIC/runtime/overlay-session/sdk" ]; then
                feature_state classic pending
                touch "$CLASSIC/runtime/reload"
                exit 0
            fi
            if rm -f "$PAUSED" && setprop "$STATE" 1; then exit 0; fi
            touch "$PAUSED"
            rm -f "$CLASSIC/enable-native"
            exit 1
        fi
        feature_state classic pending
        if ! /system/bin/sh "$CLASSIC/service.sh" --start-now 9>&-; then
            rm -f "$CLASSIC/enable-native"
            exit 1
        fi
        ;;
    disable)
        [ "$(getprop "$DCG")" != pending ] || exit 1
        current=$(getprop "$STATE")
        case "$current" in 0|failed-*) rm -f "$CLASSIC/enable-native"; setprop "$STATE" 0; exit 0;; esac
        [ "$current" = 1 ] || exit 1
        touch "$PAUSED"
        if ! rm -f "$CLASSIC/enable-native" || ! setprop "$STATE" 0; then
            touch "$CLASSIC/enable-native"
            rm -f "$PAUSED"
            exit 1
        fi
        ;;
esac
