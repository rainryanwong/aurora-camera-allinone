
from pathlib import Path
from zipfile import ZipFile, ZIP_DEFLATED
from concurrent.futures import ThreadPoolExecutor
import hashlib, os, shutil, subprocess
R = Path(__file__).resolve().parent
SDK = Path("D:/DevTools/AndroidSdk")
JDK = Path("D:/DevTools/jdks/jdk-21.0.12.1+1/bin")
NDK = SDK / "ndk/29.0.14206865/toolchains/llvm/prebuilt/windows-x86_64/bin"
TOOLS = SDK / "build-tools/36.0.0"
API = SDK / "platforms/android-37.0/android.jar"
STUBS = Path("D:/cam18pm/branches/aurora-camera-allinone/api-stubs")
RELEASE = R / "release"
WORK = R / "build-native"
MODULE = WORK / "module"
RT = MODULE / "runtime"
NATIVE = RT / "native"
REF = R / "references"
ENV = dict(os.environ, TMP=str(WORK), TEMP=str(WORK), TMPDIR=str(WORK))
MAIN_CLASS = "com.aurora.classic.perf2.ClassicHook"

def run(*args):
    subprocess.run([str(arg) for arg in args], cwd=R, env=ENV, check=True)

def sha(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()

def cxx(out, *files, extras=(), shared=False):
    flags = ["-shared", "-fPIC", "-fvisibility=hidden", "-Wl,-z,relro,-z,now"] if shared else [
        "-fPIE", "-pie", "-static-libstdc++"]
    run(NDK/"clang++.exe", "--target=aarch64-linux-android29", "-std=c++17", "-O2",
        "-ffp-contract=off", "-Wall", "-Wextra", "-Werror", "-Wl,--strip-debug",
        *flags, *files, *extras, "-o", out)

def native():
    NATIVE.mkdir(parents=True, exist_ok=True)
    cxx(RT/"worker_service","runtime/worker_service.cpp")
    cxx(RT/"scope_bridge","runtime/scope_bridge.cpp")
    runtime=("-static-libstdc++","-llog","-ldl","-Wl,--exclude-libs,ALL,--no-undefined")
    cxx(NATIVE/".aurora-engine.bin","provider/shot.cpp","provider/codec.cpp","runtime/classic_parameters.cpp",
        shared=True,extras=(*runtime,"-lnativewindow","-Wl,-soname,.aurora-engine.bin"))
    engine=(*runtime,f"-L{NATIVE}","-l:.aurora-engine.bin", "-Wl,-rpath,$ORIGIN:$ORIGIN/.aurora-native")
    cxx(NATIVE/"binding_proxy.so","provider/binding_proxy.cpp",shared=True,extras=(
        "-DAURORA_SHADOW_IMAGE=1","-DAURORA_SHADOW_ROUTE=1","-DAURORA_FEATURE4_IMAGE=1","-DAURORA_USE_LSP_SCOPE=1",
        *engine,"-Wl,-soname,binding_proxy.so"))
    cxx(NATIVE/"face_ldc.bin","provider/face_ldc.cpp",shared=True,
        extras=(*engine,"-lGLESv3","-Wl,--strip-debug,-soname,libacGLv3.so"))
    for name,src in (
        ("com.xiaomi.plugin.auroraclassicnative.so","sdr_tap.cpp"),
        ("com.xiaomi.plugin.jpegrAggr.so","aggregate_proxy.cpp"),
    ):
        bridge=("-l:binding_proxy.so",) if src=="sdr_tap.cpp" else ()
        cxx(NATIVE/name,"provider/"+src,shared=True,extras=(*engine,*bridge,"-lnativewindow",f"-Wl,-soname,{name}"))


if __name__ == "__main__":
    native()
