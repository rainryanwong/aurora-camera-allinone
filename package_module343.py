"""Integrate the main-camera SR/MFNR fix and session-scoped fast Classic switching."""
from pathlib import Path

from package_module310 import RELEASE, ROOT, write_module
from package_module332 import replace_once
from package_module342 import OUTPUT as BASE


NATIVE = Path("D:/Codex/2026-12-01/classic-main-sr/runtime")
OUTPUT = RELEASE / "camera68_aurora_allinone_v2.1.28_Stock1770_Compat0324_LiveMotion055_AUTH.zip"


def updates(previous):
    def patch(name, pairs):
        data = previous.read(name).decode("utf-8")
        for old, new in pairs:
            data = replace_once(data, old, new)
        return data.encode("utf-8")

    updates = {
        "module.prop": patch("module.prop", [("version=2.1.27\nversionCode=20128",
                                              "version=2.1.28\nversionCode=20129")]),
        "camera-compat.apk": (ROOT / "build/classic-fast-0324/release/CameraCompat-0.3.24.apk").read_bytes(),
        "classic/control.sh": (ROOT / "installer/classic-control.sh").read_bytes(),
        "classic/runtime/supervisor.sh": (ROOT / "installer/classic-supervisor.sh").read_bytes(),
        "webroot/diagnostics.sh": patch("webroot/diagnostics.sh", [
            ("0) classic_state=off ;;", """0) classic_state=off
            resident=$(getprop sys.aurora.classic.provider)
            if [ -n "$resident" ] && [ "$resident" = "$(getprop init.svc_debug_pid.vendor.camera-provider)" ]; then
                classic_state=standby
            fi ;;"""),
            ("failed-uid) classic_state=", 'failed-scope) classic_state=start-error; classic_reason="未能建立新经典作用域标记" ;;\n        failed-uid) classic_state='),
        ]),
        "webroot/app.js": patch("webroot/app.js", [
            ("  'start-error':", "  standby: ['处理已关闭 · 组件常驻', 'muted'],\n  'start-error':"),
        ]),
        "webroot/feature-help.js": patch("webroot/feature-help.js", [
            ("显示新经典 Provider 在本次启动中的挂载状态。",
             "首次启用会加载底层组件。之后关闭会停用新经典处理，组件保留到本次开机结束，再次开启可快速生效。"),
        ]),
    }
    for name in (".aurora-engine.bin", "binding_proxy.so", "com.xiaomi.plugin.auroraclassicnative.so"):
        updates["classic/runtime/native/" + name] = (NATIVE / name).read_bytes()
    return updates


if __name__ == "__main__":
    write_module(BASE, OUTPUT, updates)
