"""Carry the existing Natural tag filter into the OS4 graph selector's SetTag call."""
import io
import struct
import sys

sys.path.insert(0, "D:/cam18pm/tools/native_analysis")
from elftools.elf.elffile import ELFFile


def build_graph(stock, legacy):
    image = ELFFile(io.BytesIO(stock))
    symbols = image.get_section_by_name(".dynsym")
    owner = next(s for s in symbols.iter_symbols() if "ChxUtils18FillTuningModeData" in s.name)
    start = owner["st_value"]
    offset = next(image.address_offsets(start))
    body = stock[offset:offset + owner["st_size"]]
    # OS4 loads the metadata handle from x22 and calls its SetTag entry through x16.
    call = bytes.fromhex("d02640f9e2e3009101a845b983078052c00240f9e4031f2a00023fd6")
    if body.count(call) != 1:
        raise ValueError("expected one metadata SetTag call with the 60-byte tuning record")
    site = body.index(call) + len(call) - 4
    old_start, old_end = 0x155278, 0x155fcd
    code = bytearray(legacy[old_start:old_end])
    # All direct branches and data references of the live filter stay in its copied range.
    # Its three metadata reads use the OS4 caller's handle. Restore and invoke its setter.
    for address in (0x15534c, 0x155350, 0x155354, 0x155390, 0x155394,
                    0x155398, 0x1553ec, 0x1553f0, 0x1557bc):
        at = address - old_start
        word, = struct.unpack_from("<I", code, at)
        if address in (0x15534c, 0x155390):
            assert word & 31 == 21
            word += 1
        elif address == 0x1557bc:
            assert word == 0xd63f0220
            word = 0xd63f0200
        else:
            assert (word >> 5) & 31 == 21
            word += 32
        struct.pack_into("<I", code, at, word)
    # The old executable segment has insufficient padding. Give the filter its own
    # read-only executable segment, retaining every original function and relative layout.
    align = 0x4000
    file_offset = (len(stock) + align - 1) & -align
    end = max(s["p_vaddr"] + s["p_memsz"] for s in image.iter_segments() if s["p_type"] == "PT_LOAD")
    address = (end + align - 1) & -align
    count = image["e_phnum"]
    table_size = 56 * (count + 1)
    assert image["e_phentsize"] == 56
    entry = (table_size + 15) & -16
    output = bytearray(stock)
    table = bytearray(stock[image["e_phoff"]:image["e_phoff"] + count * 56])
    phdr = next(i for i,s in enumerate(image.iter_segments()) if s["p_type"] == "PT_PHDR")
    struct.pack_into("<5Q", table, phdr*56 + 8, file_offset, address, address, table_size, table_size)
    size = entry + len(code)
    table.extend(struct.pack("<II6Q", 1, 5, file_offset, address, address, size, size, align))
    distance = address + entry - (start + site)
    assert distance % 4 == 0 and 0 < distance < 1 << 27
    struct.pack_into("<I", output, offset + site, 0x94000000 | (distance // 4))
    struct.pack_into("<Q", output, 32, file_offset)
    struct.pack_into("<H", output, 56, count + 1)
    return bytes(output).ljust(file_offset, b"\0") + bytes(table).ljust(entry, b"\0") + code
