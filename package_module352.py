"""Keep the OS3 main-camera tuning and match OS4's local tone-map inheritance."""
import struct
import zlib
from pathlib import Path

from build_natural_preview import MAIN, model
from package_module310 import RELEASE, write_module
from package_module332 import replace_once
from package_module351 import OUTPUT as BASE

OUTPUT = RELEASE / "camera68_aurora_allinone_v2.1.37_Stock1770_Compat0324_LiveMotion055_AUTH.zip"
OLD = Path("D:/cam18pm/analysis/aurora-stock-306-gs-20261117") / MAIN
NEW = Path("D:/Codex/2026-12-01/os4-natural-main/stock4.bin")


def os4_tuning(overlay):
    old, old_data, old_tree = model.sections(OLD.read_bytes())
    new, new_data, new_tree = model.sections(NEW.read_bytes())
    if (old_data, old_tree) != (new_data, new_tree):
        raise ValueError("stock parameter data or mode tree changed")
    # The OEM renumbered some serialized object IDs after removing the rows.
    # Keep the overlay's IDs: its additional Natural registrations use them.
    new_rows = {row[1:] for row in model.REC.iter_unpack(new)}
    removed = [row for row in model.REC.iter_unpack(old) if row[1:] not in new_rows]
    expected = {(b"bltm12_ife_v2", 3041), (b"bgtm10_ife_v2", 3042), (b"gtm132_ife_v2", 3042)}
    if len(removed) != 3 or {(row[1].split(b"\0")[0], row[2]) for row in removed} != expected:
        raise ValueError("unexpected OS4 stock registration delta")
    result = bytearray(overlay)
    records, _, _ = model.sections(overlay)
    table = struct.unpack_from("<I", overlay, 0xac)[0]
    for row in removed:
        encoded = model.REC.pack(*row)
        index = records.find(encoded)
        if index < 0 or index % model.REC.size or records.find(encoded, index+1) >= 0:
            raise ValueError("missing or duplicate local registration")
        # Standard Chromatix unbound-mode marker. Keep the object addressable
        # by its ID, but let mode lookup inherit the parent as in OEM OS4.
        struct.pack_into("<I", result, table + index + 44, 0xffffffff)
    struct.pack_into("<I", result, len(result)-4, zlib.crc32(memoryview(result)[:-4]))
    return result


def updates(previous):
    # Only choose the tuning variant. All other lenses and activation steps
    # continue through the same path, including the separate graph selection.
    copy = b'  cp "$source" "$STAGE/$name"'
    select = f'''  if [ "$name" = {MAIN} ] && [ "$(getprop ro.mi.os.version.code)" = 4 ]; then
    source="$MODDIR/natural-os4/$name"
    echo 'natural_main_source=natural-os4'
  fi
'''.encode()
    check = b'        check_mount "$name" "natural-payload/$name"'
    main_source = f'''        tuning_source=natural-payload
        if [ "$name" = {MAIN} ] && grep -qx 'natural_main_source=natural-os4' "$module/natural-activation.log"; then
            tuning_source=natural-os4
        fi
        check_mount "$name" "$tuning_source/$name"'''.encode()
    return {
        "natural-os4/" + MAIN: os4_tuning(previous.read("natural-payload/" + MAIN)),
        "natural-activate.sh": replace_once(previous.read("natural-activate.sh"), copy, select + copy),
        "webroot/diagnostics.sh": replace_once(previous.read("webroot/diagnostics.sh"), check, main_source),
        "module.prop": replace_once(previous.read("module.prop"), b"version=2.1.36\nversionCode=20137\n",
                                    b"version=2.1.37\nversionCode=20138\n"),
    }


if __name__ == "__main__":
    write_module(BASE, OUTPUT, updates)
