"""Package independent camera fault dialogs and short camera notices."""
from package_319_stock2230 import OUTPUT as BASE, RELEASE
from package_module310 import ROOT, write_module


OUTPUT = RELEASE / "camera68_aurora_allinone_v3.0.20_Stock2230.zip"


def updates(previous):
    old = b"version=3.0.19\nversionCode=30030\n"
    prop = previous.read("module.prop")
    if prop.count(old) != 1:
        raise ValueError("unexpected module version")
    names = ("fault-dialog.sh", "fixed-hdr.sh", "natural-activate.sh", "service.sh",
             "classic/runtime/supervisor.sh")
    result = {name: (ROOT / "module-runtime" / name).read_bytes() for name in names}
    result["module.prop"] = prop.replace(old, b"version=3.0.20\nversionCode=30031\n")
    result["camera-compat.apk"] = (RELEASE / "CameraCompat-0.4.5.apk").read_bytes()
    return result


if __name__ == "__main__":
    write_module(BASE, OUTPUT, updates)
