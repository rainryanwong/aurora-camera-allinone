"""Include the editor-only JPEG/R primary image length repair."""
from package_module310 import RELEASE, write_module
from package_module332 import replace_once
from package_module336 import OUTPUT as BASE


OUTPUT = RELEASE / 'camera68_aurora_allinone_v2.1.22_Stock1770_Compat0321_LiveMotion053_AUTH.zip'


def module_updates(previous):
    groups = 'webroot/groups.js'
    help_file = 'webroot/feature-help.js'
    return {
        'module.prop': replace_once(previous.read('module.prop'),
                                    b'version=2.1.21\nversionCode=20122\n',
                                    b'version=2.1.22\nversionCode=20123\n'),
        'camera-compat.apk': (RELEASE / 'CameraCompat-0.3.21.apk').read_bytes(),
        groups: replace_once(previous.read(groups).decode(), '"editor": {',
                             '"editor": {"EditorMpfSave": "编辑器 HDR 原片保存", ').encode(),
        help_file: replace_once(previous.read(help_file).decode(), '  EditorAbi250:',
                                "  EditorMpfSave: ['编辑器另存 HDR 照片时，按增益图的实际起点校正主图长度。', "
                                "'在小米相册里移除徕卡边框并另存，检查新文件的主图长度和增益图起点是否一致。'],\n"
                                '  EditorAbi250:').encode(),
    }


if __name__ == '__main__':
    if OUTPUT.exists():
        raise FileExistsError(OUTPUT)
    write_module(BASE, OUTPUT, module_updates)
