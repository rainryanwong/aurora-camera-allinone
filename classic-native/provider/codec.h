#pragma once
#include <cstdint>
#include <cstddef>
#include <vector>

using Bytes = std::vector<uint8_t>;
struct GainCanvas {
    unsigned width, height, left, top;
};
Bytes encode_rgb(const uint8_t* rgb, unsigned width, unsigned height, GainCanvas canvas);
Bytes pack_gain(const uint8_t* primary,size_t length,const Bytes& gain);
