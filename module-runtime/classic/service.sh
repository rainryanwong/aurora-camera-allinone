#!/system/bin/sh
set -eu
MODDIR=$(dirname "$0")
ROOT=$MODDIR/runtime
if [ "${1:-}" = "--boot-wait" ]; then
    while :; do
        [ -f "$MODDIR/enable-native" ] && [ ! -e "${MODDIR%/*}/disable" ] && [ ! -e "${MODDIR%/*}/remove" ] || exit 0
        camera_uid=$(nsenter -t 1 -m -- cmd package list packages -U com.android.camera 2>&1 | awk '$1=="package:com.android.camera" { sub("uid:","",$2); print $2 }')
        case "$camera_uid" in ''|*[!0-9]*) ;; *) [ "$(getprop sys.boot_completed)" = "1" ] && break;; esac
        sleep 1
    done
    set --
elif [ "$#" -eq 0 ]; then
    /system/bin/sh "$0" --boot-wait &
    exit 0
fi
[ -f "$MODDIR/enable-native" ] && [ ! -e "${MODDIR%/*}/disable" ] && [ ! -e "${MODDIR%/*}/remove" ] || exit 0
trap 'rc=$?; [ "$rc" = 0 ] || setprop sys.aurora.classic.enabled failed-service-$rc' EXIT
BASE=/data/vendor/camera/aurora_classic_native
mkdir -p "$BASE"
chown cameraserver:camera "$BASE"
chmod 770 "$BASE"
context=$(ls -Zd /data/vendor/camera | awk '{print $1}')
chcon "$context" "$BASE"
rm -f "$ROOT/stop"
if [ "$#" -gt 0 ] && [ "$1" = "--foreground" ]; then
    exec nsenter -t 1 -m -- /system/bin/sh "$ROOT/supervisor.sh" "$MODDIR"
fi
nsenter -t 1 -m -- "$ROOT/worker_service" "$MODDIR"
