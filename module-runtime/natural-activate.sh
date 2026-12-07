#!/system/bin/sh
MODDIR=${0%/*}
exec >>"$MODDIR/natural-activation.log" 2>&1
fail() { echo "FAILED: $*"; exit 1; }
target_for() {
  case "$1" in
    com.qti.feature2.gs.sm8650.so) printf '/odm/lib64/%s' "$1" ;;
    com.qti.tuned.aurora_semco_LYT900_wide.bin|com.qti.tuned.aurora_semco_imx858_ultra.bin|com.qti.tuned.aurora_ofilm_imx858_tele3x.bin|com.qti.tuned.aurora_semco_imx858_tele5x.bin) printf '/odm/lib64/camera/%s' "$1" ;;
    com.xiaomi.plugin.offlinepostproc.so) printf '/odm/lib64/camera/plugins/%s' "$1" ;;
    *) return 1 ;;
  esac
}
[ ! -e "$MODDIR/disable" ] && [ ! -e "$MODDIR/remove" ] || exit 0
[ "$(getprop ro.product.odm.device)" = aurora ] || fail 'not aurora'
. "$MODDIR/root-compat.sh" || fail 'root helper missing'
root_init || fail 'root tools unavailable'
root_require_applets mount umount awk || fail 'mount tools missing'
root_log_context
STAGE=/dev/aurora_natural
. "$MODDIR/provider-health.sh" || exit 1
if [ "${1:-}" = check ]; then
  [ -s "$STAGE/.committed" ] || exit 0
  # Boot service checks once, after Android reports boot complete.
  provider_boot_health && { echo 'natural_provider=healthy'; exit 0; }
  [ "$?" = 1 ] || { echo 'natural_provider=unknown; no recovery requested'; exit 0; }
  . "$MODDIR/fault-dialog.sh"
  show_fault_dialog natural-rollback
  if [ -s "$STAGE/.open-gate" ]; then
    open_rc=0
    /system/bin/sh "$MODDIR/open-gate-activate.sh" rollback || open_rc=$?
    [ "$open_rc" = 0 ] || echo 'Open Gate restore incomplete; checking remaining Natural mounts'
    if [ "$open_rc" != 2 ] && restart_and_check; then echo 'open_gate=rollback-requested; Natural retained; camera recovered'; exit 1; fi
  fi
  rollback_ok=1
  changed=0
  while read -r id name; do
    target=$(target_for "$name") || fail 'invalid rollback entry'
    if [ "$(root_mount_id "$target")" != "$id" ] || ! root_same_file "$STAGE/$name" "$target"; then
      echo "ROLLBACK SKIPPED: ownership changed: $target"
      rollback_ok=0
    elif "$BB" umount "$target"; then
      changed=1
    else
      echo "ROLLBACK FAILED: $target"
      rollback_ok=0
    fi
  done < "$STAGE/.committed"
  if [ "$rollback_ok" = 1 ]; then rm -f "$STAGE/.committed"; fi
  if [ "$changed" = 1 ] && restart_and_check; then
    echo "natural_rollback_complete=$rollback_ok; camera recovered"
    exit 1
  fi
  echo "FAILED: natural_rollback_complete=$rollback_ok; camera availability unconfirmed"; exit 2
fi
[ -z "$(pidof vendor.qti.camera.provider-service_64)" ] || fail 'provider already started; no live replacement'
COUNT=0
while read -r name stock expected; do
  target_for "$name" >/dev/null || fail 'unknown file list entry'
  COUNT=$((COUNT+1))
done < "$MODDIR/natural-files.list"
[ "$COUNT" = 6 ] || fail 'expected exactly 6 Natural files'
[ ! -e "$STAGE" ] || fail 'stage exists; refusing stacked activation'
mkdir "$STAGE" || fail 'create stage'
OWNED=
COMMITTED=0
cleanup() {
  [ "$COMMITTED" = 0 ] || return 0
  rollback_ok=1
  for pair in $OWNED; do
    target=${pair%:*}; id=${pair##*:}
    if [ "$(root_mount_id "$target")" = "$id" ] && root_same_file "$STAGE/${target##*/}" "$target"; then
      "$BB" umount "$target" || { rollback_ok=0; echo "ROLLBACK FAILED: $target"; }
    else
      rollback_ok=0
      echo "ROLLBACK SKIPPED: ownership changed: $target"
    fi
  done
  [ "$rollback_ok" = 1 ] || return
  while read -r name stock expected; do
    target_for "$name" >/dev/null || continue
    rm -f "$STAGE/$name"
  done < "$MODDIR/natural-files.list"
  rm -f "$STAGE/.mounting"
  rmdir "$STAGE" || echo 'Could not remove Natural stage'
}
trap cleanup EXIT
trap 'exit 1' HUP INT TERM
chmod 0755 "$STAGE" || fail 'stage permissions'
chcon u:object_r:vendor_file:s0 "$STAGE" || fail 'stage context'
graph=com.qti.feature2.gs.sm8650.so
os=$(getprop ro.mi.os.version.code)
build_id=$(readelf -n "$(target_for "$graph")" | "$BB" awk '/NT_GNU_BUILD_ID|Build ID:/ && $NF ~ /^[0-9A-Fa-f]+$/ {print tolower($NF); exit}')
case "$build_id:$os" in
  6d50ce41867c4843cf538c757a476a90:*) graph_dir=natural-os4;;
  adfc15e30f9368c1fe4643dbc6a65198:*) graph_dir=natural-payload;;
  *) echo "FAILED: no matching patch for stock Natural graph selector: $build_id (OS$os)"; exit 20;;
esac
echo "natural_graph_source=$graph_dir"
while read -r name stock expected; do
  source="$MODDIR/natural-payload/$name"
  if [ "$name" = "$graph" ]; then source="$MODDIR/$graph_dir/$name"; fi
  if [ "$name" = com.qti.tuned.aurora_semco_LYT900_wide.bin ] && [ "$(getprop ro.mi.os.version.code)" = 4 ]; then
    source="$MODDIR/natural-os4/$name"
    echo 'natural_main_source=natural-os4'
  fi
  cp "$source" "$STAGE/$name" || fail "stage $name"
  chmod 0644 "$STAGE/$name" || fail 'file permissions'
  chcon u:object_r:vendor_file:s0 "$STAGE/$name" || fail 'file context'
done < "$MODDIR/natural-files.list"
[ -z "$(pidof vendor.qti.camera.provider-service_64)" ] || fail 'provider started while staging; no mounts applied'
# Mount the tuning before the preview and post-processing libraries.
while read -r name stock expected; do
  [ -z "$(pidof vendor.qti.camera.provider-service_64)" ] || fail 'provider started before activation finished'
  target=$(target_for "$name") || fail 'invalid activation target'
  before=$(root_mount_id "$target")
  "$BB" mount -o bind "$STAGE/$name" "$target" || fail "bind $name"
  id=$(root_mount_id "$target")
  [ -n "$id" ] && [ "$id" != "$before" ] || fail 'missing new mount'
  OWNED="$target:$id $OWNED"
  echo "$id $name" >> "$STAGE/.mounting" || fail "record mount: $name"
  "$MODDIR/bin/natural-remount-ro" "$target" || fail 'readonly remount'
  staged_id=$(stat -Lc '%d:%i' "$STAGE/$name") || fail "staged identity: $name"
  [ "$(stat -Lc '%d:%i' "$target")" = "$staged_id" ] || fail "mounted identity: $name"
  "$BB" awk -v t="$target" '$5==t {n=split($6,a,","); for(i=1;i<=n;i++) if(a[i]=="ro") ok=1} END {exit !ok}' /proc/self/mountinfo || fail 'mount not readonly'
done < "$MODDIR/natural-files.list"
[ -z "$(pidof vendor.qti.camera.provider-service_64)" ] || fail 'provider started before commit'
mv "$STAGE/.mounting" "$STAGE/.committed" || fail "commit mount record"
COMMITTED=1
echo 'natural_tuning=active'
