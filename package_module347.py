"""Package All in One 2.1.32 with Android 16 as the minimum version."""

from package_module310 import RELEASE, write_module
from package_module332 import replace_once
from package_module346 import OUTPUT as BASE

OUTPUT = RELEASE / "camera68_aurora_allinone_v2.1.32_Stock1770_Compat0324_LiveMotion055_AUTH.zip"


def updates(previous):
    installer = replace_once(
        previous.read("customize.sh"),
        '[ "$sdk" = 36 ] || abort "仅支持 Android 16（SDK 36），当前 SDK：${sdk:-未知}"'.encode(),
        ('case "$sdk" in\n'
         '  \'\'|*[!0-9]*) abort "无法识别 Android SDK（${sdk:-未上报}），需要 Android 16 或更高版本" ;;\n'
         'esac\n'
         '[ "$sdk" -ge 36 ] || abort "需要 Android 16 或更高版本（SDK 36+），当前 SDK：$sdk"').encode(),
    )
    return {
        "customize.sh": replace_once(installer, b"Android 16 / $hyperos", b"Android SDK $sdk / $hyperos"),
        "module.prop": replace_once(previous.read("module.prop"),
                                    b"version=2.1.31\nversionCode=20132\n",
                                    b"version=2.1.32\nversionCode=20133\n"),
    }


if __name__ == "__main__":
    write_module(BASE, OUTPUT, updates)
