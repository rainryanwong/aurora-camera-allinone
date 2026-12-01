#!/system/bin/sh
# The detached Provider supervisor owns mount transitions and confirms the
# result even when those transitions close the requesting camera process.
set -eu
CLASSIC=${0%/*}
AIO=${CLASSIC%/*}
STATE=sys.aurora.classic.enabled
PAUSED=/data/vendor/camera/aurora_classic_native/paused
case "${1:-}" in boot|enable|disable) ;; *) exit 2;; esac
[ ! -e "$AIO/disable" ] && [ ! -e "$AIO/remove" ] || exit 1
. "$AIO/root-compat.sh"
root_init
exec 9>"$CLASSIC/runtime/control.lock"
# Android sh closes its private descriptors on exec. Pass the same open
# file description on stdin so the parent retains the lock through fd 9.
"$BB" flock -x 0 <&9
case "$1" in
    boot)
        if [ ! -f "$CLASSIC/enable-native" ]; then
            setprop "$STATE" 0
            exit 0
        fi
        setprop "$STATE" pending
        /system/bin/sh "$CLASSIC/service.sh" 9>&-
        ;;
    enable)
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
            if rm -f "$PAUSED" && setprop "$STATE" 1; then exit 0; fi
            touch "$PAUSED"
            rm -f "$CLASSIC/enable-native"
            exit 1
        fi
        setprop "$STATE" pending
        if ! /system/bin/sh "$CLASSIC/service.sh" --start-now 9>&-; then
            rm -f "$CLASSIC/enable-native"
            exit 1
        fi
        ;;
    disable)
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
