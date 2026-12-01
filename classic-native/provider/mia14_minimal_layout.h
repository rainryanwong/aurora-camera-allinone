#pragma once
// Static reconstruction from the pinned 14U M3 style binary; not universal MIA ABI.
// This is a layout aid, not a complete plugin implementation.
#include <stdint.h>
#include <stddef.h>
namespace aurora_mia14 {
struct ImageParams {
 uint32_t format;                    // +00, Android pixel format in existing plugin
 uint32_t width, height;             // +04,+08
 uint8_t opaque0[0x1c-0x0c];
 uint32_t stride;                    // +1c
 uint8_t opaque1[0x28-0x20];
 const void* metadata;               // +28 MiMetadata*
 uint8_t metadata_owner[8];
 const void* physical_metadata;       // +38 physical MiMetadata* when supplied
 uint8_t opaque2[0x70-0x40];
 const void* native_handle;          // +70 native_handle_t*, borrowed
 uint8_t opaque3[0x98-0x78];
};
struct RawMap { void* begin_node; void* opaque_tree_word; size_t size; };
struct RequestPrefix { RawMap inputs, outputs; };
struct MapNodePrefix {
 uint8_t tree_and_key[0x28];
 ImageParams* begin; ImageParams* end; // allocation/capacity word not read by binary
};
struct MetadataEntry {
 uint8_t opaque[8]; uint32_t type; uint32_t pad;
 uint64_t count; const void* data;
};
// This type is ONLY the existing M3 renderer's SDK argument; do not confuse with
// AuroraClassicFrame in classic_bridge.h, which has CPU plane pointers.
struct NativeFrame48 {
 void* egl_native_client_buffer; void* zero0;
 uint32_t stride0, stride1, width, height;
 void* zero1; void* zero2;
};
static_assert(sizeof(ImageParams)==0x98, "MIA14 ImageParams stride");
static_assert(offsetof(ImageParams, metadata)==0x28, "metadata offset");
static_assert(offsetof(ImageParams, physical_metadata)==0x38, "physical metadata offset");
static_assert(offsetof(ImageParams, native_handle)==0x70, "handle offset");
static_assert(sizeof(RawMap)==0x18, "map prefix");
static_assert(sizeof(MetadataEntry)==0x20, "metadata find result");
static_assert(sizeof(NativeFrame48)==0x30, "renderer frame size");
}
extern "C" int m3_style_render(int video_format, const char* config,
 const aurora_mia14::NativeFrame48* input,
 const aurora_mia14::NativeFrame48* output);
