"""Package All in One 2.1.31 with an install-time Android and HyperOS check."""

from package_module310 import RELEASE, write_module
from package_module332 import replace_once
from package_module345 import OUTPUT as BASE

OUTPUT = RELEASE / "camera68_aurora_allinone_v2.1.31_Stock1770_Compat0324_LiveMotion055_AUTH.zip"

SYSTEM_CHECK = """
sdk=$(getprop ro.build.version.sdk)
[ "$sdk" = 36 ] || abort "仅支持 Android 16（SDK 36），当前 SDK：${sdk:-未知}"
hyperos=$(getprop ro.mi.os.version.name)
[ -n "$hyperos" ] || hyperos=$(getprop ro.mi.os.version.incremental)
case "$hyperos" in
  OS[0-9]*) major=${hyperos#OS}; major=${major%%.*} ;;
  *) major= ;;
esac
case "$major" in
  ''|*[!0-9]*) abort "无法识别澎湃 OS 版本（${hyperos:-未上报}），需要澎湃 OS 3.0 或更高版本" ;;
esac
[ "$major" -ge 3 ] || abort "仅支持澎湃 OS 3.0 及以上版本，当前为 $hyperos"
ui_print "- 系统版本检查通过：Android 16 / $hyperos"
""".lstrip().encode()


def updates(previous):
    device_check = '[ "$(getprop ro.product.odm.device)" = aurora ] || abort "仅支持小米14Ultra aurora"\n'.encode()
    return {
        "customize.sh": replace_once(previous.read("customize.sh"), device_check, device_check + SYSTEM_CHECK),
        "module.prop": replace_once(previous.read("module.prop"),
                                    b"version=2.1.30\nversionCode=20131\n",
                                    b"version=2.1.31\nversionCode=20132\n"),
    }


if __name__ == "__main__":
    write_module(BASE, OUTPUT, updates)
