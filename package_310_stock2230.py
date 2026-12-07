"""Promote the stock 2230 test.7 payload to All in One 3.0.10."""
from package_310_test7_stock2230 import OUTPUT as BASE, RELEASE
from package_module310 import write_module


OUTPUT = RELEASE / "camera68_aurora_allinone_v3.0.10_Stock2230.zip"


def updates(previous):
    prop = previous.read("module.prop")
    old = b"version=3.0.10-test.7\nversionCode=30020\n"
    if prop.count(old) != 1:
        raise ValueError("unexpected base module version")
    return {"module.prop": prop.replace(old, b"version=3.0.10\nversionCode=30021\n")}


if __name__ == "__main__":
    write_module(BASE, OUTPUT, updates)
