"""Package the conflict list with the existing Phoenix-only LSPosed helper."""
from zipfile import ZipFile

from package_310_test1_stock2230 import OUTPUT as PHOENIX_HELPER_BASE
from package_310_test2_stock2230 import OUTPUT as BASE, RELEASE, ROOT
from package_module310 import write_module

OUTPUT = RELEASE / "camera68_aurora_allinone_v3.0.10-test.3_Stock2230.zip"


def updates(previous):
    prop = previous.read("module.prop")
    version = b"version=3.0.10-test.2\nversionCode=30015\n"
    if prop.count(version) != 1:
        raise ValueError("unexpected module version")
    with ZipFile(PHOENIX_HELPER_BASE) as original:
        helper = original.read("camera-lsp-setup.jar")
    return {
        "module.prop": prop.replace(version, b"version=3.0.10-test.3\nversionCode=30016\n"),
        "phoenix-conflicts.sh": (ROOT / "installer/phoenix-conflicts.sh").read_bytes(),
        "camera-lsp-setup.jar": helper,
    }


if __name__ == "__main__":
    write_module(BASE, OUTPUT, updates)
