# Sourced by customize.sh. Only user 0 is configured by the Cam18 installer.
phoenix_lsp() {
    CLASSPATH="$MODPATH/camera-lsp-setup.jar" /system/bin/app_process /system/bin CameraLspSetup "$@"
}

phoenix_root_dirs() {
    local id live staged dir
    for id in legend17u_14u_local phoenix_m3 phoenix_auth_vignette phoenix_natural_tuning; do
        live="/data/adb/modules/$id"
        staged="/data/adb/modules_update/$id"
        [ ! -e "$live/disable" ] && [ ! -e "$live/remove" ] || continue
        for dir in "$live" "$staged"; do
            [ -f "$dir/module.prop" ] && [ ! -e "$dir/disable" ] && [ ! -e "$dir/remove" ] || continue
            if grep -qx "id=$id" "$dir/module.prop" || grep -qx "id=$id$(printf '\r')" "$dir/module.prop"; then
                printf '%s\n' "$dir"
            fi
        done
    done
    return 0
}

phoenix_volume_key() (
    local work reader device type code value result
    work=$(mktemp -d "${TMPDIR:-/data/local/tmp}/cam18-keys.XXXXXXXX") || exit 2
    reader=
    trap 'if [ -n "$reader" ]; then kill "$reader" 2>/dev/null || :; wait "$reader" 2>/dev/null || :; fi; rm -f "$work/events"; rmdir "$work"' EXIT
    mkfifo "$work/events" || exit 2
    getevent -ql > "$work/events" &
    reader=$!
    result=2
    while read -r device type code value; do
        case "$type/$code/$value" in
            EV_KEY/KEY_VOLUMEUP/DOWN) result=0; break ;;
            EV_KEY/KEY_VOLUMEDOWN/DOWN) result=1; break ;;
        esac
    done < "$work/events"
    exit "$result"
)

phoenix_check_conflicts() {
    local active installed package dir key label
    PHOENIX_ROOT_CHANGED=
    PHOENIX_LSP_CHANGED=
    PHOENIX_ROOT=$(phoenix_root_dirs) || abort "无法读取 Phoenix Root 模块状态。"
    active=$(phoenix_lsp phoenix-list) || abort "无法读取 Phoenix 的 LSPosed 启用状态。"
    PHOENIX_LSP=
    if [ -n "$active" ]; then
        installed=$(cmd package list packages --user 0) || abort "无法核对已安装的 Phoenix LSP 模块。"
        for package in $active; do
            if printf '%s\n' "$installed" | grep -Fxq "package:$package"; then
                PHOENIX_LSP="$PHOENIX_LSP $package"
            fi
        done
    fi
    [ -n "$PHOENIX_ROOT$PHOENIX_LSP" ] || return 0
    ui_print "- 检测到已启用的 Phoenix 模块，与本整包冲突："
    for dir in $PHOENIX_ROOT; do
        label=$(sed -n 's/^name=//p' "$dir/module.prop" | tr -d '\r')
        ui_print "  Root  $label (${dir##*/})"
    done
    for package in $PHOENIX_LSP; do ui_print "  LSP   $package"; done
    ui_print "- 音量上：关闭以上模块并继续刷入，重启后生效。"
    ui_print "- 音量下：退出安装，保留原状态。"
    if phoenix_volume_key; then return 0; else key=$?; fi
    [ "$key" -ne 1 ] || abort "已按音量下，取消安装。"
    abort "无法读取音量键，已取消安装。"
}

phoenix_restore_conflicts() {
    local dir failed=0
    if [ -n "$PHOENIX_LSP_CHANGED" ]; then
        if phoenix_lsp phoenix-restore $PHOENIX_LSP_CHANGED >> "$MODPATH/install-audit.log"; then
            PHOENIX_LSP_CHANGED=
        else
            ui_print "! 恢复 Phoenix LSP 失败：$PHOENIX_LSP_CHANGED"
            failed=1
        fi
    fi
    for dir in $PHOENIX_ROOT_CHANGED; do
        if ! rm -f "$dir/disable"; then ui_print "! 恢复 Phoenix Root 失败：$dir"; failed=1; fi
    done
    [ "$failed" -ne 0 ] || PHOENIX_ROOT_CHANGED=
    return "$failed"
}

phoenix_disable_conflicts() {
    local dir
    for dir in $PHOENIX_ROOT; do
        [ -d "$dir" ] && [ ! -e "$dir/remove" ] && [ ! -e "$dir/disable" ] || continue
        if (set -C; : > "$dir/disable"); then
            PHOENIX_ROOT_CHANGED="$PHOENIX_ROOT_CHANGED $dir"
        else
            phoenix_restore_conflicts
            abort "停用 Phoenix Root 失败：$dir"
        fi
    done
    if [ -n "$PHOENIX_LSP" ]; then
        if ! PHOENIX_LSP_CHANGED=$(phoenix_lsp phoenix-disable $PHOENIX_LSP); then
            PHOENIX_LSP_CHANGED=
            phoenix_restore_conflicts
            abort "停用 Phoenix LSP 失败，已中断刷入。"
        fi
    fi
}
