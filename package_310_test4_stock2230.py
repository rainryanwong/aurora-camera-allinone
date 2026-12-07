"""Integrate the optional OS4.0.2 DCG16 setting into the 2230 test package."""
import hashlib
from pathlib import Path

from package_310_test3_stock2230 import OUTPUT as BASE, RELEASE, ROOT
from package_module310 import write_module


OUTPUT = RELEASE / "camera68_aurora_allinone_v3.0.10-test.4_Stock2230.zip"
DCG = Path("D:/cam18pm/analysis/dcg16-os402/OS4.0.2-patched.so")
DCG_SHA256 = "395ed12b3fc61a2eb76830f89a89bef2727f6e30a1d116d25465e655149b323b"
SCRIPTS = (
    "dcg16-control.sh",
    "service.sh",
    "classic-migrate.sh",
    "classic/control.sh",
    "classic/service.sh",
    "classic/runtime/dcg16.sh",
    "classic/runtime/overlay.sh",
    "classic/runtime/supervisor.sh",
    "customize.sh",
)


def updates(previous):
    prop = previous.read("module.prop")
    old = b"version=3.0.10-test.3\nversionCode=30016\n"
    if prop.count(old) != 1:
        raise ValueError("unexpected input module version")
    payload = DCG.read_bytes()
    if hashlib.sha256(payload).hexdigest() != DCG_SHA256:
        raise ValueError("unexpected OS4.0.2 DCG16 payload")
    return {
        **{name: (ROOT / "module-runtime" / name).read_bytes() for name in SCRIPTS},
        "module.prop": prop.replace(old, b"version=3.0.10-test.4\nversionCode=30017\n"),
        "camera-compat.apk": (RELEASE / "CameraCompat-0.3.86.apk").read_bytes(),
        "classic/runtime/dcg16-os402.so": payload,
    }


if __name__ == "__main__":
    write_module(BASE, OUTPUT, updates)
