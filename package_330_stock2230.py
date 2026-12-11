"""Package the microfilm multi-camera update for stock 2230."""
from package_329_stock2230 import OUTPUT as BASE, RELEASE, replace_once, write_module


OUTPUT = RELEASE / "camera68_aurora_allinone_v3.0.30_Stock2230.zip"


def updates(previous):
    return {
        "module.prop": replace_once(previous.read("module.prop"),
                                    b"version=3.0.29\nversionCode=30040\n",
                                    b"version=3.0.30\nversionCode=30041\n"),
        "camera-compat.apk": (RELEASE / "CameraCompat-0.4.14.apk").read_bytes(),
    }


if __name__ == "__main__":
    write_module(BASE, OUTPUT, updates)
