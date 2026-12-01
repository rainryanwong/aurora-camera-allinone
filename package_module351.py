"""Generate the fixed HDR overlay from the installed ODM library at early boot."""
from package_module306 import TOOL, build_odm_compat
from package_module310 import ROOT, RELEASE, write_module
from package_module332 import replace_once
from package_module345 import TARGET, PAYLOAD
from package_module350 import OUTPUT as BASE

OUTPUT = RELEASE / "camera68_aurora_allinone_v2.1.36_Stock1770_Compat0324_LiveMotion055_AUTH.zip"
BUILD = ROOT / "build/module351"


def updates(previous):
    BUILD.mkdir(parents=True, exist_ok=True)
    script = previous.read("post-fs-data.sh")
    old = f'if "$BB" mount -o bind "$MODDIR/{PAYLOAD}" "$hdr_target"; then'
    mount = """hdr_stage="$MODDIR/fixed-hdr.generated.so"
if ! "$MODDIR/bin/odm-compat" fixed-hdr "$hdr_target" "$hdr_stage.new"; then
    echo "fixed_hdr_mount=failed: prepare (see preceding error)"
elif ! chmod 0644 "$hdr_stage.new" || ! chcon u:object_r:vendor_file:s0 "$hdr_stage.new" || ! mv -f "$hdr_stage.new" "$hdr_stage"; then
    echo "fixed_hdr_mount=failed: stage"
elif "$BB" mount -o bind "$hdr_stage" "$hdr_target"; then"""
    check = f"""check_mount 'fixed-hdr' '{PAYLOAD}' '{TARGET}' mount.log "$module/{PAYLOAD}" """
    replacement = f"""check_mount 'fixed-hdr' '{TOOL}' '{TARGET}' mount.log "$module/fixed-hdr.generated.so" """
    return {
        TOOL: build_odm_compat(BUILD),
        "post-fs-data.sh": replace_once(script, old.encode(), mount.encode()),
        "webroot/diagnostics.sh": replace_once(previous.read("webroot/diagnostics.sh"),
                                               check.rstrip().encode(), replacement.rstrip().encode()),
        "module.prop": replace_once(previous.read("module.prop"),
                                    b"version=2.1.35\nversionCode=20136\n",
                                    b"version=2.1.36\nversionCode=20137\n"),
    }


if __name__ == "__main__":
    write_module(BASE, OUTPUT, updates, omit=(PAYLOAD,))
