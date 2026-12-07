"""Update the 2230 Classic parameters for All in One 3.0.7."""
from pathlib import Path

from package_module310 import write_module

RELEASE = Path(__file__).resolve().parent / "release"
BASE = RELEASE / "camera68_aurora_allinone_v3.0.6-test.4_Stock2230.zip"
OUTPUT = RELEASE / "camera68_aurora_allinone_v3.0.7_Stock2230.zip"
PARAMETERS = Path("D:/cam18pm/analysis/donor4031-library-audit/classic/odm/etc/camera/leica_filter_param.bin")


def updates(previous):
    prop = previous.read("module.prop")
    version = b"version=3.0.6-test.4\nversionCode=30010\n"
    if prop.count(version) != 1:
        raise ValueError("unexpected module version")
    return {
        "module.prop": prop.replace(version, b"version=3.0.7\nversionCode=30011\n"),
        "classic/runtime/.aurora-native/leica_filter_param.bin": PARAMETERS.read_bytes(),
    }


if __name__ == "__main__":
    write_module(BASE, OUTPUT, updates)
