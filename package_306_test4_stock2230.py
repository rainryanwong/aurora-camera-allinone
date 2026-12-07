"""Build the 2230 recovery candidate from the previous local test package."""
from pathlib import Path
from subprocess import run
from tempfile import TemporaryDirectory

from package_module310 import write_module

ROOT = Path(__file__).resolve().parent
RELEASE = ROOT / "release"
BASE = RELEASE / "camera68_aurora_allinone_v3.0.6-test.3_Stock2230.zip"
OUTPUT = RELEASE / "camera68_aurora_allinone_v3.0.6-test.4_Stock2230.zip"
STRIP = Path("D:/DevTools/AndroidSdk/ndk/29.0.14206865/toolchains/llvm/prebuilt/windows-x86_64/bin/llvm-strip.exe")
SCRIPTS = (
    "post-fs-data.sh", "service.sh", "natural-activate.sh", "open-gate-activate.sh",
    "classic/runtime/supervisor.sh", "classic/runtime/overlay.sh", "root-compat.sh",
    "palette-activate.sh", "auth239/post-fs-data.sh", "auth239/service.sh",
)
CLASSIC_ELFS = (
    "classic/runtime/worker_service",
    "classic/runtime/native/.aurora-engine.bin",
    "classic/runtime/native/binding_proxy.so",
    "classic/runtime/native/com.xiaomi.plugin.auroraclassicnative.so",
    "classic/runtime/native/com.xiaomi.plugin.jpegrAggr.so",
)


def updates(previous):
    entries = {name: (ROOT / "module-runtime" / name).read_bytes() for name in SCRIPTS}
    entries["camera-compat.apk"] = (RELEASE / "CameraCompat-0.3.83.apk").read_bytes()
    entries["webroot/diagnostics.sh"] = (ROOT / "webroot/diagnostics.sh").read_bytes()
    old = b"version=3.0.6-test.3\nversionCode=30009\n"
    prop = previous.read("module.prop")
    if prop.count(old) != 1:
        raise ValueError("unexpected base module version")
    entries["module.prop"] = prop.replace(old, b"version=3.0.6-test.4\nversionCode=30010\n")
    with TemporaryDirectory(dir=ROOT / "build") as directory:
        for name in CLASSIC_ELFS:
            binary = Path(directory) / Path(name).name
            binary.write_bytes(previous.read(name))
            run([STRIP, "--strip-debug", binary], check=True)
            entries[name] = binary.read_bytes()
    return entries


if __name__ == "__main__":
    write_module(BASE, OUTPUT, updates)
