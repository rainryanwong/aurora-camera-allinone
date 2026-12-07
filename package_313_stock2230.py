"""Package the mode-independent grip feedback and HDR retention for the stock 2230 camera."""
from package_312_stock2230 import OUTPUT as BASE, RELEASE
from package_module310 import write_module


OUTPUT = RELEASE / "camera68_aurora_allinone_v3.0.13_Stock2230.zip"


def updates(previous):
    prop = previous.read("module.prop")
    old = b"version=3.0.12\nversionCode=30023\n"
    if prop.count(old) != 1:
        raise ValueError("unexpected base module version")
    return {
        "module.prop": prop.replace(old, b"version=3.0.13\nversionCode=30024\n"),
        **{name: (RELEASE.parent / name).read_bytes() for name in ("webroot/groups.js", "webroot/feature-help.js")},
        "camera-compat.apk": (RELEASE / "CameraCompat-0.3.97.apk").read_bytes(),
    }


if __name__ == "__main__":
    write_module(BASE, OUTPUT, updates)
