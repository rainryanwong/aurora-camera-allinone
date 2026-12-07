#!/system/bin/sh
# Called only for a DCG profile; keep stock files and third-party overlays intact.
DCG_PROPERTY=persist.vendor.camera.LYT900.DCG1_16
DCG_STATE=sys.aurora.dcg16.enabled
DCG_PAYLOAD=$ROOT/dcg16-os402.so
DCG_PROPERTY_OWNED=0
dcg_hash() {
    sha256sum "$1" | cut -d' ' -f1
}
dcg_prepare() {
    local hardware=/odm/lib64/camera
    . "${MODDIR%/*}/root-compat.sh" || return 81
    root_init || return 81
    DCG_RESETPROP=${BB%/*}/resetprop
    [ -x "$DCG_RESETPROP" ] || DCG_RESETPROP=$(command -v resetprop) || return 81
    local mount_id
    mount_id=$(root_path_mount_id "$OL_OVERRIDE") || return 82
    awk -v id="$mount_id" '$1==id && $4=="/" && $5=="/odm" {ok=1} END {exit !ok}' /proc/self/mountinfo || return 82
    [ "$(dcg_hash "$OL_OVERRIDE")" = ee2bd05ad7b7b66df5c54104afbf0052d98ffcea15518ac559455f433f8c4344 ] || return 83
    [ "$(dcg_hash "$hardware/com.qti.sensor.aurora_semco_LYT900_wide.so")" = 1cc937f19ca276d044f0c0581e6013020142eebbd6350e5841642f18561f946b ] || return 83
    case "$(dcg_hash "$hardware/com.qti.sensormodule.aurora_semco_LYT900_wide.bin")" in
        662e78bb04e0cc1679c1792d093c83ea1088e1c6c8311d4feaa114f505510ffb|42cdc7ddf691b5c667996c64a70f2baa7894362b37e7e3f7001919aa13f1bf01) ;;
        *) return 83;;
    esac
    [ "$(dcg_hash "$DCG_PAYLOAD")" = 395ed12b3fc61a2eb76830f89a89bef2727f6e30a1d116d25465e655149b323b ] || return 84
    DCG_PRIOR=$(getprop "$DCG_PROPERTY")
    case "$DCG_PRIOR" in ''|0) ;; *) return 82;; esac
}
dcg_enable_property() {
    DCG_PROPERTY_OWNED=1
    "$DCG_RESETPROP" -n "$DCG_PROPERTY" 1 && [ "$(getprop "$DCG_PROPERTY")" = 1 ]
}
dcg_restore_property() {
    [ "$DCG_PROPERTY_OWNED" = 1 ] || return 0
    if [ "$(getprop "$DCG_PROPERTY")" = 1 ]; then
        if [ -z "$DCG_PRIOR" ]; then "$DCG_RESETPROP" -n --delete "$DCG_PROPERTY" || return 1
        else "$DCG_RESETPROP" -n "$DCG_PROPERTY" "$DCG_PRIOR" || return 1
        fi
        [ "$(getprop "$DCG_PROPERTY")" = "$DCG_PRIOR" ] || return 1
    fi
    DCG_PROPERTY_OWNED=0
}
