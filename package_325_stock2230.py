"""Package the Ultra HD aperture label for the stock 2230 camera."""
from package_324_stock2230 import OUTPUT as BASE, RELEASE
from package_module310 import write_module


OUTPUT = RELEASE / "camera68_aurora_allinone_v3.0.25_Stock2230.zip"


def updates(previous):
    prop = previous.read("module.prop")
    old = b"version=3.0.24\nversionCode=30035\n"
    if prop.count(old) != 1:
        raise ValueError("unexpected module version")
    return {
        "module.prop": prop.replace(old, b"version=3.0.25\nversionCode=30036\n"),
        "camera-compat.apk": (RELEASE / "CameraCompat-0.4.11.apk").read_bytes(),
    }


if __name__ == "__main__":
    write_module(BASE, OUTPUT, updates)
