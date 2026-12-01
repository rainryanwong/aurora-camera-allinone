#include "classic_parameters.h"
#include <cmath>
#include <cstdint>
#include <cstring>
#include <fcntl.h>
#include <stdexcept>
#include <sys/mman.h>
#include <sys/stat.h>
#include <unistd.h>

namespace {
constexpr size_t kLutBytes = 14739;
constexpr size_t kLutCount = 108;
constexpr size_t kShadeCount = 22;
constexpr size_t kLutOffset = 4096;
constexpr size_t kShadeOffset = kLutOffset + kLutCount * kLutBytes;
constexpr size_t kFileBytes = kShadeOffset + kShadeCount * 40;
static_assert(kFileBytes == 1596788, "pinned donor length");
struct Reader {
    const unsigned char* data;
    size_t pos, end;
    bool bytes(void* dst, size_t n) {
        if (pos > end || n > end - pos) return false;
        std::memcpy(dst, data + pos, n); pos += n; return true;
    }
    bool u16(unsigned& out) {
        unsigned char v[2];
        if (!bytes(v, 2)) return false;
        out = unsigned(v[0]) | (unsigned(v[1]) << 8); return true;
    }
    bool u32(uint32_t& out) {
        unsigned char v[4];
        if (!bytes(v, 4)) return false;
        out = uint32_t(v[0]) | (uint32_t(v[1]) << 8) |
              (uint32_t(v[2]) << 16) | (uint32_t(v[3]) << 24);
        return true;
    }
    bool f32(float& out) {
        uint32_t bits;
        if (!u32(bits)) return false;
        static_assert(sizeof(out) == sizeof(bits), "32-bit float");
        std::memcpy(&out, &bits, 4);
        return std::isfinite(out);
    }
};
struct CctCell { unsigned low, high, index; };
struct LuxRow { unsigned low, high, count; CctCell cct[4]; };
struct Rows { unsigned count; LuxRow lux[5]; };
struct Model {
    Rows scene[6];
    Rows zoom[5];
    float zoom_key[5];
    float shading[kShadeCount][9];
};
bool read_rows(Reader& rd, Rows& out, unsigned max_index, bool* seen) {
    if (!rd.u16(out.count) || out.count == 0 || out.count > 5) return false;
    unsigned last_high = 0;
    for (unsigned i = 0; i < out.count; ++i) {
        LuxRow& r = out.lux[i];
        if (!rd.u16(r.low) || !rd.u16(r.high) || !rd.u16(r.count) ||
            r.low > r.high || r.high > 999 ||
            (i == 0 ? r.low != 0 : r.low <= last_high) ||
            r.count == 0 || r.count > 4) return false;
        last_high = r.high;
        unsigned last_cct = 0;
        for (unsigned j = 0; j < r.count; ++j) {
            CctCell& c = r.cct[j];
            if (!rd.u16(c.low) || !rd.u16(c.high) || !rd.u16(c.index) ||
                c.low == 0 || c.low > c.high || c.high > 10000 ||
                (j == 0 ? c.low != 1 : c.low <= last_cct) ||
                c.index >= max_index) return false;
            last_cct = c.high;
            seen[c.index] = true;
        }
        if (last_cct != 10000) return false;
    }
    return last_high == 999;
}
bool parse(const unsigned char* data, Model& out) {
    Reader h{data, 0, 1024};
    unsigned n, v, scene_len[6], zoom_len[5];
    if (!h.u16(n) || n != 6) return false;
    for (unsigned& len : scene_len)
        if (!h.u16(len) || len != 204) return false;
    if (!h.u16(v) || v != 1024 || !h.u16(v) || v != kLutOffset ||
        !h.u16(v) || v != 17 || !h.u16(v) || v != 5) return false;
    const unsigned expected_zoom_len[5] = {60,60,54,54,54};
    for (unsigned i = 0; i < 5; ++i)
        if (!h.u16(zoom_len[i]) || zoom_len[i] != expected_zoom_len[i]) return false;
    // Header bytes 32..863 are a documented 832-byte text block; remaining
    // unused header bytes are reserved, not additional LUT/shading records.
    if (h.pos != 32) return false;
    h.pos += 832;
    for (unsigned i = 0; i < 4; ++i)
        if (!h.u16(v) || v != 1) return false;
    h.pos = h.end; // reserved header tail through byte 1023
    static const char* const names[6] = {
        "common", "protrait", "night", "plants", "food", "sunrise_sunset"
    };
    bool lut_seen[kLutCount] = {}, shade_seen[kShadeCount] = {};
    size_t pos = 1024;
    for (unsigned i = 0; i < 6; ++i) {
        if (pos > kLutOffset || scene_len[i] > kLutOffset - pos) return false;
        Reader rd{data, pos, pos + scene_len[i]};
        char name[64];
        if (!rd.bytes(name, sizeof(name))) return false;
        const void* nul = std::memchr(name, 0, sizeof(name));
        if (!nul || std::strcmp(name, names[i]) != 0 ||
            !read_rows(rd, out.scene[i], kLutCount, lut_seen) ||
            rd.pos != rd.end) return false;
        pos = rd.end;
    }
    const float expected_zoom[5] = {0.6f,1.0f,3.0f,4.3f,10.0f};
    for (unsigned i = 0; i < 5; ++i) {
        if (pos > kLutOffset || zoom_len[i] > kLutOffset - pos) return false;
        Reader rd{data, pos, pos + zoom_len[i]};
        if (!rd.f32(out.zoom_key[i]) || out.zoom_key[i] != expected_zoom[i] ||
            !read_rows(rd, out.zoom[i], kShadeCount, shade_seen) ||
            rd.pos != rd.end) return false;
        pos = rd.end;
    }
    // Explicitly account for reserved parameter padding then exactly 108 LUTs.
    if (pos != 2530 || pos > kLutOffset) return false;
    pos = kLutOffset;
    for (bool seen : lut_seen) if (!seen) return false;
    for (bool seen : shade_seen) if (!seen) return false;
    pos += kLutCount * kLutBytes;
    if (pos != kShadeOffset) return false;
    Reader shade{data, pos, kFileBytes};
    for (unsigned i = 0; i < kShadeCount; ++i) {
        uint32_t count;
        if (!shade.u32(count) || count != 9) return false;
        for (float& value : out.shading[i])
            if (!shade.f32(value)) return false;
    }
    return shade.pos == kFileBytes;
}

struct ParameterTable {
    Model model{};
    const unsigned char* data;

    ParameterTable() {
        constexpr char path[] = "/odm/lib64/camera/plugins/.aurora-native/leica_filter_param.bin";
        int fd = open(path, O_RDONLY | O_CLOEXEC);
        if (fd < 0) throw std::runtime_error("cannot open Leica parameters");
        struct stat info{};
        void* mapping = MAP_FAILED;
        if (fstat(fd, &info) == 0 && info.st_size == static_cast<off_t>(kFileBytes))
            mapping = mmap(nullptr, kFileBytes, PROT_READ, MAP_PRIVATE, fd, 0);
        close(fd);
        if (mapping == MAP_FAILED) throw std::runtime_error("cannot map Leica parameters");
        data = static_cast<const unsigned char*>(mapping);
        if (!parse(data, model)) {
            munmap(mapping, kFileBytes);
            throw std::runtime_error("invalid Leica parameters");
        }
    }
    ~ParameterTable() { munmap(const_cast<unsigned char*>(data), kFileBytes); }
    ParameterTable(const ParameterTable&) = delete;
    ParameterTable& operator=(const ParameterTable&) = delete;
};
struct Corners { unsigned index[4]; float weight[4]; };
bool bracket_lux(const Rows& rows, unsigned value,
                 unsigned& lower, unsigned& upper, float& t) {
    for (unsigned i = 0; i < rows.count; ++i) {
        if (value <= rows.lux[i].high) {
            lower = upper = i; t = 0.0f;
            if (i != 0 && value < rows.lux[i].low) {
                lower = i - 1;
                t = float(value - rows.lux[lower].high) /
                    float(rows.lux[i].low - rows.lux[lower].high);
            }
            return true;
        }
    }
    return false;
}
bool bracket_cct(const LuxRow& row, unsigned value,
                 unsigned& lower, unsigned& upper, float& t) {
    for (unsigned i = 0; i < row.count; ++i) {
        if (value <= row.cct[i].high) {
            lower = upper = row.cct[i].index; t = 0.0f;
            if (i != 0 && value < row.cct[i].low) {
                lower = row.cct[i-1].index;
                t = float(value - row.cct[i-1].high) /
                    float(row.cct[i].low - row.cct[i-1].high);
            }
            return true;
        }
    }
    return false;
}
bool corners(const Rows& rows, unsigned lux, unsigned cct, Corners& out) {
    unsigned lo, hi; float t, a, b;
    if (!bracket_lux(rows, lux, lo, hi, t) ||
        !bracket_cct(rows.lux[lo], cct, out.index[0], out.index[1], a) ||
        !bracket_cct(rows.lux[hi], cct, out.index[2], out.index[3], b)) return false;
    out.weight[0] = (1.0f-t)*(1.0f-a);
    out.weight[1] = (1.0f-t)*a;
    out.weight[2] = t*(1.0f-b);
    out.weight[3] = t*b;
    for (float w : out.weight)
        if (!std::isfinite(w) || w < 0.0f || w > 1.0f) return false;
    return true;
}
unsigned scene_index(int detected_scene, bool has_face) {
    if (has_face) return 1;
    switch (detected_scene) {
        case 2: return 4;
        case 3: case 4: case 5: case 6: return 3;
        case 9: case 10: case 14: return 2;
        case 13: return 5;
        default: return 0;
    }
}
} // namespace

bool select_classic_parameters(unsigned lux, unsigned cct,
                               int detected_scene, bool has_face, float zoom, unsigned char lut[14739],
                               float shading[9]) {
    if (!lut || !shading || lux > 999 ||
        cct < 1 || cct > 10000 || !std::isfinite(zoom) || zoom <= 0.0f) return false;
    static const ParameterTable table;
    const Model& model = table.model;
    Corners lc{}, sc{};
    unsigned zoom_table = 0;
    for (unsigned i = 1; i < 5 && model.zoom_key[i] <= zoom; ++i) zoom_table = i;
    if (!corners(model.scene[scene_index(detected_scene, has_face)], lux, cct, lc) ||
        !corners(model.zoom[zoom_table], lux, cct, sc)) return false;
    float selected_shading[9];
    for (unsigned j = 0; j < 9; ++j) {
        float sum = 0.0f;
        for (unsigned i = 0; i < 4; ++i)
            sum = sum + model.shading[sc.index[i]][j] * sc.weight[i];
        if (!std::isfinite(sum)) return false;
        selected_shading[j] = sum;
    }
    if (lc.index[0] == lc.index[1] && lc.index[0] == lc.index[2] &&
        lc.index[0] == lc.index[3]) {
        std::memcpy(lut, table.data + kLutOffset + lc.index[0]*kLutBytes,
                    kLutBytes);
    } else {
        for (size_t j = 0; j < kLutBytes; ++j) {
            float sum = 0.0f;
            for (unsigned i = 0; i < 4; ++i)
                sum = sum + float(table.data[kLutOffset + lc.index[i]*kLutBytes+j]) * lc.weight[i];
            // Saturate legitimate float rounding at 255; positive cast truncates
            // toward zero. No fast-math/FMA: build with -ffp-contract=off.
            if (sum < 0.0f) sum = 0.0f;
            if (sum > 255.0f) sum = 255.0f;
            lut[j] = static_cast<unsigned char>(sum);
        }
    }
    std::memcpy(shading, selected_shading, sizeof(selected_shading));
    return true;
}
