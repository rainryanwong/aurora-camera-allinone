"""Add Vector support to the stock 2230 installer; reuse the verified camera APKs."""
import argparse
from pathlib import Path

from package_325_stock2230 import OUTPUT as BASE, RELEASE
from package_module310 import write_module


OUTPUT = RELEASE / "camera68_aurora_allinone_v3.0.26_Stock2230.zip"
INSTALLER = Path(__file__).resolve().parent / "installer"


def replace_once(payload, old, new):
    if payload.count(old) != 1:
        raise ValueError(f"Unexpected installer input: {old!r}")
    return payload.replace(old, new)


def updates(previous, vector_jar):
    prop = replace_once(previous.read("module.prop"), b"version=3.0.25\nversionCode=30036\n",
                        b"version=3.0.26\nversionCode=30037\n")
    uninstall = replace_once(previous.read("uninstall.sh"),
                             b"if [ -f /data/adb/camera68_aurora_lsp/settings.before.json ]; then",
                             b"if [ -f /data/adb/camera68_aurora_lsp/settings.before.json ] || "
                             b"[ -f /data/adb/camera68_aurora_lsp/settings.vector.before.json ]; then")
    customize = previous.read("customize.sh").decode("utf-8").replace("LSPosed", "模块框架")
    return {
        "module.prop": prop,
        "lsp-setup.sh": (INSTALLER / "lsp-setup.sh").read_bytes(),
        "phoenix-conflicts.sh": (INSTALLER / "phoenix-conflicts.sh").read_bytes(),
        "camera-vector-setup.jar": vector_jar.read_bytes(),
        "uninstall.sh": uninstall,
        "customize.sh": customize.encode("utf-8"),
    }


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("vector_jar", type=Path, help="Compiled camera-vector-setup.jar")
    args = parser.parse_args()
    write_module(BASE, OUTPUT, lambda previous: updates(previous, args.vector_jar))
