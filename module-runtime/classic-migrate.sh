#!/system/bin/sh
# Called in customize.sh after extraction. Prefer the integrated setting on
# subsequent upgrades. Legacy manager flags determine the effective opt-in.
classic_inherit_setting() {
    local installed=/data/adb/modules/camera68_aurora_allinone
    local standalone=/data/adb/modules/aurora_classic_provider
    if [ -d "$installed/classic" ]; then
        if [ -f "$installed/classic/enable-dcg16" ]; then
            touch "$MODPATH/classic/enable-dcg16" || return 1
        fi
        [ -f "$installed/classic/enable-native" ] || return 0
    else
        [ -f "$standalone/enable-native" ] && [ ! -e "$standalone/disable" ] &&
            [ ! -e "$standalone/remove" ] || return 0
    fi
    touch "$MODPATH/classic/enable-native"
}

classic_retire_provider() {
    local old
    CLASSIC_CHANGED=
    for old in /data/adb/modules/aurora_classic_provider /data/adb/modules_update/aurora_classic_provider; do
        [ -d "$old" ] || continue
        [ ! -e "$old/disable" ] || continue
        touch "$old/disable" || return 1
        CLASSIC_CHANGED="$CLASSIC_CHANGED $old"
    done
    return 0
}

classic_restore_provider() {
    local old
    for old in ${CLASSIC_CHANGED:-}; do rm -f "$old/disable" || return 1; done
}
