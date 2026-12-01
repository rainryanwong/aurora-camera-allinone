"""Package the tested fixed HDR provider library with the existing HDR control."""

from package_module310 import RELEASE, ROOT, write_module
from package_module332 import replace_once
from package_module344 import OUTPUT as BASE

OUTPUT = RELEASE / "camera68_aurora_allinone_v2.1.30_Stock1770_Compat0324_LiveMotion055_AUTH.zip"
TARGET = "/odm/lib64/hw/camera.xiaomi.so"
PAYLOAD = "payload" + TARGET


def updates(previous):
    # post-fs-data runs before the camera provider. The installer already
    # labels every file under payload/ as vendor_file and sets mode 0644.
    mount = f'''
hdr_target={TARGET}
if "$BB" mount -o bind "$MODDIR/{PAYLOAD}" "$hdr_target"; then
    if "$BB" mount -o remount,bind,ro "$hdr_target"; then
        echo "fixed_hdr_mount=active"
    else
        echo "fixed_hdr_mount=failed: read-only remount"
        "$BB" umount "$hdr_target" || echo "fixed_hdr_mount=failed: rollback"
    fi
else
    echo "fixed_hdr_mount=failed: bind"
fi
'''.encode()
    native_status = b'native_status() {\n    provider=$(provider_pid)\n'
    check = f"""    check_mount 'fixed-hdr' '{PAYLOAD}' '{TARGET}' mount.log "$module/{PAYLOAD}"\n"""
    return {
        PAYLOAD: (ROOT / "installer/fixed-hdr/camera.xiaomi.so").read_bytes(),
        "module.prop": replace_once(previous.read("module.prop"),
                                    b"version=2.1.29\nversionCode=20130\n",
                                    b"version=2.1.30\nversionCode=20131\n"),
        "post-fs-data.sh": replace_once(previous.read("post-fs-data.sh"),
                                        b"root_log_context\n", b"root_log_context\n" + mount),
        "webroot/diagnostics.sh": replace_once(previous.read("webroot/diagnostics.sh"),
                                               native_status, native_status + check.encode()),
        "webroot/app.js": replace_once(previous.read("webroot/app.js"), b"const mountNames = {\n",
                                       "const mountNames = {\n  'fixed-hdr': '固定 HDR 底层库',\n".encode()),
        "webroot/feature-help.js": replace_once(
            previous.read("webroot/feature-help.js"), b"window.auroraHelp = {\n",
            ("window.auroraHelp = {\n"
             "  'fixed-hdr': ['固定开启 HDR 时允许在普通场景进入原厂 HDR 合成，保留原厂曝光和冲突判断。', "
             "'在 HDR 自动不触发的同一场景，依次选择自动、开启、自动，每次切换后立即拍摄第一张。'],\n").encode()),
    }


if __name__ == "__main__":
    write_module(BASE, OUTPUT, updates)
