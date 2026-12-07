# Sourced by the early mount and the post-boot recovery in the same boot.
hdr_target=/odm/lib64/hw/camera.xiaomi.so
hdr_stage="$MODDIR/fixed-hdr.generated.so"

hdr_owned() {
    [ -n "$1" ] && [ "$(root_mount_id "$hdr_target")" = "$1" ] &&
        root_same_file "$hdr_stage" "$hdr_target"
}

hdr_activate() {
    local attempt=1 id
    [ -z "$(root_mount_id "$hdr_target")" ] || { echo 'fixed_hdr_error=target already mounted'; return 1; }
    "$MODDIR/bin/odm-compat" fixed-hdr "$hdr_target" "$hdr_stage.new" || { echo 'fixed_hdr_error=prepare'; return 1; }
    chmod 0644 "$hdr_stage.new" && chcon u:object_r:vendor_file:s0 "$hdr_stage.new" &&
        mv -f "$hdr_stage.new" "$hdr_stage" || { echo 'fixed_hdr_error=stage'; return 1; }
    while :; do
        if "$BB" mount -o bind "$hdr_stage" "$hdr_target"; then
            id=$(root_mount_id "$hdr_target")
            hdr_owned "$id" || { echo 'fixed_hdr_error=unconfirmed ownership'; return 1; }
            if "$BB" mount -o remount,bind,ro "$hdr_target"; then
                echo "fixed_hdr_mount_id=$id"
                echo 'fixed_hdr_mount=active'
                return 0
            fi
            hdr_owned "$id" && "$BB" umount "$hdr_target" || { echo 'fixed_hdr_error=rollback'; return 1; }
        fi
        [ "$attempt" = 1 ] && [ -z "$(root_mount_id "$hdr_target")" ] &&
            [ -z "$(pidof vendor.qti.camera.provider-service_64)" ] || { echo 'fixed_hdr_error=bind or read-only'; return 1; }
        attempt=2
        echo 'fixed_hdr_retry=1'
    done
}

# 0 no action, 1 rolled back and recovered, 2 camera recovery unconfirmed.
hdr_check() {
    local id
    provider_boot_health && return 0
    [ "$?" = 1 ] || { echo 'fixed_hdr_health=unknown'; return 0; }
    . "$MODDIR/fault-dialog.sh"
    show_fault_dialog hdr-rollback
    id=$(sed -n 's/^fixed_hdr_mount_id=//p' "$MODDIR/mount.log")
    hdr_owned "$id" || { echo 'fixed_hdr_health=ownership-changed'; return 2; }
    "$BB" umount "$hdr_target" || { echo 'fixed_hdr_health=unmount-failed'; return 2; }
    if restart_and_check; then
        echo 'fixed_hdr_health=restored'
        return 1
    fi
    echo 'fixed_hdr_health=recovery-unconfirmed'
    return 2
}
