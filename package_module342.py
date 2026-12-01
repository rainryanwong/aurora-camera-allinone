"""Package the verified Classic CHI runtime and on-demand photo diagnostics."""
from pathlib import Path
from zipfile import ZipFile

from package_module310 import RELEASE, write_module
from package_module332 import replace_once
from package_module341 import OUTPUT as BASE


WORK = Path("D:/Codex/2026-11-30")
DEX = WORK / "classic-chi-port-candidate/runtime/overlay-prepare.dex"
WEBUI = WORK / "classic-webui-diagnostics/Cam18-2.1.26-WebUI-诊断增量文件.zip"
OUTPUT = RELEASE / "camera68_aurora_allinone_v2.1.27_Stock1770_Compat0322_LiveMotion055_AUTH.zip"


def updates(previous):
    with ZipFile(WEBUI) as delta:
        result = {name: delta.read(name) for name in delta.namelist()}
    result["classic/runtime/overlay-prepare.dex"] = DEX.read_bytes()
    result["module.prop"] = replace_once(previous.read("module.prop"),
                                         b"version=2.1.26\nversionCode=20127",
                                         b"version=2.1.27\nversionCode=20128")
    return result


if __name__ == "__main__":
    write_module(BASE, OUTPUT, updates)
