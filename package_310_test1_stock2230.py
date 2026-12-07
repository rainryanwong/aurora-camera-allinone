"""Package the 2230 native fault reporting and DCG16 coexistence candidate."""
from pathlib import Path

from package_309_stock2230 import OUTPUT as BASE, RELEASE
from package_module310 import write_module

ROOT = Path(__file__).resolve().parent
OUTPUT = RELEASE / "camera68_aurora_allinone_v3.0.10-test.1_Stock2230.zip"


def updates(previous):
    prop = previous.read("module.prop")
    version = b"version=3.0.9\nversionCode=30013\n"
    if prop.count(version) != 1:
        raise ValueError("unexpected module version")
    return {
        "module.prop": prop.replace(version, b"version=3.0.10-test.1\nversionCode=30014\n"),
        "service.sh": (ROOT / "module-runtime/service.sh").read_bytes(),
        "classic/runtime/supervisor.sh": (ROOT / "module-runtime/classic/runtime/supervisor.sh").read_bytes(),
        "webroot/diagnostics.sh": (ROOT / "webroot/diagnostics.sh").read_bytes(),
    }


if __name__ == "__main__":
    write_module(BASE, OUTPUT, updates)
