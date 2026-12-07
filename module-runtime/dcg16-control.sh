#!/system/bin/sh
set -eu
MODDIR=${0%/*}
STATE=sys.aurora.dcg16.enabled
case "${1:-}" in
    status)
        case "$(getprop "$STATE")" in
            1) echo enabled;; 0) echo disabled;; *) exit 1;;
        esac
        exit 0;;
    on) action=dcg-on; expected=1;;
    off) action=dcg-off; expected=0;;
    *) exit 2;;
esac
/system/bin/sh "$MODDIR/classic/control.sh" "$action"
i=0
while [ "$i" -lt 100 ]; do
    value=$(getprop "$STATE")
    case "$value" in
        "$expected") exit 0;;
        pending) sleep 1; i=$((i+1));;
        *) echo "DCG16: $value" >&2; exit 1;;
    esac
done
echo "DCG16: camera service did not confirm transition" >&2
exit 1
