"""Promote the verified single-host 2230 test build to All in One 3.0.0."""
from pathlib import Path
from zipfile import ZipFile
import hashlib

from package_module310 import write_module

RELEASE = Path(__file__).resolve().parent / "release"
BASE = RELEASE / "camera68_aurora_allinone_v2.1.38-test.53_Stock2230.zip"
OUTPUT = RELEASE / "camera68_aurora_allinone_v3.0.0_Stock2230.zip"


def module_version(previous):
    prop = previous.read("module.prop")
    old = b"version=2.1.38-test.53\nversionCode=20139\n"
    if prop.count(old) != 1:
        raise ValueError("Unexpected baseline module version")
    return {"module.prop": prop.replace(old, b"version=3.0.0\nversionCode=30000\n")}


if __name__ == "__main__":
    with BASE.open("rb") as stream:
        if hashlib.file_digest(stream, "sha256").hexdigest() != "be98e1d915e3ce66a2d74123c532b7becdd8733d57874ba5c14e0ca52146995a":
            raise ValueError("Source ZIP differs from the verified 2230 test build")
    write_module(BASE, OUTPUT, module_version)
    with ZipFile(OUTPUT) as package, ZipFile(BASE) as tested:
        if set(package.namelist()) != set(tested.namelist()):
            raise ValueError("Output entry list differs")
        hashes = dict((path, digest) for digest, path in (
            line.split("  ", 1) for line in package.read("runtime.sha256").decode().splitlines()))
        if set(hashes) != set(package.namelist()) - {"runtime.sha256"}:
            raise ValueError("Incomplete integrity manifest")
        for path, expected in hashes.items():
            with package.open(path) as stream:
                actual = hashlib.file_digest(stream, "sha256").hexdigest()
            if actual != expected:
                raise ValueError(f"Integrity mismatch: {path}")
            if path != "module.prop":
                with tested.open(path) as stream:
                    if hashlib.file_digest(stream, "sha256").hexdigest() != actual:
                        raise ValueError(f"Unexpected change in {path}")
