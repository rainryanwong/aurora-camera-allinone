"""Keep the expanded shooting routes specific to JPEG output."""
from package_module310 import RELEASE, write_module
from package_module332 import replace_once
from package_module338 import PROVIDER
from package_module340 import OUTPUT as BASE

OUTPUT = RELEASE / 'camera68_aurora_allinone_v2.1.26_Stock1770_Compat0322_LiveMotion055_AUTH.zip'


def updates(z):
    result = {'module.prop': replace_once(z.read('module.prop'), b'version=2.1.25\nversionCode=20126',
                                         b'version=2.1.26\nversionCode=20127')}
    for name in ('binding_proxy.so','com.xiaomi.plugin.auroraclassicnative.so'):
        result['classic/runtime/native/'+name] = (PROVIDER/'build-native/integrated-2126'/name).read_bytes()
    return result


if __name__ == '__main__':
    write_module(BASE, OUTPUT, updates)
