"""Keep the device graph selector for the OS4 camera stack that crashes with the legacy selector."""

from package_module310 import RELEASE, write_module
from package_module332 import replace_once
from package_module347 import OUTPUT as BASE

OUTPUT = RELEASE / "camera68_aurora_allinone_v2.1.33_Stock1770_Compat0324_LiveMotion055_AUTH.zip"


def updates(previous):
    prepare = b'  cp "$MODDIR/natural-payload/$name" "$STAGE/$name"'
    decide = b'''  if [ "$name" = com.qti.feature2.gs.sm8650.so ]; then
    graph_build=$(readelf -n "$(target_for "$name")" | "$BB" awk '/NT_GNU_BUILD_ID/ {print $NF; exit}')
    if [ "$graph_build" = 6d50ce41867c4843cf538c757a476a90 ]; then
      system_graph=1
      echo 'natural_graph=system: legacy selector crashes in GetFeatureHint with this camera stack'
      continue
    fi
  fi
'''
    activate = replace_once(previous.read("natural-activate.sh"), b"COUNT=0\n", b"system_graph=0\nCOUNT=0\n")
    activate = replace_once(activate, prepare, decide + prepare)
    mount = b'  target=$(target_for "$name") || fail'
    activate = replace_once(activate, mount, b'  if [ "$name" = com.qti.feature2.gs.sm8650.so ] && [ "$system_graph" = 1 ]; then continue; fi\n' + mount)
    diagnostics = previous.read("webroot/diagnostics.sh")
    graph = next(line for line in diagnostics.splitlines() if b"check_mount 'natural-graph'" in line)
    diagnostics = replace_once(diagnostics, graph, b'''    if grep -q '^natural_graph=system:' "$module/natural-activation.log" 2>/dev/null; then
        printf 'mount\\tnatural-graph\\tskipped\\t/odm/lib64/com.qti.feature2.gs.sm8650.so\\tnatural-activation.log\\n'
    else
    ''' + graph + b'\n    fi')
    return {
        "module.prop": replace_once(previous.read("module.prop"),
                                    b"version=2.1.32\nversionCode=20133\n",
                                    b"version=2.1.33\nversionCode=20134\n"),
        "natural-activate.sh": activate,
        "webroot/diagnostics.sh": diagnostics,
    }


if __name__ == "__main__":
    write_module(BASE, OUTPUT, updates)
