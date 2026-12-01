#!/system/bin/sh
set -eu
MODDIR=$1
ROOT=$MODDIR/runtime
ACTIVE=/data/vendor/camera/aurora_classic_native/active
camera_packages=$(cmd package list packages -U com.android.camera 2>&1) || :
camera_uid=$(echo "$camera_packages" | awk '$1=="package:com.android.camera" { sub("uid:","",$2); print $2 }')
case "$camera_uid" in ''|*[!0-9]*) echo "CAMERA_UID_QUERY_FAILED: $camera_packages"; setprop sys.aurora.classic.enabled failed-uid; exit 2;; esac
SCOPE_PID=
echo "SERVICE_START pid=$$ moddir=$MODDIR"
echo "$$" > "$ROOT/supervisor.pid"
. "$ROOT/overlay.sh"
final_state=0
stop_bridge() {
    setprop sys.aurora.classic.enabled pending
    if [ -n "$SCOPE_PID" ]; then
        kill "$SCOPE_PID" 2>/dev/null || true
        wait "$SCOPE_PID" 2>/dev/null || true
    fi
    setprop sys.aurora.classic.provider ""
    rm -f "$ACTIVE" "${ACTIVE%/*}/paused" "${ACTIVE%/*}/scoped"
    overlay_stop
    rm -f "$ROOT/supervisor.pid"
    if overlay_detached; then setprop sys.aurora.classic.enabled "$final_state";
    else setprop sys.aurora.classic.enabled error; fi
}
trap stop_bridge EXIT
trap 'exit 0' TERM INT
rm -f "$ACTIVE" "${ACTIVE%/*}/paused" "${ACTIVE%/*}/scoped"
overlay_start || { result=$?; final_state=failed-start-$result; echo "OVERLAY_START_FAIL rc=$result"; exit "$result"; }
"$ROOT/scope_bridge" "$camera_uid" "$ACTIVE" &
SCOPE_PID=$!
setprop sys.aurora.classic.provider "$OL_PROVIDER"
setprop sys.aurora.classic.enabled 1
while [ -d "$MODDIR" ] && [ ! -e "${MODDIR%/*}/disable" ] && [ ! -e "${MODDIR%/*}/remove" ] && [ ! -e "$ROOT/stop" ]; do
    if [ "$(getprop init.svc_debug_pid.vendor.camera-provider)" != "$OL_PROVIDER" ]; then
        final_state=failed-provider
        echo "PROVIDER_CHANGED restoring original pipeline"
        break
    fi
    sleep 5
done
