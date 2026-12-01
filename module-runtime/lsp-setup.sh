#!/system/bin/sh
MODDIR=${0%/*}
umask 077
case "${1:-}" in
  check|apply|restore) ;;
  *) echo 'Usage: lsp-setup.sh check|apply|restore [installed M3 APK] [installed LiveMotion APK] [installed CameraCompat APK]' >&2; exit 2 ;;
esac
if [ "$1" = apply ]; then
  mkdir -p /data/adb/camera68_aurora_lsp || exit 1
  chmod 0700 /data/adb/camera68_aurora_lsp || exit 1
fi
CLASSPATH="$MODDIR/camera-lsp-setup.jar" /system/bin/app_process /system/bin CameraLspSetup "$@"
