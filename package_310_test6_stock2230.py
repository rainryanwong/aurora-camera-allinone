"""Package editor diagnostics, mount dependency labels and local optional controls."""
from package_310_test5_stock2230 import OUTPUT as BASE, ROOT, RELEASE
from package_module310 import write_module


OUTPUT = RELEASE / "camera68_aurora_allinone_v3.0.10-test.6_Stock2230.zip"
RUNTIME_FILES = ("customize.sh", "mount-policy.sh")
WEB_FILES = ("app.js", "style.css", "mount-controls.sh", "diagnostics.sh")


def updates(previous):
    prop = previous.read("module.prop")
    old = b"version=3.0.10-test.5\nversionCode=30018\n"
    if prop.count(old) != 1:
        raise ValueError("unexpected module version")
    return {
        **{n: (ROOT / "module-runtime" / n).read_bytes() for n in RUNTIME_FILES},
        **{"webroot/" + n: (ROOT / "webroot" / n).read_bytes() for n in WEB_FILES},
        "camera-compat.apk": (RELEASE / "CameraCompat-0.3.88.apk").read_bytes(),
        "module.prop": prop.replace(old, b"version=3.0.10-test.6\nversionCode=30019\n"),
    }


if __name__ == "__main__":
    write_module(BASE, OUTPUT, updates)
