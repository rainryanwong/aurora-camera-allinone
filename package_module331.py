"""Package the verified M3 save bridge 0.5 for All in One 2.1.16."""
from package_module310 import RELEASE, write_module
from package_module330 import OUTPUT as BASE

BRIDGE = RELEASE / 'Aurora-M3-save-editor-0.5.apk'
OUTPUT = RELEASE / 'camera68_aurora_allinone_v2.1.16_Stock1770_Compat0316_LiveMotion053_AUTH.zip'


def module_updates(previous):
    properties = previous.read('module.prop')
    old = b'version=2.1.15\nversionCode=20116\n'
    if old not in properties:
        raise ValueError('Expected All in One 2.1.15 metadata')
    return {
        'module.prop': properties.replace(old, b'version=2.1.16\nversionCode=20117\n', 1),
        'm3-save-editor.apk': BRIDGE.read_bytes(),
    }


if __name__ == '__main__':
    write_module(BASE, OUTPUT, module_updates)
