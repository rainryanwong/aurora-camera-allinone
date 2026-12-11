"""Package watermark backup and restore for stock 2230."""
from package_331_stock2230 import OUTPUT as BASE, RELEASE, replace_once, write_module


OUTPUT = RELEASE / "camera68_aurora_allinone_v3.0.32_Stock2230.zip"


def updates(previous):
    return {
        "module.prop": replace_once(previous.read("module.prop"),
                                    b"version=3.0.31\nversionCode=30042\n",
                                    b"version=3.0.32\nversionCode=30043\n"),
        "camera-compat.apk": (RELEASE / "CameraCompat-0.4.17.apk").read_bytes(),
    }


if __name__ == "__main__":
    write_module(BASE, OUTPUT, updates)
