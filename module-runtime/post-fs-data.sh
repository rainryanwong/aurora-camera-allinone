#!/system/bin/sh
MODDIR=${0%/*}
exec >"$MODDIR/mount.log" 2>&1
fail() { echo "ERROR: $*"; exit 1; }
[ ! -f "$MODDIR/disable" ] && [ ! -f "$MODDIR/remove" ] || exit 0
. "$MODDIR/root-compat.sh" || fail "root compatibility helper missing"
root_init || fail "root manager tools unavailable"
root_log_context

hdr_target=/odm/lib64/hw/camera.xiaomi.so
hdr_stage="$MODDIR/fixed-hdr.generated.so"
if ! "$MODDIR/bin/odm-compat" fixed-hdr "$hdr_target" "$hdr_stage.new"; then
    echo "fixed_hdr_mount=failed: prepare (see preceding error)"
elif ! chmod 0644 "$hdr_stage.new" || ! chcon u:object_r:vendor_file:s0 "$hdr_stage.new" || ! mv -f "$hdr_stage.new" "$hdr_stage"; then
    echo "fixed_hdr_mount=failed: stage"
elif "$BB" mount -o bind "$hdr_stage" "$hdr_target"; then
    if "$BB" mount -o remount,bind,ro "$hdr_target"; then
        echo "fixed_hdr_mount=active"
    else
        echo "fixed_hdr_mount=failed: read-only remount"
        "$BB" umount "$hdr_target" || echo "fixed_hdr_mount=failed: rollback"
    fi
else
    echo "fixed_hdr_mount=failed: bind"
fi

# Isolate M3 failures so the independent early activators still run.
mount_m3() (
root_require_applets mount umount awk || fail "required mount tools unavailable"
echo "m3_mount_begin_uptime=$(cat /proc/uptime)"
AUX=/data/vendor/camera/offlinelog/phoenix_m3_aux
mkdir -p "$AUX" || fail "create aux staging"
chown 1047:1005 "$AUX" || fail "own aux staging"
chmod 0700 "$AUX" || fail "protect aux staging"
chcon u:object_r:vendor_camera_data_file:s0 "$AUX" || fail "label aux staging"
[ "$(getprop ro.product.odm.device)" = aurora ] || fail "not aurora"
[ ! -e /odm/lib64/camera/plugins/libM9PhotoFilter.so ] || fail "M9 native filename collision"
[ ! -e /odm/lib64/camera/plugins/com.xiaomi.plugin.m3style.so ] || fail "M3 style already mounted"
DATA_DEVICE=$(/system/bin/stat -c %d "$MODDIR") || fail "read module device"
MERGE=/dev/phoenix_m3
[ ! -e "$MERGE" ] || fail "M3 merge already exists in this boot"
M3_GRAPHS="$MERGE/graphs"
mkdir -p "$M3_GRAPHS" || fail "create graph stage"
CAMERA_GRAPHS=/odm/etc/camera/xiaomi
for name in leicasnapshot.json normalsnapshot.json satsnapshot.json; do
    "$MODDIR/bin/odm-compat" m3-graph "$CAMERA_GRAPHS/$name" "$M3_GRAPHS/$name" ||
        fail "incompatible M3 graph: $name"
    chmod 0644 "$M3_GRAPHS/$name" || fail "graph permissions: $name"
    chcon u:object_r:vendor_configs_file:s0 "$M3_GRAPHS/$name" || fail "graph context: $name"
done

bind_entry() {
    local src="$1" dst="$2" item
    if [ -L "$src" ]; then
        cp -a "$src" "$dst" || fail "copy symlink $src"
    elif [ -d "$src" ]; then
        mkdir -p "$dst" || fail "mkdir $dst"
        if [ "$(/system/bin/stat -c %d "$src")" = "$DATA_DEVICE" ]; then
            chcon "$(/system/bin/stat -c %C "$src")" "$dst" || fail "label $dst"
            for item in "$src"/*; do
                [ -e "$item" ] || [ -L "$item" ] || continue
                bind_entry "$item" "$dst/${item##*/}"
            done
        else
            "$BB" mount -o rbind "$src" "$dst" || fail "bind directory $src"
        fi
    elif [ "$(/system/bin/stat -c %d "$src")" = "$DATA_DEVICE" ]; then
        # App mount isolation removes data-backed file binds. Materialize these
        # static assets so that the merged directory never exposes empty stubs.
        cp -p "$src" "$dst" || fail "copy static overlay $src"
        chcon "$(/system/bin/stat -c %C "$src")" "$dst" || fail "label $dst"
    else
        : >"$dst" || fail "create mount point $dst"
        "$BB" mount -o bind "$src" "$dst" || fail "bind file $src"
    fi
}

merge_tree() {
    local src="$1" lower="$2" merged="$3" generated="${4:-}" entry name
    mkdir -p "$merged" || fail "create $merged"
    chcon "$(/system/bin/stat -c %C "$lower")" "$merged" || fail "label $merged"
    for entry in "$lower"/*; do
        [ -e "$entry" ] || [ -L "$entry" ] || continue
        name=${entry##*/}
        if [ -n "$generated" ] && [ -f "$generated/$name" ]; then
            bind_entry "$generated/$name" "$merged/$name"
        elif [ -e "$src/$name" ] || [ -L "$src/$name" ]; then
            if [ -d "$entry" ] && [ ! -L "$entry" ] && [ -d "$src/$name" ]; then
                merge_tree "$src/$name" "$entry" "$merged/$name"
            else
                bind_entry "$src/$name" "$merged/$name"
            fi
        else
            bind_entry "$entry" "$merged/$name"
        fi
    done
    for entry in "$src"/*; do
        [ -e "$entry" ] || [ -L "$entry" ] || continue
        name=${entry##*/}
        if [ ! -e "$lower/$name" ] && [ ! -L "$lower/$name" ]; then
            bind_entry "$entry" "$merged/$name"
        fi
    done
}

chcon -R u:object_r:vendor_configs_file:s0 "$MODDIR/payload/odm/etc/camera" || fail "label assets"
chcon -R u:object_r:vendor_file:s0 "$MODDIR/payload/odm/lib64" || fail "label libraries"
merge_tree "$MODDIR/payload/odm/etc/camera/xiaomi" "$CAMERA_GRAPHS" "$MERGE/xiaomi" "$M3_GRAPHS"
merge_tree "$MODDIR/payload/odm/lib64/camera/plugins" /odm/lib64/camera/plugins "$MERGE/plugins"
config_id=
plugin_id=
rollback_m3() {
    root_unmount_owned /odm/lib64/camera/plugins "$plugin_id" -l /odm/lib64/camera/plugins ||
        echo 'ROLLBACK FAILED: M3 plugins'
    root_unmount_owned "$CAMERA_GRAPHS" "$config_id" -l "$CAMERA_GRAPHS" ||
        echo 'ROLLBACK FAILED: M3 graphs'
}
trap rollback_m3 EXIT
trap 'exit 1' HUP INT TERM
"$BB" mount -o rbind "$MERGE/xiaomi" /odm/etc/camera/xiaomi || fail "activate camera assets"
config_id=$(root_mount_id "$CAMERA_GRAPHS")
"$BB" mount -o rbind "$MERGE/plugins" /odm/lib64/camera/plugins || fail "activate plugins"
plugin_id=$(root_mount_id /odm/lib64/camera/plugins)
root_check_m3_visibility || fail "M3 mount verification failed"
trap - EXIT HUP INT TERM
echo "m3_mount_end_uptime=$(cat /proc/uptime)"
echo "M3 ODM graphs, plugins and assets mounted"

)
M3_RC=0
mount_m3 || M3_RC=$?
echo "m3_activation_exit=$M3_RC"

# Load NaturalTuning selection before provider startup.
NATURAL_RC=0
/system/bin/sh "$MODDIR/natural-activate.sh" || NATURAL_RC=$?
echo "natural_activation_exit=$NATURAL_RC; details: $MODDIR/natural-activation.log"


if [ "$NATURAL_RC" = 0 ]; then
    OPEN_GATE_RC=0
    /system/bin/sh "$MODDIR/open-gate-activate.sh" || OPEN_GATE_RC=$?
    echo "open_gate_activation_exit=$OPEN_GATE_RC"
fi
# Natural night exposure input compatibility.
ARCSOFT_NIGHT_RC=0
/system/bin/sh "$MODDIR/arcsoft-night-activate.sh" || ARCSOFT_NIGHT_RC=$?
echo "arcsoft_night_activation_exit=$ARCSOFT_NIGHT_RC; details: $MODDIR/arcsoft-night-activation.log"

# AUTHVignette: explicitly authorized native exception, independent status.
AUTH239_RC=0
/system/bin/sh "$MODDIR/auth239/post-fs-data.sh" || AUTH239_RC=$?
echo "auth239_activation_exit=$AUTH239_RC; details: auth239/mount.log"
