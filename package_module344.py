"""Keep warm switching compatible with the camera provider's regular-file scope."""
from pathlib import Path

from package_module310 import RELEASE, ROOT, write_module
from package_module332 import replace_once
from package_module343 import OUTPUT as BASE

NATIVE = Path("D:/Codex/2026-12-01/classic-fast-2129/runtime")
OUTPUT = RELEASE / "camera68_aurora_allinone_v2.1.29_Stock1770_Compat0324_LiveMotion055_AUTH.zip"


def updates(previous):
    result = {
        "module.prop": replace_once(previous.read("module.prop"),
                                    b"version=2.1.28\nversionCode=20129",
                                    b"version=2.1.29\nversionCode=20130"),
        "classic/control.sh": (ROOT / "installer/classic-control.sh").read_bytes(),
        "classic/runtime/supervisor.sh": (ROOT / "installer/classic-supervisor.sh").read_bytes(),
    }
    for name in ("binding_proxy.so", "com.xiaomi.plugin.auroraclassicnative.so"):
        result["classic/runtime/native/" + name] = (NATIVE / name).read_bytes()
    return result


if __name__ == "__main__":
    write_module(BASE, OUTPUT, updates)
