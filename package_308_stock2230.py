"""Package CameraCompat 0.3.84 for the single-base 2230 release."""
from package_307_stock2230 import OUTPUT as BASE, RELEASE
from package_module310 import write_module

OUTPUT = RELEASE / "camera68_aurora_allinone_v3.0.8_Stock2230.zip"


def updates(previous):
    prop = previous.read("module.prop")
    version = b"version=3.0.7\nversionCode=30011\n"
    if prop.count(version) != 1:
        raise ValueError("unexpected module version")
    return {
        "module.prop": prop.replace(version, b"version=3.0.8\nversionCode=30012\n"),
        "camera-compat.apk": (RELEASE / "CameraCompat-0.3.84.apk").read_bytes(),
    }


if __name__ == "__main__":
    write_module(BASE, OUTPUT, updates)
