#!/system/bin/sh
# Sourced into the module supervisor: cleanup functions stay in memory even
# if the manager removes the module directory. Never writes original vendor files.
OL_ACTIVE=0
OL_PLUGINS=/odm/lib64/camera/plugins
OL_JPEG=$OL_PLUGINS/com.xiaomi.plugin.jpegrAggr.so
OL_LDC=$OL_PLUGINS/com.xiaomi.plugin.ldc.so
OL_STYLE=$OL_PLUGINS/com.xiaomi.plugin.auroraclassicnative.so
OL_SDK=$OL_PLUGINS/.aurora-native
OL_STYLE_ID=
OL_SDK_ID=
OL_OVERRIDE=/odm/lib64/hw/com.qti.chi.override.so
OL_PLATFORM=/odm/lib64/hw/camera.qcom.sm8650.so
OL_GRAPH=/odm/etc/camera/xiaomi/satsnapshot.json
OL_LEICA=/odm/etc/camera/xiaomi/leicasnapshot.json
OL_MANUAL=/odm/etc/camera/xiaomi/manualsnapshot.json
OL_NIGHT=/odm/etc/camera/xiaomi/rearsupernightsnapshot.json
OL_CLIENT=/odm/lib64/libofflinefeatureintf.so
OL_SESSION=$ROOT/overlay-session
# The activity service cannot receive the worker's module log file descriptors.
# Keep both Binder output descriptors on a pipe, then log any diagnostic here.
overlay_stop_camera() {
 local message status=0
 message=$(am force-stop com.android.camera 2>&1) || status=$?
 if [ -n "$message" ] || [ "$status" -ne 0 ]; then
  printf 'CAMERA_FORCE_STOP rc=%s %s\n' "$status" "$message"
 fi
 return "$status"
}
overlay_detached() {
 awk -v prefix="${OL_SESSION#/data}/" 'index($4,prefix)==1 {found=1} END {exit !(NR && !found)}' /proc/self/mountinfo
}
overlay_unmountable() {
 # A later bind at the same path, or a child mount, belongs to its own owner.
 awk -v target="$1" -v prefix="${OL_SESSION#/data}/" '
  NR==FNR {if ($1=="mnt_id:") id=$2; next}
  $1==id && $5==target && index($4,prefix)==1 {owned=1}
  $2==id {child=1}
  END {exit !(owned && !child)}' /proc/self/fdinfo/7 /proc/self/mountinfo 7<"$1"
}
overlay_prepare_session() {
 local previous_boot
 if [ -e "$OL_SESSION" ]; then
  [ -d "$OL_SESSION" ] && [ ! -L "$OL_SESSION" ] && [ -f "$OL_SESSION/.boot-id" ] || return 62
  read -r previous_boot < "$OL_SESSION/.boot-id" || return 62
  [ -n "$previous_boot" ] && [ "$previous_boot" != "$1" ] || return 62
  overlay_detached || return 62
  rm -rf "$OL_SESSION" || return 63
 fi
 mkdir "$OL_SESSION" || return 63
 OL_CREATED=1
 echo "$1" > "$OL_SESSION/.boot-id" || return 63
 chmod 755 "$OL_SESSION" || return 63
}
overlay_start() {
 [ "$(readlink /proc/self/ns/mnt)" = "$(readlink /proc/1/ns/mnt)" ] || return 51
 local boot
 boot=$(cat /proc/sys/kernel/random/boot_id) || return 63
 overlay_prepare_session "$boot" || return $?
 local chi_input=$OL_OVERRIDE
 if [ "${USE_DCG:-0}" = 1 ]; then
  dcg_prepare || return $?
  chi_input=$DCG_PAYLOAD
 fi
 if [ "${USE_CLASSIC:-1}" = 0 ]; then
  local out="$OL_SESSION/com.qti.chi.override.p010port.so"
  cp "$chi_input" "$out" && chmod 644 "$out" && chcon "$(ls -Z "$OL_OVERRIDE" | awk '{print $1}')" "$out" || return 75
  overlay_stop_camera || return 74
  OL_ACTIVE=1
  mount --bind "$out" "$OL_OVERRIDE" || return 75
  overlay_activate_provider
  return $?
 fi
 cp -R "$ROOT/.aurora-native" "$OL_SESSION/sdk" || return 64
 cp "$OL_JPEG" "$OL_SESSION/sdk/.aurora-original-jpegr.bin" || return 65
 cp "$ROOT/native/.aurora-engine.bin" "$ROOT/native/binding_proxy.so" "$OL_SESSION/sdk/" || return 66
 cp "$ROOT/native/${OL_JPEG##*/}" "$ROOT/native/${OL_STYLE##*/}" "$OL_SESSION/" || return 67
 local prepare_since prepare_pid prepare_reason
 prepare_since=$(date '+%m-%d %H:%M:%S.000')
 CLASSPATH="$ROOT/overlay-prepare.dex" app_process /system/bin OverlayPrepare \
  "$ROOT/native" "$OL_SESSION" "$chi_input" "$OL_PLATFORM" "$OL_CLIENT" "$OL_GRAPH" "$OL_LEICA" "$OL_NIGHT" "$OL_MANUAL" &
 prepare_pid=$!
 if ! wait "$prepare_pid"; then
  prepare_reason=$(logcat -b crash -d -T "$prepare_since" --pid="$prepare_pid" -v raw AndroidRuntime:E '*:S' 2>/dev/null |
   awk '/^[[:alnum:]_.$]+(Exception|Error): / && !reason { reason=$0 } END {print reason}')
  [ -z "$prepare_reason" ] || printf 'CLASSIC_PREPARE_REASON %s\n' "$prepare_reason"
  return 70
 fi
 if [ "${USE_DCG:-0}" = 1 ]; then
  [ "$(dcg_hash "$OL_SESSION/com.qti.chi.override.p010port.so")" = 63808ff59824eb8ce4edfcfe71b1f97869ed4e1c208917cebbc6edebbe3e6bf0 ] || return 84
 fi
 local context
 context=$(ls -Z "$OL_JPEG" | awk '{print $1}')
 chmod 755 "$OL_SESSION/sdk" || return 68
 find "$OL_SESSION/sdk" -type f -exec chmod 644 {} + || return 68
 chcon -R "$context" "$OL_SESSION/sdk" || return 69
 for n in "${OL_JPEG##*/}" "${OL_STYLE##*/}" "${OL_LDC##*/}"; do
  [ -f "$OL_SESSION/$n" ] || continue
  chmod 644 "$OL_SESSION/$n" && chcon "$context" "$OL_SESSION/$n" || return 69
 done
 chmod 644 "$OL_SESSION"/com.qti.chi.override.p010port.so "$OL_SESSION"/camera.qcom.sm8650.ipetrigger.so \
  "$OL_SESSION"/libofflinefeatureintf.color.so || return 70
 chcon "$(ls -Z "$OL_OVERRIDE" | awk '{print $1}')" "$OL_SESSION/com.qti.chi.override.p010port.so" || return 71
 chcon "$(ls -Z "$OL_PLATFORM" | awk '{print $1}')" "$OL_SESSION/camera.qcom.sm8650.ipetrigger.so" || return 72


 chcon "$(ls -Z "$OL_CLIENT" | awk '{print $1}')" "$OL_SESSION/libofflinefeatureintf.color.so" || return 73
 # Only the two new names need mount points in the existing merged directory.
 # mkdir and hard-link creation fail on collisions and never replace an existing entry.
 mkdir "$OL_SDK" || return 74
 OL_SDK_ID=$(stat -c '%d:%i' "$OL_SDK") || return 74
 : > "$OL_SDK/style-anchor" || return 74
 ln -T "$OL_SDK/style-anchor" "$OL_STYLE" || return 74
 OL_STYLE_ID=$(stat -c '%d:%i' "$OL_SDK/style-anchor") || return 74
 overlay_stop_camera || return 74
 OL_ACTIVE=1
 mount --bind "$OL_SESSION/libofflinefeatureintf.color.so" "$OL_CLIENT" || return 74
 mount --bind "$OL_SESSION/sdk" "$OL_SDK" || return 74
 mount --bind "$OL_SESSION/${OL_STYLE##*/}" "$OL_STYLE" || return 74
 mount --bind "$OL_SESSION/${OL_JPEG##*/}" "$OL_JPEG" || return 74
 if [ -f "$OL_SESSION/${OL_LDC##*/}" ]; then
  mount --bind "$OL_SESSION/${OL_LDC##*/}" "$OL_LDC" || return 74
 fi
 mount --bind "$OL_SESSION/com.qti.chi.override.p010port.so" "$OL_OVERRIDE" || return 75
 mount --bind "$OL_SESSION/camera.qcom.sm8650.ipetrigger.so" "$OL_PLATFORM" || return 76
 if [ -f "$OL_SESSION/capture-satsnapshot.json" ]; then
  chmod 644 "$OL_SESSION/capture-satsnapshot.json" || return 77
  chcon "$(ls -Z "$OL_GRAPH" | awk '{print $1}')" "$OL_SESSION/capture-satsnapshot.json" || return 77
  mount --bind "$OL_SESSION/capture-satsnapshot.json" "$OL_GRAPH" || return 77
 fi
 if [ -f "$OL_SESSION/capture-leicasnapshot.json" ]; then
  chmod 644 "$OL_SESSION/capture-leicasnapshot.json" || return 77
  chcon "$(ls -Z "$OL_LEICA" | awk '{print $1}')" "$OL_SESSION/capture-leicasnapshot.json" || return 77
  mount --bind "$OL_SESSION/capture-leicasnapshot.json" "$OL_LEICA" || return 77
 fi
 if [ -f "$OL_SESSION/capture-rearsupernightsnapshot.json" ]; then
  local night_graph="$OL_SESSION/capture-rearsupernightsnapshot.json"
  if chmod 644 "$night_graph" && chcon "$(ls -Z "$OL_NIGHT" | awk '{print $1}')" "$night_graph" &&
     mount --bind "$night_graph" "$OL_NIGHT"; then
   echo CLASSIC_NIGHT_GRAPH_ACTIVE
  else
   echo "CLASSIC_NIGHT_SKIPPED could not bind night route" >&2
  fi
 fi
 if [ -f "$OL_SESSION/capture-manualsnapshot.json" ]; then
  local manual_graph="$OL_SESSION/capture-manualsnapshot.json"
  if chmod 644 "$manual_graph" && chcon "$(ls -Z "$OL_MANUAL" | awk '{print $1}')" "$manual_graph" &&
     mount --bind "$manual_graph" "$OL_MANUAL"; then
   echo CLASSIC_MANUAL_GRAPH_ACTIVE
  else
   echo "CLASSIC_MANUAL_SKIPPED could not bind professional JPEG route" >&2
  fi
 fi
 overlay_activate_provider
}
overlay_activate_provider() {
 if [ "${USE_DCG:-0}" = 1 ]; then dcg_enable_property || return 85; fi
 local previous_provider
 previous_provider=$(getprop init.svc_debug_pid.vendor.camera-provider)
 setprop ctl.restart vendor.camera-provider || return 78
 OL_RESTART_PENDING=0
 OL_VERIFY_RESTORE=0
 echo OVERLAY_ACTIVE
 local required=
 if [ "${USE_DCG:-0}" = 1 ]; then required="$OL_SESSION/com.qti.chi.override.p010port.so"; fi
 overlay_wait_provider "$previous_provider" "$required"
}
overlay_wait_provider() {
 local previous_provider="$1" required="$2" tries=0 count

 while [ "$tries" -lt 50 ]; do
  OL_PROVIDER=$(getprop init.svc_debug_pid.vendor.camera-provider)
  if [ -n "$OL_PROVIDER" ] && [ "$OL_PROVIDER" != "$previous_provider" ] && [ "$(getprop init.svc.vendor.camera-provider)" = running ]; then
   count=$(dumpsys -t 3 media.camera | sed -n 's/^Number of camera devices: //p')
   if [ "${count:-0}" -gt 0 ] && { [ -z "$required" ] || [ "/proc/$OL_PROVIDER/root$OL_OVERRIDE" -ef "$required" ]; }; then echo "OVERLAY_HEALTHY pid=$OL_PROVIDER cameras=$count"; return 0; fi
  fi
  tries=$((tries+1));sleep 0.5
 done
 return 79
}
overlay_stop() {
 local prop_rc=0 had_dcg=${DCG_PROPERTY_OWNED:-0}
 if [ "${DCG_PROPERTY_OWNED:-0}" = 1 ]; then dcg_restore_property || prop_rc=1; fi
 if [ "$OL_ACTIVE" -eq 1 ]; then
  overlay_stop_camera || echo "Restoring camera mounts after force-stop failure"
  for target in "$OL_MANUAL" "$OL_NIGHT" "$OL_LEICA" "$OL_GRAPH" "$OL_PLATFORM" "$OL_OVERRIDE" "$OL_LDC" "$OL_JPEG" "$OL_STYLE" "$OL_SDK" "$OL_CLIENT"; do
   if overlay_unmountable "$target"; then
    if ! umount "$target" && overlay_unmountable "$target"; then
     umount -l "$target" || echo "OVERLAY_UNMOUNT_FAILED $target"
    fi
   fi
  done
 fi
 # After detaching, remove only the placeholders this session created.
 if [ -n "$OL_STYLE_ID" ] && [ "$(stat -c '%d:%i' "$OL_STYLE" 2>/dev/null)" = "$OL_STYLE_ID" ]; then
  rm -f "$OL_STYLE"
 fi
 if [ -n "$OL_SDK_ID" ] && [ "$(stat -c '%d:%i' "$OL_SDK" 2>/dev/null)" = "$OL_SDK_ID" ]; then
  rm -f "$OL_SDK/style-anchor"
  rmdir "$OL_SDK" || echo "OVERLAY_PRIVATE_DIR_RETAINED $OL_SDK"
 fi
 if [ "$OL_ACTIVE" -eq 1 ]; then
  OL_RESTART_PENDING=1
  if [ "$had_dcg" = 1 ]; then OL_VERIFY_RESTORE=1; fi
  OL_ACTIVE=0
 fi
 if [ "${OL_CREATED:-0}" -eq 1 ]; then
  if ! overlay_detached; then
   echo "OVERLAY_RESTORE_INCOMPLETE mounts remain for $OL_SESSION"
  else
   echo OVERLAY_RESTORED
   case "$OL_SESSION" in */runtime/overlay-session) rm -rf "$OL_SESSION";; esac
  fi
 fi
 if [ "${1:-}" != reload ] && [ "${OL_RESTART_PENDING:-0}" = 1 ]; then
  local previous_provider
  previous_provider=$(getprop init.svc_debug_pid.vendor.camera-provider)
  setprop ctl.restart vendor.camera-provider || return 1
  OL_RESTART_PENDING=0
  if [ "${OL_VERIFY_RESTORE:-0}" = 1 ]; then
   overlay_wait_provider "$previous_provider" "$OL_OVERRIDE" || return 1
   OL_VERIFY_RESTORE=0
  fi
 fi
 return "$prop_rc"
}
