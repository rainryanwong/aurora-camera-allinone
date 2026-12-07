#!/system/bin/sh
set -eu

module=$(CDPATH='' cd -- "${0%/*}/.." && pwd)
MODDIR=$module
. "$module/root-compat.sh"
. "$module/mount-policy.sh"
mount_policy_load
camera=/data/user/0/com.android.camera/cache
editor=/data/user/0/com.miui.mediaeditor/cache

version() {
    dumpsys package "$1" | awk -F= '/^[[:space:]]+versionName=/ && !seen++ {print $2}'
}

process_start() {
    if [ -r "/proc/$1/stat" ]; then
        sed 's/^.*) //' "/proc/$1/stat" 2>/dev/null | awk '{print $20}'
    fi
}

scope() {
    journal=$1/aurora-hooks-$2.tsv
    package=$3
    process=$4
    installed=$5
    pids=$(pidof "$process" || :)
    state=stopped
    [ -z "$pids" ] || state=waiting
    if [ -z "$installed" ]; then state=missing; fi
    if [ -r "$journal" ]; then
        header=$(head -n 1 "$journal" | tr '\t' '|')
        IFS='|' read -r _ recorded_pid recorded_start recorded_boot recorded_version <<EOF
$header
EOF
        if [ -n "$installed" ] && [ "$recorded_pid" = "${pids%% *}" ] &&
            [ -n "$recorded_start" ] && [ "$recorded_start" = "$(process_start "$recorded_pid")" ] &&
            { [ -z "$recorded_boot" ] || [ "$recorded_boot" = "$boot" ]; }; then
            state=current
            if [ "$recorded_version" != "$installed" ]; then state=old; fi
        elif [ "$state" = stopped ]; then
            state=previous
        elif [ "$state" = waiting ]; then
            state=stale
        fi
    fi
    printf 'scope\t%s\t%s\t%s\t%s\t%s\t%s\n' "$2" "$state" "$process" "$pids" "$installed" "$package"
    if [ -r "$journal" ]; then
        cat "$journal"
    fi
}

check_mount() {
    group=$1
    source=$2
    target=$3
    logfile=$4
    staged=${5:-}
    case "$group" in
        fixed-hdr) policy=hdr;;
        natural-*|com.qti.tuned.*) policy=natural;;
        com.qti.sensormodule.*) policy=opengate;;
        *) policy=$group;;
    esac
    if ! mount_allowed "$policy"; then
        printf 'mount\t%s\tmanual-off\t%s\t%s\t%s\n' "$group" "$target" "$logfile" "$(mount_block_reason "$policy")"
        return
    fi
    if [ ! -f "$module/$source" ]; then
        state=skipped
    elif [ -n "$provider" ] && [ -r "/proc/$provider/root$target" ]; then
        mounted="/proc/$provider/root$target"
        if [ -n "$staged" ]; then
            if id=$(stat -Lc '%d:%i' "$staged") &&
                [ "$(stat -Lc '%d:%i' "$mounted")" = "$id" ] &&
                { [ "${6:-}" = bind ] ||
                    { visible_id=$(root_path_mount_id "$mounted") &&
                      awk -v id="$visible_id" -v t="$target" '$1==id && $5==t {ro=("," $6 "," ~ /,ro,/)} END {exit !ro}' "/proc/$provider/mountinfo"; }; }; then
                state=mounted
            else
                state=mount-error
            fi
        elif cmp -s "$module/$source" "$mounted"; then state=mounted
        else state=mount-error
        fi
    elif [ -n "$provider" ]; then
        state=mount-error
    else
        state=waiting
    fi
    printf 'mount\t%s\t%s\t%s\t%s\t%s\n' "$group" "$state" "$target" "$logfile" "${7:-}"
}

natural_status() {
    stage=/dev/aurora_natural/
    night_stage=/dev/aurora_natural_night/com.mi.node.aiasd.so
    if [ "${1:-}" = deep ]; then
        stage=
        night_stage=
    fi
    graph_source=natural-payload
    graph_reason=
    if grep -q '^FAILED: no matching patch for stock Natural graph selector:' "$module/natural-activation.log"; then
        graph_reason='当前系统的原色底层文件还没有匹配的补丁，本次启动已跳过原色。'
    elif grep -q '^natural_rollback_complete=1; camera recovered' "$module/natural-activation.log"; then
        graph_reason='原色挂载已撤回，相机服务已重新识别到镜头。'
    fi
    if grep -qx 'natural_graph_source=natural-os4' "$module/natural-activation.log"; then graph_source=natural-os4; fi
    check_mount 'natural-graph' "$graph_source/com.qti.feature2.gs.sm8650.so" '/odm/lib64/com.qti.feature2.gs.sm8650.so' natural-activation.log "${stage:+${stage}com.qti.feature2.gs.sm8650.so}" '' "$graph_reason"
    for tuning in "$module"/natural-payload/*.bin; do
        [ -f "$tuning" ] || continue
        name=${tuning##*/}
        tuning_source=natural-payload
        if [ "$name" = com.qti.tuned.aurora_semco_LYT900_wide.bin ] && grep -qx 'natural_main_source=natural-os4' "$module/natural-activation.log"; then
            tuning_source=natural-os4
        fi
        check_mount "$name" "$tuning_source/$name" "/odm/lib64/camera/$name" natural-activation.log "${stage:+$stage$name}"
    done
    check_mount 'natural-photo' 'natural-payload/com.xiaomi.plugin.offlinepostproc.so' '/odm/lib64/camera/plugins/com.xiaomi.plugin.offlinepostproc.so' natural-activation.log "${stage:+${stage}com.xiaomi.plugin.offlinepostproc.so}"
    if [ -f "$module/enable-natural-arcsoft-night" ] || ! mount_allowed night; then
        check_mount 'night' 'arcsoft-night-payload/com.mi.node.aiasd.so' '/odm/lib64/camera/components/com.mi.node.aiasd.so' arcsoft-night-activation.log "$night_stage"
    else
        printf 'mount\tnight\tskipped\t\tarcsoft-night-activation.log\n'
    fi
}

provider_pid() {
    ps -A -o PID,NAME | awk '$2 ~ /camera.provider/ && !seen++ {print $1}'
}

native_status() {
    provider=$(provider_pid)
    hdr_reason=
    hdr_log=mount.log
    case "$(sed -n 's/^fixed_hdr_health=//p' "$module/boot.log" 2>/dev/null)" in
        restored) hdr_reason='本次启动已撤回固定 HDR，相机服务已重新识别到镜头。';;
        recovery-unconfirmed) hdr_reason='已撤回固定 HDR，但相机服务尚未确认恢复。';;
        ownership-changed) hdr_reason='当前挂载归属已变化，未撤回其他来源的文件。';;
        unmount-failed) hdr_reason='固定 HDR 撤挂失败，请查看开机日志。';;
        unknown) hdr_reason='未取得明确的相机健康状态，已保留挂载。';;
    esac
    if [ -n "$hdr_reason" ]; then hdr_log=boot.log
    elif grep -qx 'fixed_hdr_error=prepare' "$module/mount.log"; then
        hdr_reason='无法从当前底层库生成固定 HDR 补丁，本次已跳过。'
    fi
    check_mount 'fixed-hdr' 'bin/odm-compat' '/odm/lib64/hw/camera.xiaomi.so' "$hdr_log" "$module/fixed-hdr.generated.so" '' "$hdr_reason"
    check_mount 'palette' 'payload/com.xiaomi.plugin.filter.so' '/odm/lib64/camera/plugins/com.xiaomi.plugin.filter.so' activation.log "$module/payload/com.xiaomi.plugin.filter.so" bind
    auth_reason=
    if [ -f "$module/auth239/mount_failed" ] && grep -Fq 'Standalone AUTHVignette is active' "$module/auth239/mount.log"; then
        auth_reason='检测到独立 Phoenix 暗角模块，Cam18 已跳过 AUTH 拍照滤镜挂载。'
    fi
    check_mount 'auth' 'auth239/payload/libMiPhotoFilter.so' '/odm/lib64/libMiPhotoFilter.so' auth239/formula-service.log "$module/auth239/payload/libMiPhotoFilter.so" bind "$auth_reason"
    classic_reason=
    classic_status=$(getprop sys.aurora.classic.enabled)
    if ! mount_allowed classic; then classic_status=manual-off; fi
    case "$classic_status" in
        manual-off) classic_state=manual-off; classic_reason=$(mount_block_reason classic);;
        1) classic_state=mounted ;;
        0) classic_state=off
            resident=$(getprop sys.aurora.classic.provider)
            if [ -n "$resident" ] && [ "$resident" = "$(getprop init.svc_debug_pid.vendor.camera-provider)" ]; then
                classic_state=standby
            fi ;;
        failed-scope) classic_state=start-error; classic_reason="未能建立新经典作用域标记" ;;
        failed-uid) classic_state=start-error; classic_reason="未取得相机 UID" ;;
        failed-service-*) classic_state=start-error; classic_reason="启动服务失败，退出码 ${classic_status##*-}" ;;
        failed-start-*) classic_state=start-error; classic_reason="准备或启动挂载失败，步骤码 ${classic_status##*-}"
            if [ "$classic_status" = failed-start-70 ] && [ -r "$module/classic/runtime/service.log" ]; then
                reason=$(tail -n 60 "$module/classic/runtime/service.log" | awk -f "$module/webroot/classic-reason.awk")
                if [ -n "$reason" ]; then
                    case "$reason" in
                        *" incompatible instructions at "*)
                            lib=${reason% incompatible instructions at *}
                            reason="${lib##*/} 在 ${reason##* at } 处的原内容与补丁预期不符" ;;
                        *"missing format vector comparison"*|*"missing HAL3 format comparison"*) reason="相机底层库未找到补丁所需的格式判断。 $reason" ;;
                    esac
                    classic_reason="$reason（步骤码 70）"
                fi
            fi ;;
        failed-dcg16) classic_state=start-error; classic_reason="DCG16 正在使用同一个多摄底层文件，本次已跳过新经典挂载。" ;;
        failed-provider) classic_state=start-error; classic_reason="相机服务发生变化，本模块未继续启用新经典。其他模块的挂载仍可能影响相机启动。" ;;
        error) classic_state=mount-error; classic_reason="未确认挂载已完全撤回" ;;
        *) classic_state=waiting ;;
    esac
    if [ "$classic_state" = start-error ] && [ ! -e "$module/classic/enable-native" ]; then
        classic_reason="$classic_reason 新徕卡经典已关闭，下次开机不会自动启用。"
    fi
    printf 'mount\tclassic-provider\t%s\t/odm/lib64/camera/plugins/com.xiaomi.plugin.auroraclassicnative.so\tclassic/runtime/service.log\t%s\n' "$classic_state" "$classic_reason"
    natural_status
    for sensor in "$module"/open-gate-sensors/*.bin; do
        [ -f "$sensor" ] || continue
        name=${sensor##*/}
        check_mount "$name" "open-gate-sensors/$name" "/odm/lib64/camera/$name" mount.log "$sensor"
    done
    if ! mount_allowed m3; then
        printf 'mount\tm3\tmanual-off\t/odm/lib64/camera/plugins\tmount.log\t%s\n' "$(mount_block_reason m3)"
        return
    fi
    if [ -n "$provider" ]; then
        if grep -q ' /odm/lib64/camera/plugins ' "/proc/$provider/mountinfo" &&
            grep -q ' /odm/etc/camera/xiaomi ' "/proc/$provider/mountinfo" &&
           root_check_m3_visibility "/proc/$provider/root" >/dev/null; then
            state=mounted
        else
            state=mount-error
        fi
    else
        state=waiting
    fi
    printf 'mount\tm3\t%s\t/odm/lib64/camera/plugins\tmount.log\n' "$state"
}

status() {
    boot=$(cat /proc/sys/kernel/random/boot_id)
    compat=$(version com.aurora.camera.compat)
    motion=$(version com.aurora.camera.livemotion)
    printf 'module\t%s\t%s\n' "$(sed -n 's/^version=//p' "$module/module.prop")" "$(date '+%Y-%m-%d %H:%M:%S')"
    printf 'softlight\t%s\n' "$(getprop sys.aurora.optional.softlight)"
    scope "$camera" compat com.aurora.camera.compat com.android.camera "$compat"
    scope "$camera" live-motion com.aurora.camera.livemotion com.android.camera "$motion"
    scope "$camera" m3-save com.prometheus.camera.m3v16save com.android.camera "$(version com.prometheus.camera.m3v16save)"
    editor_version=$(version com.miui.mediaeditor)
    if [ -z "$editor_version" ]; then compat=; fi
    scope "$editor" editor com.miui.mediaeditor com.miui.mediaeditor "$compat"
    scope "$editor" photo-editor com.miui.mediaeditor com.miui.mediaeditor:photo_editor "$compat"
    native_status
    preview=$(sh "$module/webroot/preview-diagnostics.sh" status)
    printf 'preview\t%s\n' "$preview"
}

camera_logs() {
    since=$(date -d "@$(($(date +%s) - 900))" '+%m-%d %H:%M:%S.000')
    pids=$({ pidof com.android.camera || :; ps -A -o PID,NAME |
        awk '$2 ~ /camera.provider|^cameraserver$/ {print $1}'; } | tr '\n' ' ')
    logcat -b main,system,crash -v threadtime -t "$since" -f "$scratch/raw.log"
    awk -v pids="$pids" '
        BEGIN {split(pids, ids); for (n in ids) if (ids[n] != "") wanted[ids[n]]=1}
        ($3 in wanted) || /Aurora|MiCam|MiVi|CamX|CameraService|Camera3|Camera2|CHI(USECASE|FEATURE)|Natural|com[.]android[.]camera|cameraserver|camera[.]provider/ {print}
    ' "$scratch/raw.log"
}

diagnostic_logs() {
    printf '[模块与 Hook 状态]\n'
    status
    printf '\n[Hook 与 LSPosed 日志]\n'
    logcat -b main,system,crash -v threadtime -d -s \
        AuroraHookDiagnostics:V AuroraCameraCompat:V AuroraEditor245:V AuroraLiveMotion:V \
        PhoenixM3:V AuroraAUTH239:V AuroraAUTH248:V AuroraNearRangeLens:V LSPosed-Bridge:V AndroidRuntime:E
    if [ -r /dev/aurora-preview-diagnostics/collector.log ]; then
        printf '\n[预览逐帧诊断]\n'
        tail -n 100 /dev/aurora-preview-diagnostics/collector.log
    fi
    for name in boot.log mount.log activation.log natural-activation.log arcsoft-night-activation.log \
        classic/runtime/service.log aux-relay.log auth239/mount.log auth239/formula-service.log; do
        if [ -r "$module/$name" ]; then
            printf '\n[%s]\n' "$name"
            tail -n 200 "$module/$name"
        fi
    done
    printf '\n[LSPosed 模块日志]\n'
    ls -t /data/adb/lspd/log/modules_*.log 2>/dev/null | sed -n '1,2p' |
        while IFS= read -r file; do
            tail -n 600 "$file" | grep -Ei 'Aurora|com.android.camera|com.miui.mediaeditor|exception|error|^[[:space:]]+at ' || :
        done
}

test_notification() {
    reply=$(content call --user 0 --uri content://com.aurora.camera.compat.diagnostics --method TEST 2>&1) || {
        printf '发送测试通知失败：%s\n' "$reply" >&2
        return 1
    }
    status=$(printf '%s\n' "$reply" | sed -n 's/.*[ {,]status=\([a-z]*\).*/\1/p')
    message=$(printf '%s\n' "$reply" | sed -n 's/.*[ {,]text=\([^,}]*\).*/\1/p')
    case "$status" in
        posted|permission|error) printf '%s\t%s\n' "$status" "$message" ;;
        *) printf '通知组件未返回有效状态：%s\n' "$reply" >&2; return 1 ;;
    esac
}

export_log() {
    download=/storage/emulated/0/Download
    mkdir -p "$download"
    umask 077
    scratch=$(mktemp -d /data/local/tmp/aurora-camera.XXXXXX)
    trap 'rm -f "$scratch/raw.log" "$scratch/result.log"; rmdir "$scratch"' EXIT
    trap 'exit 1' HUP INT TERM
    timestamp=$(date '+%Y%m%d-%H%M%S')
    output="$download/Aurora-$1-$timestamp-${scratch##*.}.log"
    {
        printf 'Aurora %s\n' "$1"
        date '+%Y-%m-%d %H:%M:%S %z'
        printf 'OS %s / %s\n\n' "$(getprop ro.build.version.incremental)" "$(getprop ro.product.device)"
        "$2"
    } > "$scratch/result.log"
    (umask 022; cp "$scratch/result.log" "$output")
    printf '%s\n' "$output"
}

case "${1:-}" in
    status) status ;;
    test-notification) test_notification ;;
    check-photo|verify-photo) exec sh "$module/webroot/classic-photo.sh" "$1" ;;
    verify-natural) provider=$(provider_pid); natural_status deep ;;
    save-camera) export_log Camera camera_logs ;;
    export-diagnostics) export_log Diagnostics diagnostic_logs ;;
    *) printf '%s\n' 'Unknown diagnostics operation' >&2; exit 2 ;;
esac
