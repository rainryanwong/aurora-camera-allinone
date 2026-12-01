#pragma once
#include <cstdint>
#include <cstddef>
#include <strings.h>
#include <cerrno>
#include <unistd.h>
inline bool classic_jpeg_request(const char* name,size_t size){
    if(!name)return false;
    if(size&&name[size-1]=='\0')--size;
    return (size>=4&&strncasecmp(name+size-4,".jpg",4)==0)||
           (size>=5&&strncasecmp(name+size-5,".jpeg",5)==0);
}
inline bool classic_scope_active() {
    // The bridge owns the authenticated camera scope. A warm switch only pauses it.
    return access("/data/vendor/camera/aurora_classic_native/active", F_OK) == 0 &&
           access("/data/vendor/camera/aurora_classic_native/paused", F_OK) != 0 && errno == ENOENT;
}

struct AHardwareBuffer;
struct AHardwareBuffer_Planes;
struct ClassicRawWitness {
    uint64_t device, inode, bytes;
    int64_t timestamp;
    uint32_t frame;
};
struct FaceGrid;
struct UltraCrop {
    int width=0,height=0;
    bool operator==(const UltraCrop& other) const {
        return width==other.width&&height==other.height;
    }
};
// A zero width means that the stock LDC was disabled for this request.
using ReadUltraCrop=bool(*)(const void* image,UltraCrop& crop,bool mapped_face);
struct ClassicJpegBuffers {
    const uint8_t* primary;
    size_t primary_bytes;
    uint8_t* output;
    size_t capacity;
    int32_t content_rect[4]; // x, y, width, height in the final main JPEG
};
using GetClassicJpegBuffers = bool(*)(void*, bool, ClassicJpegBuffers&);
extern "C" {
bool classic_wants_face_grid(const char* name,int64_t first);
void classic_accept_face_grid(const char* name,int64_t first,FaceGrid* grid);
void classic_note_fusion(const char* name, int64_t first, const ClassicRawWitness* raw);
void classic_submit_pair(const char* name, const ClassicRawWitness* raw,
                         const AHardwareBuffer_Planes* p010, const uint8_t* early, int height,bool ultra_rawhdr);
void* classic_begin_p010(const char* name, int64_t timestamp, uint32_t frame, int height,
                         const ClassicRawWitness* selected_raw, bool ultrawide=false);
void classic_supply_p010(void* source, const char* name, const ClassicRawWitness* raw,
                           const AHardwareBuffer_Planes* p010);
void classic_end_p010(void* source);
void classic_submit_hdrsr_sdr(const char* name, int64_t timestamp, uint32_t frame,
                              const AHardwareBuffer_Planes* planes, int height);
bool classic_render(AHardwareBuffer* in, AHardwareBuffer* out, float lux, unsigned cct,
                    int detected_scene, bool has_face, float zoom);
bool classic_start_gain_job(const char* name, int64_t timestamp, unsigned rotation, AHardwareBuffer* input,
                            int height, bool watermark,ReadUltraCrop read_crop,const void* image,bool after_filter);
size_t classic_finish_request(const char* name, int64_t timestamp, GetClassicJpegBuffers get_buffers, void* context);
}

