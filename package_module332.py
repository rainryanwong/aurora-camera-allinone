"""Integrate the tested Classic Provider and Compat hooks in All in One 2.1.17."""

import argparse
from pathlib import Path
from tempfile import TemporaryDirectory
from zipfile import ZipFile

from package_module310 import RELEASE, ROOT, write_module
from package_module331 import OUTPUT as BASE


OUTPUT = RELEASE / 'camera68_aurora_allinone_v2.1.17_Stock1770_Compat0317_LiveMotion053_AUTH.zip'
PROVIDER = Path(
    'D:/cam18pm/analysis/leica-classic-pipeline-20261010/continuation-20261117/'
    'classic-telephoto/release/AuroraClassicNative-Provider-0.4.29.zip'
)
COMPAT = RELEASE / 'CameraCompat-0.3.17.apk'


def replace_once(source, old, new):
    if source.count(old) != 1:
        raise ValueError(f'Unexpected baseline near {old[:80]!r}')
    return source.replace(old, new, 1)


def installer(source):
    marker = 'ui_print "- 使用前请禁用独立 NaturalTuning 模块及其 LSP，并重启"\n'
    before, after = source.split(marker)
    after = replace_once(after, 'ui_print "- 请禁用独立 Aurora Phoenix Watermark/Filters，避免重复加载"\n', '')
    after = replace_once(after, 'ui_print "- 请禁用独立 AUTHVignette 和 Q0Fix 等重复功能模块"\n',
                         'ui_print "- 请禁用独立 Q0Fix 等重复功能模块"\n')
    # All mandatory aborts after the consent step restore only this install's changes.
    after = after.replace('abort "', 'install_abort "')
    after = replace_once(after, 'set_perm_recursive "$MODPATH/open-gate-sensors"',
                         'for f in control.sh service.sh runtime/worker_service runtime/scope_bridge; do\n'
                         '  set_perm "$MODPATH/classic/$f" 0 0 0755\n'
                         'done\nset_perm_recursive "$MODPATH/open-gate-sensors"')
    after = replace_once(after, '/system/bin/sh "$MODPATH/lsp-setup.sh" apply',
                         'classic_retire_provider || install_abort "迁移独立 Provider 失败"\n'
                         '/system/bin/sh "$MODPATH/lsp-setup.sh" apply')
    return before + '''. "$MODPATH/classic-migrate.sh" || abort "无法载入经典风格迁移"
. "$MODPATH/phoenix-conflicts.sh" || abort "无法载入 Phoenix 检测"
phoenix_check_conflicts
phoenix_disable_conflicts
install_abort() {
  classic_restore_provider || ui_print "独立 Provider 状态恢复失败"
  phoenix_restore_conflicts || ui_print "Phoenix 状态恢复失败"
  abort "$1"
}
classic_inherit_setting || install_abort "无法继承新经典设置"
''' + after


def classic_payload(provider):
    entries = {
        'classic/' + name: provider.read(name)
        for name in provider.namelist()
        if name.startswith('runtime/') or name in ('README.ijg', 'LICENSE-libjpeg-headers.md')
    }
    service = provider.read('service.sh').decode()
    service = service.replace('"$MODDIR/disable"', '"${MODDIR%/*}/disable"')
    service = service.replace('"$MODDIR/remove"', '"${MODDIR%/*}/remove"')
    # Publish a failed launch if the pre-supervisor checks or detached exec fail.
    service = replace_once(service, 'BASE=/data/vendor/camera/aurora_classic_native',
                           "trap 'rc=$?; [ \"$rc\" = 0 ] || setprop sys.aurora.classic.enabled 0' EXIT\n"
                           'BASE=/data/vendor/camera/aurora_classic_native')
    entries['classic/service.sh'] = service.encode()
    name = 'classic/runtime/supervisor.sh'
    supervisor = entries[name].decode()
    supervisor = supervisor.replace('"$MODDIR/disable"', '"${MODDIR%/*}/disable"')
    supervisor = supervisor.replace('"$MODDIR/remove"', '"${MODDIR%/*}/remove"')
    supervisor = replace_once(supervisor, 'exit 2;;', 'setprop sys.aurora.classic.enabled 0; exit 2;;')
    supervisor = replace_once(supervisor, '    rm -f "$ROOT/supervisor.pid"',
                              '    rm -f "$ROOT/supervisor.pid"\n'
                              '    if overlay_detached; then setprop sys.aurora.classic.enabled 0;\n'
                              '    else setprop sys.aurora.classic.enabled error; fi')
    supervisor = replace_once(supervisor, '"$ROOT/scope_bridge" "$camera_uid"',
                              'setprop sys.aurora.classic.enabled 1\n"$ROOT/scope_bridge" "$camera_uid"')
    entries[name] = supervisor.encode()
    entries['classic/control.sh'] = (ROOT / 'installer/classic-control.sh').read_bytes()
    return entries


def module_updates(previous, lsp_setup):
    with ZipFile(PROVIDER) as provider:
        updates = classic_payload(provider)
    updates['camera-compat.apk'] = COMPAT.read_bytes()
    updates['camera-lsp-setup.jar'] = lsp_setup.read_bytes()
    updates['phoenix-conflicts.sh'] = (ROOT / 'installer/phoenix-conflicts.sh').read_bytes()
    updates['classic-migrate.sh'] = (ROOT / 'installer/classic-migrate.sh').read_bytes()
    help_path = 'webroot/feature-help.js'
    help_keys = ('  NewClassicSave:', '  NewClassicProvider:')
    current = (ROOT / help_path).read_text('utf-8').splitlines()
    additions = [next(line for line in current if line.startswith(key)) for key in help_keys]
    additions.append("  'classic-provider': ['显示新经典 Provider 在本次启动中的挂载状态。', '切换新经典后重新打开相机并刷新；遇到错误可导出诊断日志。'],")
    anchor = 'window.auroraHelp = {\n'
    updates[help_path] = replace_once(previous.read(help_path).decode(), anchor,
                                      anchor + '\n'.join(additions) + '\n').encode()
    updates['webroot/groups.js'] = replace_once(
        previous.read('webroot/groups.js').decode(), '"compat": {',
        '"compat": {"NewClassicSave": "HDR 原片保存", "NewClassicProvider": "新徕卡经典", '
    ).encode()
    updates['webroot/app.js'] = replace_once(
        previous.read('webroot/app.js').decode(), 'const mountNames = {\n',
        "const mountNames = {\n  'classic-provider': '新徕卡经典底层组件',\n"
    ).encode()
    updates['module.prop'] = replace_once(previous.read('module.prop'),
                                          b'version=2.1.16\nversionCode=20117\n',
                                          b'version=2.1.17\nversionCode=20118\n')
    updates['customize.sh'] = installer(previous.read('customize.sh').decode()).encode()
    updates['service.sh'] = replace_once(
        previous.read('service.sh'),
        b'# Activate at the same early service stage',
        b'/system/bin/sh "$MODDIR/classic/control.sh" boot >> "$LOG" 2>&1 || echo "Classic boot request failed" >> "$LOG"\n\n'
        b'# Activate at the same early service stage'
    )
    updates['uninstall.sh'] = replace_once(
        previous.read('uninstall.sh'), b'ACCOUNT_RC=0',
        b'touch "$MODDIR/classic/runtime/stop"\nACCOUNT_RC=0'
    )
    diagnostics = previous.read('webroot/diagnostics.sh').decode()
    diagnostics = replace_once(diagnostics, '    natural_status\n',
                               '''    case "$(getprop sys.aurora.classic.enabled)" in
        1) classic_state=mounted ;;
        0) classic_state=off ;;
        error) classic_state=mount-error ;;
        *) classic_state=waiting ;;
    esac
    printf 'mount\\tclassic-provider\\t%s\\t/odm/lib64/camera/plugins/com.xiaomi.plugin.auroraclassicnative.so\\tclassic/runtime/service.log\\n' "$classic_state"
    natural_status
''')
    diagnostics = replace_once(diagnostics, 'aux-relay.log auth239/mount.log',
                               'classic/runtime/service.log aux-relay.log auth239/mount.log')
    updates['webroot/diagnostics.sh'] = diagnostics.encode()
    return updates


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('lsp_setup', type=Path, help='camera-lsp-setup.jar from the updated installer build')
    args = parser.parse_args()
    if OUTPUT.exists():
        raise FileExistsError(OUTPUT)
    with TemporaryDirectory(dir=RELEASE) as directory:
        staged = Path(directory) / OUTPUT.name
        write_module(BASE, staged, lambda previous: module_updates(previous, args.lsp_setup))
        staged.rename(OUTPUT)
    print(OUTPUT)
