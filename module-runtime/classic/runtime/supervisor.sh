#!/system/bin/sh
set -eu
MODDIR=$1
ROOT=$MODDIR/runtime
ACTIVE=/data/vendor/camera/aurora_classic_native/active
prepare_classic_scope() {
    camera_packages=$(cmd package list packages -U com.android.camera 2>&1) || :
    camera_uid=$(echo "$camera_packages" | awk '$1=="package:com.android.camera" { sub("uid:","",$2); print $2 }')
    case "$camera_uid" in ''|*[!0-9]*) echo "CAMERA_UID_QUERY_FAILED: $camera_packages"; return 1;; esac
    local base=${ACTIVE%/*} context
    mkdir -p "$base" && chown cameraserver:camera "$base" && chmod 770 "$base" || return 1
    context=$(ls -Zd /data/vendor/camera | awk '{print $1}')
    chcon "$context" "$base"
}
SCOPE_PID=
echo "SERVICE_START pid=$$ moddir=$MODDIR"
echo "$$" > "$ROOT/supervisor.pid"
. "$ROOT/overlay.sh"
. "$ROOT/dcg16.sh"
. "${MODDIR%/*}/mount-policy.sh"
mount_policy_load
. "${MODDIR%/*}/fault-dialog.sh"
dcg_failure=
classic_failure=
prior_dcg_only=0
final_state=0
detach_bridge() {
    feature_state classic pending
    if [ -n "$SCOPE_PID" ]; then
        kill "$SCOPE_PID" 2>/dev/null || true
        wait "$SCOPE_PID" 2>/dev/null || true
        SCOPE_PID=
    fi
    setprop sys.aurora.classic.provider ""
    rm -f "$ACTIVE" "${ACTIVE%/*}/paused" "${ACTIVE%/*}/scoped"
    overlay_stop "${1:-}" || return 1
    overlay_detached || return 1
    [ ! -e "$OL_SESSION" ] || return 1
    OL_CREATED=0
    OL_STYLE_ID=
    OL_SDK_ID=
}
stop_bridge() {
    detach_bridge || final_state=error
    rm -f "$ROOT/supervisor.pid" "$ROOT/reload"
    overlay_detached || final_state=error
    feature_state classic "$final_state"
    if [ "$final_state" = error ]; then
        feature_state dcg16 failed-restore
    elif [ -n "$dcg_failure" ]; then
        feature_state dcg16 "$dcg_failure"
    elif dcg_wanted "$MODDIR" && [ "$final_state" != 0 ]; then
        feature_state dcg16 "$final_state"
    else
        feature_state dcg16 0
    fi
    if [ "$final_state" = error ]; then show_fault_dialog restore-error
    elif [ "${attempt:-0}" -ge 2 ] && [ ! -e "$MODDIR/enable-native" ] && [ "$final_state" != 0 ]; then
        . "${MODDIR%/*}/provider-health.sh"
        if provider_boot_health; then show_fault_dialog classic-off; else show_fault_dialog restore-error; fi
    fi
    case "$final_state" in
        failed-*|error)
            /system/bin/content call --user 0 --uri content://com.aurora.camera.compat.diagnostics --method BOOT --arg "Classic.$final_state" || echo "CLASSIC_NOTIFICATION_CALL_FAILED" ;;
    esac
}
trap stop_bridge EXIT
trap 'exit 0' TERM INT
rm -f "$ACTIVE" "${ACTIVE%/*}/paused" "${ACTIVE%/*}/scoped"
requested() {
    [ -d "$MODDIR" ] && { classic_wanted "$MODDIR" || dcg_wanted "$MODDIR"; } &&
        [ ! -e "${MODDIR%/*}/disable" ] && [ ! -e "${MODDIR%/*}/remove" ] && [ ! -e "$ROOT/stop" ]
}
attempt=1
while requested; do
    # The standalone module must never share ownership of our CHI target.
    if [ /dev/dcg16_aurora/stock.so -ef "$OL_OVERRIDE" ]; then
        echo "CLASSIC_CONFLICT DCG16 owns $OL_OVERRIDE"
        final_state=failed-dcg16
        exit 1
    fi
    USE_DCG=0; USE_CLASSIC=0
    if dcg_wanted "$MODDIR"; then USE_DCG=1; dcg_failure=; fi
    if classic_wanted "$MODDIR"; then USE_CLASSIC=1; classic_failure=; fi
    if { [ "$USE_CLASSIC" = 0 ] || prepare_classic_scope; } && overlay_start; then
        if [ "$USE_CLASSIC" = 1 ]; then
            "$ROOT/scope_bridge" "$camera_uid" "$ACTIVE" &
            SCOPE_PID=$!
        fi
        setprop sys.aurora.classic.provider "$OL_PROVIDER"
        feature_state classic "${classic_failure:-$USE_CLASSIC}"
        prior_dcg_only=0
        feature_state dcg16 "${dcg_failure:-$USE_DCG}"
        if [ "$attempt" -gt 1 ]; then show_fault_dialog classic-restored; fi
        failure=provider
        while [ -d "$MODDIR" ] && [ ! -e "${MODDIR%/*}/disable" ] && [ ! -e "${MODDIR%/*}/remove" ] && [ ! -e "$ROOT/stop" ]; do
            [ "$(getprop init.svc_debug_pid.vendor.camera-provider)" = "$OL_PROVIDER" ] || break
            if [ -f "$ROOT/reload" ]; then failure=reload; break; fi
            if [ -n "$SCOPE_PID" ]; then kill -0 "$SCOPE_PID" 2>/dev/null || { failure=scope; break; }; fi
            sleep 5
        done
        requested || exit 0
    else
        failure=start-$?
    fi
    if [ "$failure" = reload ]; then
        rm -f "$ROOT/reload"
        if [ "$USE_CLASSIC:$USE_DCG" = 0:1 ]; then prior_dcg_only=1; fi
        detach_bridge reload || { final_state=error; exit 1; }
        attempt=1
        continue
    fi
    if [ "$prior_dcg_only:$USE_CLASSIC:$USE_DCG" = 1:1:1 ]; then
        echo "CLASSIC_FAILED reason=$failure; restoring previously active DCG16"
        rm -f "$MODDIR/enable-native"
        classic_failure=failed-$failure
        prior_dcg_only=0
        detach_bridge reload || { final_state=error; exit 1; }
        /system/bin/content call --user 0 --uri content://com.aurora.camera.compat.diagnostics --method BOOT --arg "Classic.$classic_failure" || :
        continue
    fi
    if [ "$USE_DCG" = 1 ]; then
        echo "DCG16_FAILED reason=$failure; restoring stock input"
        rm -f "$MODDIR/enable-dcg16"
        dcg_failure=failed-$failure
        feature_state dcg16 pending
        /system/bin/content call --user 0 --uri content://com.aurora.camera.compat.diagnostics --method BOOT --arg "DCG16.$dcg_failure" || :
        if requested; then
            detach_bridge reload || { final_state=error; exit 1; }
            attempt=1
            continue
        fi
        exit 1
    fi
    echo "CLASSIC_FAILED attempt=$attempt reason=$failure"
    if [ "$attempt" -ge 2 ]; then
        rm -f "$MODDIR/enable-native" || { final_state=error; exit 1; }
        final_state=failed-$failure
        exit 1
    fi
    show_fault_dialog retry
    detach_bridge || { final_state=error; exit 1; }
    attempt=$((attempt+1))
    sleep 2
done
