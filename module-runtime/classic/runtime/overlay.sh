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
 cp -R "$ROOT/.aurora-native" "$OL_SESSION/sdk" || return 64
 cp "$OL_JPEG" "$OL_SESSION/sdk/.aurora-original-jpegr.bin" || return 65
 cp "$ROOT/native/.aurora-engine.bin" "$ROOT/native/binding_proxy.so" "$OL_SESSION/sdk/" || return 66
 cp "$ROOT/native/${OL_JPEG##*/}" "$ROOT/native/${OL_STYLE##*/}" "$OL_SESSION/" || return 67
 local prepare_since prepare_pid prepare_reason
 prepare_since=$(date '+%m-%d %H:%M:%S.000')
 CLASSPATH="$ROOT/overlay-prepare.dex" app_process /system/bin OverlayPrepare \
  "$ROOT/native" "$OL_SESSION" "$OL_OVERRIDE" "$OL_PLATFORM" "$OL_CLIENT" "$OL_GRAPH" "$OL_LEICA" &
 prepare_pid=$!
 if ! wait "$prepare_pid"; then
  prepare_reason=$(logcat -b crash -d -T "$prepare_since" --pid="$prepare_pid" -v raw AndroidRuntime:E '*:S' 2>/dev/null |
   awk '/^[[:alnum:]_.$]+(Exception|Error): / && !reason { reason=$0 } END {print reason}')
  [ -z "$prepare_reason" ] || printf 'CLASSIC_PREPARE_REASON %s\n' "$prepare_reason"
  return 70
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
 local previous_provider
 previous_provider=$(getprop init.svc_debug_pid.vendor.camera-provider)
 setprop ctl.restart vendor.camera-provider || return 78
 echo OVERLAY_ACTIVE
 tries=0
 while [ "$tries" -lt 50 ]; do
  OL_PROVIDER=$(getprop init.svc_debug_pid.vendor.camera-provider)
  if [ -n "$OL_PROVIDER" ] && [ "$OL_PROVIDER" != "$previous_provider" ] && [ "$(getprop init.svc.vendor.camera-provider)" = running ]; then
   count=$(dumpsys media.camera | sed -n 's/^Number of camera devices: //p')
   if [ "${count:-0}" -ge 3 ]; then echo "OVERLAY_HEALTHY pid=$OL_PROVIDER cameras=$count"; return 0; fi
  fi
  tries=$((tries+1));sleep 0.5
 done
 return 79
}
overlay_stop() {
 if [ "$OL_ACTIVE" -eq 1 ]; then
  overlay_stop_camera || echo "Restoring camera mounts after force-stop failure"
  for target in "$OL_LEICA" "$OL_GRAPH" "$OL_PLATFORM" "$OL_OVERRIDE" "$OL_LDC" "$OL_JPEG" "$OL_STYLE" "$OL_SDK" "$OL_CLIENT"; do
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
  setprop ctl.restart vendor.camera-provider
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
}
