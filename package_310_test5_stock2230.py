"""Package the 2230 camera settings and manual mount controls."""
from package_310_test4_stock2230 import OUTPUT as BASE, ROOT, RELEASE
from package_module310 import write_module


OUTPUT = RELEASE / "camera68_aurora_allinone_v3.0.10-test.5_Stock2230.zip"
RUNTIME_FILES = (
    "post-fs-data.sh", "service.sh", "uninstall.sh", "mount-policy.sh",
    "classic/control.sh", "classic/service.sh",
    "classic/runtime/overlay.sh", "classic/runtime/supervisor.sh",
)
WEB_FILES = (
    "index.html", "app.js", "style.css", "diagnostics.sh", "mount-controls.sh",
    "groups.js", "feature-help.js",
)


def updates(previous):
    prop = previous.read("module.prop")
    old = b"version=3.0.10-test.4\nversionCode=30017\n"
    if prop.count(old) != 1:
        raise ValueError("unexpected module version")
    return {
        **{n: (ROOT / "module-runtime" / n).read_bytes() for n in RUNTIME_FILES},
        **{"webroot/" + n: (ROOT / "webroot" / n).read_bytes() for n in WEB_FILES},
        "camera-compat.apk": (RELEASE / "CameraCompat-0.3.87.apk").read_bytes(),
        "module.prop": prop.replace(old, b"version=3.0.10-test.5\nversionCode=30018\n"),
    }


if __name__ == "__main__":
    write_module(BASE, OUTPUT, updates)
