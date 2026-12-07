from pathlib import Path
from sys import argv

from package_310_test1_stock2230 import OUTPUT as BASE, RELEASE, ROOT
from package_module310 import write_module

OUTPUT = RELEASE / "camera68_aurora_allinone_v3.0.10-test.2_Stock2230.zip"


def updates(previous, helper):
    prop = previous.read("module.prop")
    version = b"version=3.0.10-test.1\nversionCode=30014\n"
    if prop.count(version) != 1:
        raise ValueError("unexpected module version")
    return {
        "module.prop": prop.replace(version, b"version=3.0.10-test.2\nversionCode=30015\n"),
        "customize.sh": (ROOT / "module-runtime/customize.sh").read_bytes(),
        "phoenix-conflicts.sh": (ROOT / "installer/phoenix-conflicts.sh").read_bytes(),
        "camera-lsp-setup.jar": helper.read_bytes(),
    }


if __name__ == "__main__":
    helper = Path(argv[1])
    write_module(BASE, OUTPUT, lambda previous: updates(previous, helper))
