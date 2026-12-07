#!/system/bin/sh
set -eu
MODDIR=$(dirname "$0")
ROOT=$MODDIR/runtime
. "${MODDIR%/*}/mount-policy.sh"
mount_policy_load
wanted() { classic_wanted "$MODDIR" || dcg_wanted "$MODDIR"; }
if [ "${1:-}" = "--boot-wait" ]; then
    while :; do
        wanted && [ ! -e "${MODDIR%/*}/disable" ] && [ ! -e "${MODDIR%/*}/remove" ] || exit 0
        if ! classic_wanted "$MODDIR" && [ "$(getprop sys.boot_completed)" = 1 ]; then break; fi
        camera_uid=$(nsenter -t 1 -m -- cmd package list packages -U com.android.camera 2>&1 | awk '$1=="package:com.android.camera" { sub("uid:","",$2); print $2 }')
        case "$camera_uid" in ''|*[!0-9]*) ;; *) [ "$(getprop sys.boot_completed)" = "1" ] && break;; esac
        sleep 1
    done
    set --
elif [ "$#" -eq 0 ]; then
    /system/bin/sh "$0" --boot-wait &
    exit 0
fi
wanted && [ ! -e "${MODDIR%/*}/disable" ] && [ ! -e "${MODDIR%/*}/remove" ] || exit 0
report_failure() {
    feature_state classic failed-service-"$1"
    if dcg_wanted "$MODDIR"; then feature_state dcg16 failed-service-"$1"; fi
}
trap 'rc=$?; [ "$rc" = 0 ] || report_failure "$rc"' EXIT
rm -f "$ROOT/stop"
if [ "$#" -gt 0 ] && [ "$1" = "--foreground" ]; then
    exec nsenter -t 1 -m -- /system/bin/sh "$ROOT/supervisor.sh" "$MODDIR"
fi
nsenter -t 1 -m -- "$ROOT/worker_service" "$MODDIR"
