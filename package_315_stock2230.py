"""Package the recording control and Director layout fixes for the stock 2230 camera."""
from package_314_stock2230 import OUTPUT as BASE, RELEASE
from package_module310 import write_module


OUTPUT = RELEASE / "camera68_aurora_allinone_v3.0.15_Stock2230.zip"


def updates(previous):
    prop = previous.read("module.prop")
    old = b"version=3.0.14\nversionCode=30025\n"
    if prop.count(old) != 1:
        raise ValueError("unexpected base module version")
    return {
        "module.prop": prop.replace(old, b"version=3.0.15\nversionCode=30026\n"),
        "camera-compat.apk": (RELEASE / "CameraCompat-0.4.1.apk").read_bytes(),
    }


if __name__ == "__main__":
    write_module(BASE, OUTPUT, updates)
