"""Package the same-shot RGB gain map for removable Leica frames."""
from package_module310 import RELEASE, write_module
from package_module332 import replace_once
from package_module334 import OUTPUT as BASE


OUTPUT = RELEASE / 'camera68_aurora_allinone_v2.1.20_Stock1770_Compat0319_LiveMotion053_AUTH.zip'


def module_updates(previous):
    groups = 'webroot/groups.js'
    help_file = 'webroot/feature-help.js'
    return {
        'module.prop': replace_once(previous.read('module.prop'),
                                    b'version=2.1.19\nversionCode=20120\n',
                                    b'version=2.1.20\nversionCode=20121\n'),
        'camera-compat.apk': (RELEASE / 'CameraCompat-0.3.19.apk').read_bytes(),
        groups: replace_once(previous.read(groups).decode(), '"compat": {',
                             '"compat": {"NewClassicFrameRgb": "徕卡边框彩色高光", ').encode(),
        help_file: replace_once(previous.read(help_file).decode(), '  NewClassicSave:',
                                "  NewClassicFrameRgb: ['为可移除的徕卡边框复用同次拍摄的 RGB 增益，保留无框原图。', "
                                "'启用新徕卡经典与徕卡边框后拍摄 HDR 照片，在相册查看高光并试用移除水印。'],\n"
                                '  NewClassicSave:').encode(),
    }


if __name__ == '__main__':
    if OUTPUT.exists():
        raise FileExistsError(OUTPUT)
    write_module(BASE, OUTPUT, module_updates)
