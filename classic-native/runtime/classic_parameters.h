#pragma once
// Pinned donor format: six scenes, 108 17^3 RGB8 LUTs, 22 float[9] shading records.
// Select using the detector scene and face ROI from the same capture.
// Failure leaves both caller output buffers unchanged.
// Interpolation is a static reconstruction, not native ParamTrigger byte parity.
bool select_classic_parameters(unsigned lux, unsigned cct,
                               int detected_scene, bool has_face, float zoom, unsigned char lut[14739],
                               float shading[9]);
