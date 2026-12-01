"""Package Compat's HDR index repair for the stock and framed photo outputs."""
from package_module310 import RELEASE, write_module
from package_module332 import replace_once
from package_module333 import OUTPUT as BASE


OUTPUT = RELEASE / 'camera68_aurora_allinone_v2.1.19_Stock1770_Compat0318_LiveMotion053_AUTH.zip'


def module_updates(previous):
    return {
        'module.prop': replace_once(previous.read('module.prop'),
                                    b'version=2.1.18\nversionCode=20119\n',
                                    b'version=2.1.19\nversionCode=20120\n'),
        'camera-compat.apk': (RELEASE / 'CameraCompat-0.3.18.apk').read_bytes(),
    }


if __name__ == '__main__':
    if OUTPUT.exists():
        raise FileExistsError(OUTPUT)
    write_module(BASE, OUTPUT, module_updates)
