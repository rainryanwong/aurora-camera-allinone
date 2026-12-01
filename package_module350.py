"""Package the OS4 Classic capture fix against the validated 2.1.34 runtime."""

from pathlib import Path

from package_module310 import RELEASE, write_module
from package_module332 import replace_once
from package_module349 import OUTPUT as BASE

PROXY = Path("D:/Codex/2026-12-01/os4-classic-fix/binding_proxy.so")
OUTPUT = RELEASE / "camera68_aurora_allinone_v2.1.35_Stock1770_Compat0324_LiveMotion055_AUTH.zip"


def updates(previous):
    return {
        "classic/runtime/native/binding_proxy.so": PROXY.read_bytes(),
        "module.prop": replace_once(previous.read("module.prop"),
                                    b"version=2.1.34\nversionCode=20135\n",
                                    b"version=2.1.35\nversionCode=20136\n"),
    }


if __name__ == "__main__":
    write_module(BASE, OUTPUT, updates)
