"""Expose the independent checks in the existing WebUI diagnostics."""
import json
from package_module310 import RELEASE, ROOT, write_module
from package_module332 import replace_once
from package_module339 import OUTPUT as BASE

OUTPUT = RELEASE / 'camera68_aurora_allinone_v2.1.25_Stock1770_Compat0322_LiveMotion055_AUTH.zip'
GROUPS = {
    'compat': {'AiDebugMenu':'AI 帮拍调试界面','DirectorReferenceLines':'导演参考线',
               'DirectorRecordingFormats':'导演录像格式','ModuleResources':'模块内置素材'},
    'live-motion': {'MasterVideoWindow':'主角运镜视频片段','MasterTargetZoom':'主角运镜目标变焦',
                    'MasterAntibanding':'主角运镜防频闪'},
    'editor': {'EditorPalette':'滤镜调色盘','EditorImageToVideo':'图生视频','EditorPhotoAgent':'AI 修图',
               'EditorDeblur':'去拖影','EditorIdPhoto':'证件照'},
}


def updates(z):
    labels = z.read('webroot/groups.js').decode()
    help_js = z.read('webroot/feature-help.js').decode()
    source = (ROOT/'webroot/feature-help.js').read_text('utf-8').splitlines()
    more = []
    for scope, names in GROUPS.items():
        marker = json.dumps(scope) + ': {'
        additions = {key: label for key, label in names.items() if json.dumps(key) not in labels}
        if additions:
            labels = replace_once(labels, marker, marker + json.dumps(additions,ensure_ascii=False)[1:-1] + ', ')
        for key in names:
            if '  '+key+':' not in help_js:
                more.append(next(line for line in source if line.startswith('  '+key+':')))
    marker = 'window.auroraHelp = {\n'
    return {'webroot/groups.js':labels.encode(),
            'webroot/feature-help.js':replace_once(help_js,marker,marker+'\n'.join(more)+'\n').encode(),
            'module.prop':replace_once(z.read('module.prop'),b'version=2.1.24\nversionCode=20125',
                                       b'version=2.1.25\nversionCode=20126')}


if __name__ == '__main__':
    write_module(BASE, OUTPUT, updates)
