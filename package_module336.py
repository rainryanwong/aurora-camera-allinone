"""Include RGB frame saving for the camera's EXIF-only JPEG writer."""
from package_module310 import RELEASE, write_module
from package_module332 import replace_once
from package_module335 import OUTPUT as BASE


OUTPUT = RELEASE / 'camera68_aurora_allinone_v2.1.21_Stock1770_Compat0320_LiveMotion053_AUTH.zip'


def module_updates(previous):
    return {
        'module.prop': replace_once(previous.read('module.prop'),
                                    b'version=2.1.20\nversionCode=20121\n',
                                    b'version=2.1.21\nversionCode=20122\n'),
        'camera-compat.apk': (RELEASE / 'CameraCompat-0.3.20.apk').read_bytes(),
    }


if __name__ == '__main__':
    if OUTPUT.exists():
        raise FileExistsError(OUTPUT)
    write_module(BASE, OUTPUT, module_updates)
