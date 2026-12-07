"""Package the accepted native grip half-press fix for the stock 2230 camera."""
from package_311_stock2230 import OUTPUT as BASE, RELEASE
from package_module310 import write_module


OUTPUT = RELEASE / "camera68_aurora_allinone_v3.0.12_Stock2230.zip"


def updates(previous):
    prop = previous.read("module.prop")
    old = b"version=3.0.11\nversionCode=30022\n"
    if prop.count(old) != 1:
        raise ValueError("unexpected base module version")
    return {
        "module.prop": prop.replace(old, b"version=3.0.12\nversionCode=30023\n"),
        "camera-compat.apk": (RELEASE / "CameraCompat-0.3.95-N1G.apk").read_bytes(),
    }


if __name__ == "__main__":
    write_module(BASE, OUTPUT, updates)
