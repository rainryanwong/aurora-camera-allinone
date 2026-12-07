#!/system/bin/sh
set -eu
MODDIR=${0%/*}
. "$MODDIR/root-compat.sh"
# post-fs-data.sh has already selected and exported BB.
stage=/dev/aurora_natural
if [ "${1:-}" = rollback ]; then
    [ -s "$stage/.open-gate" ] || exit 0
    rc=0
    changed=0
    while read -r id name; do
        target=/odm/lib64/camera/$name
        if [ "$(root_mount_id "$target")" = "$id" ] &&
           root_same_file "$MODDIR/open-gate-sensors/$name" "$target"; then
            if "$BB" umount "$target"; then changed=1; else rc=1; fi
        else
            echo "Open Gate rollback skipped: ownership changed: $target"
            rc=1
        fi
    done < "$stage/.open-gate"
    [ "$changed" = 1 ] || exit 2
    [ "$rc" = 0 ] || exit 1
    rm -f "$stage/.open-gate"
    exit 0
fi
[ ! -e "$stage/.open-gate" ] || exit 1
owned=
rollback() {
    for target in $owned; do
        if root_same_file "$MODDIR/open-gate-sensors/${target##*/}" "$target"; then
            "$BB" umount "$target" || echo "Open Gate rollback failed: $target"
        fi
    done
    rm -f "$stage/.open-gate.tmp"
}
trap rollback EXIT
trap 'exit 1' HUP INT TERM
require_provider_stopped() {
    [ -z "$(pidof vendor.qti.camera.provider-service_64)" ] || {
        echo "Open Gate: provider already started; keeping previous sensor files"
        return 1
    }
}
for source in "$MODDIR"/open-gate-sensors/*.bin; do
    require_provider_stopped
    target=/odm/lib64/camera/${source##*/}
    "$BB" mount -o bind "$source" "$target"
    owned="$target $owned"
    id=$(root_mount_id "$target")
    [ -n "$id" ]
    printf '%s %s\n' "$id" "${target##*/}" >> "$stage/.open-gate.tmp"
    "$MODDIR/bin/natural-remount-ro" "$target"
done
require_provider_stopped
mv "$stage/.open-gate.tmp" "$stage/.open-gate"
trap - EXIT HUP INT TERM
