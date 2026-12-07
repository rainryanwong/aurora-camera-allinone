"""Package two-line camera prompts and the HyperOS dialog launch command."""
from package_320_stock2230 import OUTPUT as BASE, RELEASE
from package_module310 import ROOT, write_module


OUTPUT = RELEASE / "camera68_aurora_allinone_v3.0.21_Stock2230.zip"


def updates(previous):
    prop = previous.read("module.prop")
    old = b"version=3.0.20\nversionCode=30031\n"
    if prop.count(old) != 1:
        raise ValueError("unexpected module version")
    return {
        "module.prop": prop.replace(old, b"version=3.0.21\nversionCode=30032\n"),
        "camera-compat.apk": (RELEASE / "CameraCompat-0.4.7.apk").read_bytes(),
        "fault-dialog.sh": (ROOT / "module-runtime/fault-dialog.sh").read_bytes(),
    }


if __name__ == "__main__":
    write_module(BASE, OUTPUT, updates)
