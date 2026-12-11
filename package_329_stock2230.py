"""Package the stock 2230 camera updates and reversible Leica Classic watermarks."""
import argparse
from pathlib import Path

from package_328_stock2230 import OUTPUT as BASE, RELEASE, replace_once, write_module


OUTPUT = RELEASE / "camera68_aurora_allinone_v3.0.29_Stock2230.zip"
AGGREGATOR = "classic/runtime/native/com.xiaomi.plugin.jpegrAggr.so"


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("aggregator", type=Path, help="Built New Leica Classic JPEG/R aggregator")
    args = parser.parse_args()

    def updates(previous):
        return {
            "module.prop": replace_once(previous.read("module.prop"),
                                        b"version=3.0.28\nversionCode=30039\n",
                                        b"version=3.0.29\nversionCode=30040\n"),
            AGGREGATOR: args.aggregator.read_bytes(),
            "camera-compat.apk": (RELEASE / "CameraCompat-0.4.13.apk").read_bytes(),
        }

    write_module(BASE, OUTPUT, updates)
