"""Show recovery dialogs from the service and check camera readiness after cleanup."""
from package_321_stock2230 import OUTPUT as BASE, RELEASE
from package_module310 import ROOT, write_module


OUTPUT = RELEASE / "camera68_aurora_allinone_v3.0.22_Stock2230.zip"


def updates(previous):
    prop = previous.read("module.prop")
    old = b"version=3.0.21\nversionCode=30032\n"
    if prop.count(old) != 1:
        raise ValueError("unexpected module version")
    result = {name: (ROOT / "module-runtime" / name).read_bytes()
              for name in ("fault-dialog.sh", "classic/runtime/supervisor.sh")}
    result["module.prop"] = prop.replace(old, b"version=3.0.22\nversionCode=30033\n")
    return result


if __name__ == "__main__":
    write_module(BASE, OUTPUT, updates)
