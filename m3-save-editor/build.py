"""Build the independent M3 JPEG/editor component for a selected stock APK."""
import argparse
import json
import os
from pathlib import Path
import re
import shutil
import sys
import tempfile
import zipfile

SOURCE = Path(__file__).resolve().parent
ROOT = SOURCE.parent
sys.path.insert(0, str(ROOT))
from build_lsp import BT, DEFAULT_KEYSTORE, JAVA, SDK, run, sha256


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("camera", type=Path)
    camera = parser.parse_args().camera.resolve()
    release = ROOT / "release"
    apk = release / "Aurora-M3-save-editor-0.10.apk"
    work = Path(tempfile.mkdtemp(prefix="m3-save-07-", dir=ROOT / "build"))
    classes = work / "classes"
    classes.mkdir()
    run([JAVA / "javac.exe", "-encoding", "UTF-8", "-d", classes,
         ROOT / "src/com/aurora/camera/compat/editor/abi250/Dex250.java",
         SOURCE / "StockWriterBindings.java"], work, "compile")
    run([JAVA / "java.exe", "-cp", classes, "StockWriterBindings", camera], work, "bind")
    owner, method, field = (work / "bind.stdout.bin").read_text().strip().split("\t")
    tree = work / "source"
    tree.mkdir()
    for name in ("apktool.yml", "AndroidManifest.xml"):
        shutil.copyfile(SOURCE / name, tree / name)
    for name in ("smali", "res", "assets"):
        shutil.copytree(SOURCE / name, tree / name)
    binding = tree / "smali/com/prometheus/camera/m3/StockWriter.smali"
    text = ".class final Lcom/prometheus/camera/m3/StockWriter;\n.super Ljava/lang/Object;\n"
    for key, value in (("OWNER", owner), ("METHOD", method), ("TASK", field)):
        text += f".field public static final {key}:Ljava/lang/String; = {json.dumps(value)}\n"
    binding.write_text(text, encoding="utf-8")
    run([JAVA / "java.exe", "-jar", "D:/DevTools/apktool/apktool.jar", "b", tree,
         "-o", work / "unsigned.apk"], work, "assemble")
    diagnostics = ROOT / "src/com/aurora/camera/diagnostics"
    journal = work / "journal"
    journal.mkdir()
    sources = [SOURCE / "BridgeDiagnostics.java", diagnostics / "HookDiagnostics.java",
               diagnostics / "ObservedHook.java", *(ROOT / "api-stubs").rglob("*.java")]
    run([JAVA / "javac.exe", "--release", "8", "-encoding", "UTF-8", "-cp", SDK, "-d", journal,
         *sources], work, "compile-journal")
    run([JAVA / "jar.exe", "cf", work / "journal.jar", "-C", journal, "com"], work, "jar")
    dex = work / "dex"
    dex.mkdir()
    run([BT / "d8.bat", "--min-api", "31", "--lib", SDK, "--output", dex, work / "journal.jar"], work, "dex")
    with zipfile.ZipFile(work / "unsigned.apk", "a") as unsigned:
        unsigned.write(dex / "classes.dex", "classes2.dex")
    run([BT / "zipalign.exe", "-P", "16", "-f", "4", work / "unsigned.apk", work / "aligned.apk"], work, "align")
    signed = work / apk.name
    signer = BT / "apksigner.bat"
    run([signer, "sign", "--ks", os.environ.get("AURORA_LSP_KEYSTORE", DEFAULT_KEYSTORE),
         "--ks-key-alias", os.environ.get("AURORA_LSP_KEY_ALIAS", "m3probe"),
         "--ks-pass", "env:AURORA_LSP_KS_PASS", "--key-pass", "env:AURORA_LSP_KEY_PASS",
         "--out", signed, work / "aligned.apk"], work, "sign")
    cert = r"certificate SHA-256 digest: ([a-f0-9]{64})"
    baseline = ROOT.parent / "aurora-camera-allinone/release/Aurora-M3-save-editor-0.5.apk"
    def certificate(path, label):
        return re.search(cert, run([signer, "verify", "--verbose", "--print-certs", path], work, label))[1]
    digest = certificate(signed, "signature")
    if digest != certificate(baseline, "baseline-signature"):
        raise ValueError("M3 component signer changed")
    badging = run([BT / "aapt.exe", "dump", "badging", signed], work, "badging")
    identity = "package: name='com.prometheus.camera.m3v16save' versionCode='2011007' versionName='Aurora-M3-v16-save-editor-v0.10'"
    if identity not in badging:
        raise ValueError("M3 package identity differs")
    run([BT / "zipalign.exe", "-c", "-P", "16", "4", signed], work, "alignment")
    with zipfile.ZipFile(signed) as z:
        if z.testzip() or z.read("assets/xposed_init").decode().strip() != "com.prometheus.camera.m3.M3SaveOnly":
            raise ValueError("Invalid signed M3 component")
    report = dict(package="com.prometheus.camera.m3v16save", version="Aurora-M3-v16-save-editor-v0.10",
                  version_code=2011007, signer_sha256=digest, sha256=sha256(signed),
                  target_stock_apk_sha256=sha256(camera), writer=owner + "." + method, payload=field)
    shutil.copyfile(signed, apk)
    apk.with_suffix(".json").write_text(json.dumps(report, indent=2) + "\n", encoding="utf-8")
    print(apk, report)


if __name__ == "__main__":
    main()
