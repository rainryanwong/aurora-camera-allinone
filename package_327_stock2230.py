"""Package 50 MP Live Shot support for stock 2230."""
from package_326_stock2230 import OUTPUT as BASE, RELEASE, replace_once
from package_module310 import write_module


OUTPUT = RELEASE / "camera68_aurora_allinone_v3.0.27_Stock2230.zip"


def updates(previous):
    return {
        "module.prop": replace_once(previous.read("module.prop"),
                                    b"version=3.0.26\nversionCode=30037\n",
                                    b"version=3.0.27\nversionCode=30038\n"),
        "camera-compat.apk": (RELEASE / "CameraCompat-0.4.12.apk").read_bytes(),
    }


if __name__ == "__main__":
    write_module(BASE, OUTPUT, updates)
