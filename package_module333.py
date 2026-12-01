"""Package the on-device verified Android shell locking fix for Classic."""
from package_module310 import RELEASE, ROOT, write_module
from package_module332 import OUTPUT as BASE, replace_once


OUTPUT = RELEASE / 'camera68_aurora_allinone_v2.1.18_Stock1770_Compat0317_LiveMotion053_AUTH.zip'


def module_updates(previous):
    return {
        'module.prop': replace_once(previous.read('module.prop'),
                                    b'version=2.1.17\nversionCode=20118\n',
                                    b'version=2.1.18\nversionCode=20119\n'),
        'classic/control.sh': (ROOT / 'installer/classic-control.sh').read_bytes(),
    }


if __name__ == '__main__':
    if OUTPUT.exists():
        raise FileExistsError(OUTPUT)
    write_module(BASE, OUTPUT, module_updates)
