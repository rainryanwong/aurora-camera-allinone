#!/system/bin/sh
MODDIR=${0%/*}
umask 077
case "${1:-}" in
  check|apply|restore|phoenix-list|phoenix-disable|phoenix-restore) ;;
  *) echo 'Unknown camera framework setup operation' >&2; exit 2 ;;
esac
if [ "$1" = apply ]; then
  mkdir -p /data/adb/camera68_aurora_lsp || exit 1
  chmod 0700 /data/adb/camera68_aurora_lsp || exit 1
fi

VECTOR=/data/adb/modules/zygisk_vector
if [ -d "$VECTOR" ] && [ ! -e "$VECTOR/disable" ] && [ ! -e "$VECTOR/remove" ]; then
  CLASS=CameraVectorSetup
  CLASSPATH="$MODDIR/camera-vector-setup.jar:$MODDIR/camera-lsp-setup.jar"
else
  CLASS=CameraLspSetup
  CLASSPATH="$MODDIR/camera-lsp-setup.jar"
fi
export CLASSPATH
exec /system/bin/app_process /system/bin "$CLASS" "$@"
