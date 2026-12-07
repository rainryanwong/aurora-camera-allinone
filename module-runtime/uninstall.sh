#!/system/bin/sh
MODDIR=${0%/*}
RESTORE_LOG="$MODDIR/restore.log"
[ ! -d /data/adb/camera68_aurora_lsp ] || RESTORE_LOG=/data/adb/camera68_aurora_lsp/restore.log
# Restore only this module's recorded change. Retain private state on failure.
touch "$MODDIR/classic/runtime/stop"
. "$MODDIR/mount-policy.sh" || exit 1
for key in $MOUNT_KEYS; do rm -f "$MOUNT_PREFS/$key.off" || exit 1; done
if [ -d "$MOUNT_PREFS" ]; then rmdir "$MOUNT_PREFS" || echo 'Mount policy directory retained' >> "$RESTORE_LOG"; fi
ACCOUNT_RC=0
/system/bin/sh "$MODDIR/account.sh" restore || ACCOUNT_RC=$?
LUT_RC=0
/system/bin/sh "$MODDIR/lutshare-access.sh" restore >> "$RESTORE_LOG" 2>&1 || LUT_RC=$?
LSP_RC=0
if [ -f /data/adb/camera68_aurora_lsp/settings.before.json ] || [ -f /data/adb/camera68_aurora_lsp/settings.vector.before.json ]; then
  /system/bin/sh "$MODDIR/lsp-setup.sh" restore >> "$RESTORE_LOG" 2>&1 || LSP_RC=$?
fi
[ "$ACCOUNT_RC" = 0 ] && [ "$LSP_RC" = 0 ] && [ "$LUT_RC" = 0 ]
