#!/system/bin/sh
set -eu
here=${0%/*}
album=/storage/emulated/0/DCIM/Camera
[ -d "$album" ] || { echo "未找到相机照片目录。"; exit 0; }
# Camera timestamp names sort in capture order, even after an older photo is edited.
latest=$(ls -1 "$album" | LC_ALL=C awk '/^IMG_[0-9]+_[0-9]+[A-Za-z0-9_.-]*\.(jpg|jpeg|heic|heif|dng)$/ { if ($0 > last) last=$0 } END { print last }')
[ -n "$latest" ] || { echo "没有找到已保存的相机原片。"; exit 0; }
printf '%s\n' "$latest"
if [ "$1" = verify-photo ]; then
    case "$latest" in
        *.jpg|*.jpeg) CLASSPATH="$here/classic-photo.dex" exec app_process /system/bin ClassicPhoto "$album/$latest" ;;
        *) echo "当前完整性检查支持 JPEG 原片。" ;;
    esac
else
    # Read the rolling buffer only when the user clicks. Include the receiver's per-instance tags.
    since=$(date -d "@$(($(date +%s)-600))" '+%m-%d %H:%M:%S.000' 2>/dev/null || :)
    if [ -n "$since" ]; then set -- -T "$since"; else set -- -t 18000; fi
    scratch=$(mktemp -d /data/local/tmp/aurora-shot.XXXXXX)
    trap 'rm -f "$scratch/shot.log"; rmdir "$scratch"' EXIT
    if ! logcat -b main -d "$@" -v threadtime -e "$latest" > "$scratch/shot.log"; then echo "读取相机日志失败。"; exit 0; fi
    awk -v filename="$latest" -f "$here/classic-shot.awk" "$scratch/shot.log"
fi
