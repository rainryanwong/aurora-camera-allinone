"""Build the single-camera 2230 All in One 3.0.1 from the 3.0.0 release."""
import hashlib
from pathlib import Path
from zipfile import ZipFile

from package_module310 import write_module

ROOT = Path(__file__).resolve().parent
RELEASE = ROOT / "release"
BASE = RELEASE / "camera68_aurora_allinone_v3.0.0_Stock2230.zip"
OUTPUT = RELEASE / "camera68_aurora_allinone_v3.0.1_Stock2230.zip"
APKS = {
    "camera-compat.apk": RELEASE / "CameraCompat-0.3.61.apk",
    "live-motion.apk": ROOT / "live-motion/release/6.8Cam-LiveMotion-0.5.10.apk",
    "m3-save-editor.apk": RELEASE / "Aurora-M3-save-editor-0.10.apk",
}
WEB = (
    "index.html", "style.css", "app.js", "diagnostics.sh", "feature-help.js", "groups.js",
    "preview-diagnostics.sh", "preview-libraries.txt", "preview-probes.txt",
)


def replace_once(data, before, after):
    if data.count(before) != 1:
        raise ValueError(f"Unexpected baseline near {before!r}")
    return data.replace(before, after)


def module_updates(previous):
    updates = {name: path.read_bytes() for name, path in APKS.items()}
    for filename in WEB:
        name = f"webroot/{filename}"
        updates[name] = (ROOT / name).read_bytes()

    updates["module.prop"] = replace_once(
        previous.read("module.prop"), b"version=3.0.0\nversionCode=30000\n",
        b"version=3.0.1\nversionCode=30002\n",
    )
    # The installer in the checkout is for the older 1770 camera. Take only
    # the notification grant from it and keep the released 2230 installation flow.
    anchor = b"COMPAT_INSTALLED=$INSTALLED_APK\n"
    installer_source = (ROOT / "module-runtime/customize.sh").read_bytes()
    after_install = installer_source.split(anchor)[1]
    grant = after_install[:after_install.index(b'ui_print "- [5/8]')]
    if b"pm grant --user 0 com.aurora.camera.compat android.permission.POST_NOTIFICATIONS" not in grant:
        raise ValueError("Missing notification permission setup")
    installer = replace_once(previous.read("customize.sh"), anchor, anchor + grant)
    updates["customize.sh"] = replace_once(installer, "实况运镜0.5.6".encode(), "实况运镜0.5.10".encode())
    updates["service.sh"] = (ROOT / "module-runtime/service.sh").read_bytes()
    return updates


if __name__ == "__main__":
    with BASE.open("rb") as stream:
        if hashlib.file_digest(stream, "sha256").hexdigest() != "402b5807917f7a86a064e6e25bc93479091be2af6380c62a2f098070e225c54d":
            raise ValueError("Unexpected 2230 baseline ZIP")
    write_module(BASE, OUTPUT, module_updates)
    with ZipFile(BASE) as baseline, ZipFile(OUTPUT) as package:
        if package.namelist() != baseline.namelist():
            raise ValueError("Output entry list differs from the baseline")
        manifest = {}
        for line in package.read("runtime.sha256").decode().splitlines():
            digest, name = line.split("  ", 1)
            manifest[name] = digest
        if set(manifest) != set(package.namelist()) - {"runtime.sha256"}:
            raise ValueError("Incomplete integrity manifest")
        for name, digest in manifest.items():
            with package.open(name) as stream:
                if hashlib.file_digest(stream, "sha256").hexdigest() != digest:
                    raise ValueError(f"Integrity mismatch: {name}")
