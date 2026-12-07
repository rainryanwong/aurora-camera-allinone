"""Package the Aurora module name and author for the stock 2230 camera."""
from package_316_stock2230 import OUTPUT as BASE, RELEASE
from package_module310 import write_module


OUTPUT = RELEASE / "camera68_aurora_allinone_v3.0.17_Stock2230.zip"


def updates(previous):
    lines = previous.read("module.prop").decode("utf-8").splitlines()
    values = {"name": "Aurora", "author": "Aurora", "version": "3.0.17", "versionCode": "30028"}
    for index, line in enumerate(lines):
        key = line.partition("=")[0]
        if key in values:
            lines[index] = f"{key}={values.pop(key)}"
    if values:
        raise ValueError(f"missing module properties: {list(values)}")

    installer = previous.read("customize.sh").decode("utf-8")
    old_banner = 'ui_print " Xiaomi 14 Ultra（6.8相机移植） $MODULE_VERSION"'
    if installer.count(old_banner) != 1:
        raise ValueError("unexpected installer banner")
    return {
        "module.prop": ("\n".join(lines) + "\n").encode("utf-8"),
        "customize.sh": installer.replace(old_banner, 'ui_print " Aurora $MODULE_VERSION"').encode("utf-8"),
    }


if __name__ == "__main__":
    write_module(BASE, OUTPUT, updates)
