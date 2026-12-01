#!/system/bin/sh
MODDIR=${0%/*}
echo "重新检测并授权相机访问当前小米账号"
/system/bin/sh "$MODDIR/account.sh" apply
rc=$?
echo "日志：/data/adb/camera68_aurora_account/account.log"
echo "授权成功后请退出并重新打开相机；云端功能需自行体验确认"
exit "$rc"
