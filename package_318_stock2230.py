"""Package stock 2230 with its original module name and Aurora author."""
from package_316_stock2230 import OUTPUT as BASE, RELEASE
from package_module310 import write_module


OUTPUT = RELEASE / "camera68_aurora_allinone_v3.0.18_Stock2230.zip"


def updates(previous):
    prop = previous.read("module.prop").decode("utf-8").splitlines()
    fields = {"version": "3.0.18", "versionCode": "30029", "author": "Aurora"}
    for index, line in enumerate(prop):
        key = line.partition("=")[0]
        if key in fields:
            prop[index] = f"{key}={fields.pop(key)}"
    if fields:
        raise ValueError(f"missing module properties: {list(fields)}")
    return {"module.prop": ("\n".join(prop) + "\n").encode("utf-8")}


if __name__ == "__main__":
    write_module(BASE, OUTPUT, updates)
