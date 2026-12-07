"""Package the vignette backup and restore fix for the stock 2230 camera."""
from package_310_stock2230 import OUTPUT as BASE, RELEASE
from package_module310 import write_module


OUTPUT = RELEASE / "camera68_aurora_allinone_v3.0.11_Stock2230.zip"


def updates(previous):
    prop = previous.read("module.prop")
    old = b"version=3.0.10\nversionCode=30021\n"
    if prop.count(old) != 1:
        raise ValueError("unexpected base module version")
    return {
        "module.prop": prop.replace(old, b"version=3.0.11\nversionCode=30022\n"),
        "camera-compat.apk": (RELEASE / "CameraCompat-0.3.92.apk").read_bytes(),
    }


if __name__ == "__main__":
    write_module(BASE, OUTPUT, updates)
