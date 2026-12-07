#!/system/bin/sh
set -eu
module=$(CDPATH='' cd -- "${0%/*}/.." && pwd)
. "$module/mount-policy.sh"
[ "$(id -u)" = 0 ] || { echo '需要 Root 管理器权限' >&2; exit 1; }

case "${1:-}" in
    list)
        [ "$#" = 1 ] || exit 2
        mount_policy_load
        for key in $MOUNT_KEYS; do
            mount_exposed "$key" || continue
            next=allow; current=unknown
            [ ! -f "$MOUNT_PREFS/$key.off" ] || next=block
            if [ -f "$MOUNT_SNAPSHOT" ]; then
                case " $MOUNT_BLOCKED " in *" $key "*) current=block;; *) current=allow;; esac
            fi
            printf '%s\t%s\t%s\n' "$key" "$next" "$current"
        done
        ;;
    enable|disable)
        [ "$#" = 2 ] || exit 2
        valid=0
        for key in $MOUNT_KEYS; do [ "$key" != "$2" ] || valid=1; done
        [ "$valid" = 1 ] && mount_exposed "$2" || { echo '未知组件' >&2; exit 2; }
        if [ "$1" = disable ]; then
            umask 077
            mkdir -p "$MOUNT_PREFS"
            touch "$MOUNT_PREFS/$2.off"
        else
            rm -f "$MOUNT_PREFS/$2.off"
        fi
        ;;
    *) exit 2;;
esac
