"""Package the validated 512-recipe import fix for the stock 2230 camera."""
from package_310_test6_stock2230 import OUTPUT as BASE, RELEASE
from package_module310 import write_module


OUTPUT = RELEASE / "camera68_aurora_allinone_v3.0.10-test.7_Stock2230.zip"


def updates(previous):
    prop = previous.read("module.prop")
    old = b"version=3.0.10-test.6\nversionCode=30019\n"
    if prop.count(old) != 1:
        raise ValueError("unexpected base module version")
    return {
        "camera-compat.apk": (RELEASE / "CameraCompat-0.3.91.apk").read_bytes(),
        "module.prop": prop.replace(old, b"version=3.0.10-test.7\nversionCode=30020\n"),
    }


if __name__ == "__main__":
    write_module(BASE, OUTPUT, updates)
