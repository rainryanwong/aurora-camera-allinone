"""Package boot recovery for fixed HDR and Leica Classic."""
from package_318_stock2230 import OUTPUT as BASE, RELEASE
from package_module310 import ROOT, write_module


OUTPUT = RELEASE / "camera68_aurora_allinone_v3.0.19_Stock2230.zip"


def updates(previous):
    old = b"version=3.0.18\nversionCode=30029\n"
    prop = previous.read("module.prop")
    if prop.count(old) != 1:
        raise ValueError("unexpected module version")
    files = ("post-fs-data.sh", "service.sh", "provider-health.sh", "fixed-hdr.sh",
             "natural-activate.sh", "classic/runtime/supervisor.sh")
    result = {name: (ROOT / "module-runtime" / name).read_bytes() for name in files}
    result["webroot/diagnostics.sh"] = (ROOT / "webroot/diagnostics.sh").read_bytes()
    result["module.prop"] = prop.replace(old, b"version=3.0.19\nversionCode=30030\n")
    return result


if __name__ == "__main__":
    write_module(BASE, OUTPUT, updates)
