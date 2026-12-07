"""Package the updated WebUI with the verified stock 2230 camera components."""
from pathlib import Path

from package_327_stock2230 import OUTPUT as BASE, RELEASE, replace_once, write_module


ROOT = Path(__file__).resolve().parent
OUTPUT = RELEASE / "camera68_aurora_allinone_v3.0.28_Stock2230.zip"


def updates(previous):
    files = {name: (ROOT / name).read_bytes() for name in (
        "webroot/index.html", "webroot/style.css", "webroot/app.js",
    )}
    files["module.prop"] = replace_once(
        previous.read("module.prop"),
        b"version=3.0.27\nversionCode=30038\n",
        b"version=3.0.28\nversionCode=30039\n",
    )
    return files


if __name__ == "__main__":
    write_module(BASE, OUTPUT, updates)
