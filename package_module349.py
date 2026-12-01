"""Package the OS4 graph selector and the relocatable Classic offline colour adjustment."""
from pathlib import Path

from build_os4_natural_graph import build_graph
from package_module310 import RELEASE, write_module
from package_module332 import replace_once
from package_module347 import OUTPUT as BASE

INPUT = Path("D:/Codex/2026-12-01/os4-camera-start")
GRAPH = "com.qti.feature2.gs.sm8650.so"
OUTPUT = RELEASE / "camera68_aurora_allinone_v2.1.34_Stock1770_Compat0324_LiveMotion055_AUTH.zip"


def updates(previous):
    copy = b'  cp "$MODDIR/natural-payload/$name" "$STAGE/$name"'
    select = b'''  source="$MODDIR/natural-payload/$name"
  if [ "$name" = com.qti.feature2.gs.sm8650.so ]; then
    build_id=$(readelf -n "$(target_for "$name")" | "$BB" awk '/NT_GNU_BUILD_ID/ {print $NF; exit}')
    if [ "$build_id" = 6d50ce41867c4843cf538c757a476a90 ]; then
      source="$MODDIR/natural-os4/$name"
      echo 'natural_graph_source=natural-os4'
    fi
  fi
  cp "$source" "$STAGE/$name"'''
    diagnostics = previous.read("webroot/diagnostics.sh")
    graph_check = b"    check_mount 'natural-graph' 'natural-payload/com.qti.feature2.gs.sm8650.so'"
    select_source = b'''    graph_source=natural-payload
    if grep -qx 'natural_graph_source=natural-os4' "$module/natural-activation.log"; then graph_source=natural-os4; fi
    check_mount 'natural-graph' "$graph_source/com.qti.feature2.gs.sm8650.so"'''
    return {
        "natural-os4/" + GRAPH: build_graph((INPUT / "stock" / GRAPH).read_bytes(),
                                            previous.read("natural-payload/" + GRAPH)),
        "natural-activate.sh": replace_once(previous.read("natural-activate.sh"), copy, select),
        "classic/runtime/overlay-prepare.dex": (INPUT / "dex/classes.dex").read_bytes(),
        "webroot/diagnostics.sh": replace_once(diagnostics, graph_check, select_source),
        "module.prop": replace_once(previous.read("module.prop"),
                                    b"version=2.1.32\nversionCode=20133\n",
                                    b"version=2.1.34\nversionCode=20135\n"),
    }


if __name__ == "__main__":
    write_module(BASE, OUTPUT, updates)
