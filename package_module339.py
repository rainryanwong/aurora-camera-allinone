"""Repair the Android shell line endings in the integrated Classic controller."""
from package_module310 import RELEASE, ROOT, write_module
from package_module332 import replace_once
from package_module338 import OUTPUT as BASE

OUTPUT = RELEASE / 'camera68_aurora_allinone_v2.1.24_Stock1770_Compat0322_LiveMotion055_AUTH.zip'


def module_updates(previous):
    return {
        'module.prop': replace_once(previous.read('module.prop'), b'version=2.1.23\nversionCode=20124', b'version=2.1.24\nversionCode=20125'),
        'classic/control.sh': (ROOT / 'installer/classic-control.sh').read_text('utf-8').encode('utf-8'),
    }


if __name__ == '__main__':
    write_module(BASE, OUTPUT, module_updates)
