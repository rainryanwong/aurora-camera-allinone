"""Package the verified Chrome RGB path with independent Classic startup and LSP features."""
from pathlib import Path
from package_module310 import RELEASE, ROOT, write_module
from package_module332 import replace_once
from package_module337 import OUTPUT as BASE

OUTPUT = RELEASE / 'camera68_aurora_allinone_v2.1.23_Stock1770_Compat0322_LiveMotion055_AUTH.zip'
PROVIDER = Path('D:/cam18pm/analysis/leica-classic-pipeline-20261010/continuation-20261117/classic-telephoto')
NATIVE = PROVIDER / 'build-native/integrated-2123'


def module_updates(previous):
    def patch(entry, pairs):
        text = previous.read(entry).decode()
        for before, after in pairs:
            text = replace_once(text, before, after)
        return text.encode()

    state = 'sys.aurora.classic.enabled'
    supervisor = 'classic/runtime/supervisor.sh'
    service = 'classic/service.sh'
    diagnostics = 'webroot/diagnostics.sh'
    app = 'webroot/app.js'
    updates = {
        'module.prop': patch('module.prop', [('version=2.1.22\nversionCode=20123', 'version=2.1.23\nversionCode=20124')]),
        'customize.sh': patch('customize.sh', [('实况运镜0.5.3', '实况运镜0.5.5')]),
        'live-motion.apk': (ROOT/'live-motion/release/6.8Cam-LiveMotion-0.5.5.apk').read_bytes(),
        'camera-compat.apk': (RELEASE/'CameraCompat-0.3.22.apk').read_bytes(),
        'classic/control.sh': (ROOT/'installer/classic-control.sh').read_bytes(),
        'classic/runtime/overlay-prepare.dex': (NATIVE/'overlay-prepare.dex').read_bytes(),
        service: patch(service, [(f'|| setprop {state} 0', f'|| setprop {state} failed-service-$rc')]),
        supervisor: patch(supervisor, [
            ('camera_packages=$(cmd package list packages -U com.android.camera 2>&1)',
             'camera_packages=$(cmd package list packages -U com.android.camera 2>&1) || :'),
            (f'setprop {state} 0; exit 2', f'setprop {state} failed-uid; exit 2'),
            ('stop_bridge() {', 'final_state=0\nstop_bridge() {'),
            (f'if overlay_detached; then setprop {state} 0;', f'if overlay_detached; then setprop {state} "$final_state";'),
            ('result=$?; echo "OVERLAY_START_FAIL', 'result=$?; final_state=failed-start-$result; echo "OVERLAY_START_FAIL'),
            ('echo "PROVIDER_CHANGED', 'final_state=failed-provider\n        echo "PROVIDER_CHANGED')
        ]),
        diagnostics: patch(diagnostics, [
            ('case "$(getprop sys.aurora.classic.enabled)" in',
             'classic_reason=\n    classic_status=$(getprop sys.aurora.classic.enabled)\n    case "$classic_status" in'),
            ('error) classic_state=mount-error ;;',
             'failed-uid) classic_state=start-error; classic_reason="未取得相机 UID" ;;\n'
             '        failed-service-*) classic_state=start-error; classic_reason="启动服务失败，退出码 ${classic_status##*-}" ;;\n'
             '        failed-start-*) classic_state=start-error; classic_reason="准备或启动挂载失败，步骤码 ${classic_status##*-}" ;;\n'
             '        failed-provider) classic_state=start-error; classic_reason="运行中的相机服务发生变化，已撤回挂载" ;;\n'
             '        error) classic_state=mount-error; classic_reason="未确认挂载已完全撤回" ;;'),
            ('classic/runtime/service.log\\n\' "$classic_state"', 'classic/runtime/service.log\\t%s\\n\' "$classic_state" "$classic_reason"')
        ]),
        app: patch(app, [
            ("'mount-error': ['挂载不符', 'error'],", "'mount-error': ['挂载不符', 'error'],\n  'start-error': ['启动失败', 'error'],"),
            ('id: a, state: b, target: c, source: d','id: a, state: b, target: c, source: d, reason: e'),
            ('[mount.target, mount.source]', '[mount.reason, mount.target, mount.source]')
        ])
    }
    for name in ('.aurora-engine.bin','binding_proxy.so','com.xiaomi.plugin.auroraclassicnative.so'):
        updates['classic/runtime/native/'+name] = (NATIVE/name).read_bytes()
    return updates


if __name__ == '__main__':
    write_module(BASE, OUTPUT, module_updates)
