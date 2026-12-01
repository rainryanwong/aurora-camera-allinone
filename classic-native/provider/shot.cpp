#include "shot.h"
#include "face_grid.h"
#include "codec.h"
#include "jpeg_order.h"
#include "gainmap.h"
#include "../runtime/classic_parameters.h"
#include <android/hardware_buffer.h>
#include <android/log.h>
#include <dlfcn.h>
#include <chrono>
#include <cstdio>
#include <cstring>
#include <future>
#include <map>
#include <memory>
#include <mutex>
#include <stdexcept>
#include <string>

#define API __attribute__((visibility("default")))
#define LOG(...) __android_log_print(ANDROID_LOG_INFO,"AuroraClassicNative",__VA_ARGS__)
constexpr char plugins[]="/odm/lib64/camera/plugins/";
struct Frame {
    void* plane[2];
    int stride[2],width,height;
    void* reserved[2];
};
struct Filter {
    void* self;
    ~Filter(){ if(self) reinterpret_cast<void(*)(void*)>(table()[1])(self); }
    void** table()const{return *static_cast<void***>(self);}
};
static void* open_sdk(const char* basename) {
    std::string path=std::string(plugins)+".aurora-native/"+basename;
    void* library=dlopen(path.c_str(),RTLD_NOW|RTLD_LOCAL);
    if(!library) throw std::runtime_error(dlerror());
    return library;
}
template<class T> static T entry(void* lib,const char* name) {
    auto fn=reinterpret_cast<T>(dlsym(lib,name));
    if(!fn) throw std::runtime_error(name);
    return fn;
}

extern "C" API bool classic_render(AHardwareBuffer* in,AHardwareBuffer* out,float lux,unsigned cct,
                                   int detected_scene,bool has_face,float zoom){
    try {
        using Factory=void*(*)(int,bool);
        static const auto create=entry<Factory>(open_sdk("style.so"),"_ZN16ProcessorCreator12createFilterEN12videoprocess11VideoFormatEb");
        static const auto client=entry<void*(*)(AHardwareBuffer*)>(dlopen("libEGL.so",RTLD_NOW|RTLD_LOCAL),"eglGetNativeClientBufferANDROID");
        AHardwareBuffer_Desc a{},b{};
        AHardwareBuffer_describe(in,&a);
        AHardwareBuffer_describe(out,&b);
        unsigned char lut[14739];
        float s[9];
        if(!select_classic_parameters((unsigned)lux,cct,detected_scene,has_face,zoom,lut,s)) return false;
        Filter f{create(9,false)};
        if(!f.self) return false;
        auto** t=f.table();
        reinterpret_cast<void(*)(void*)>(t[15])(f.self);
        char text[1024];
        snprintf(text,sizeof(text),"CubeLutEffect;cube_strength=1.0;lut_type=1.0;@CvStyleEffect;Width=%u;Height=%u;SmoothStartValue=%.9g;SmoothEndValue=%.9g;SmoothCoordScale=%.9g;SmoothValueScale=%.9g;LightDarkPreserveK=%.9g;LightDarkPreserveB=%.9g;LightDarkPreserveV=%.9g;LightDarkPreserveT=%.9g;RatioSat=%.9g;",
                 a.width,a.height,s[0],s[1],s[2],s[3],s[4],s[5],s[6],s[7],s[8]);
        if(!reinterpret_cast<bool(*)(void*,const std::string&)>(t[11])(f.self,text)||
           !reinterpret_cast<bool(*)(void*,const void*,int,int,int,int)>(t[6])(f.self,lut,17,-1,3,512))
            return false;
        Frame src{{client(in),nullptr},{int(a.stride),int(a.stride)},int(a.width),int(a.height),{}};
        Frame dst{{client(out),nullptr},{int(b.stride),int(b.stride)},int(b.width),int(b.height),{}};
        if(!src.plane[0]||!dst.plane[0]) return false;
        reinterpret_cast<void(*)(void*,const Frame*,Frame*)>(t[13])(f.self,&src,&dst);
        return true;
    }catch(const std::exception& e){LOG("style: %s",e.what());return false;}
}

using Clock=std::chrono::steady_clock;
struct RawPair {
    ClassicRawWitness raw{};
    std::vector<uint16_t> p010;
    Bytes early;
    int height=H;
    bool ultra_rawhdr=false;
    UltraCrop crop{};
    FaceGrid face;
};
struct PendingSource {
    int64_t timestamp;
    uint32_t frame;
    int height;
    ClassicRawWitness selected_raw{};
    std::promise<std::vector<uint16_t>> output;
    bool supplied=false;
};
struct Gain {
    Bytes data;
    unsigned width=0, height=0;
    bool needs_encoding=false;
    bool used_face_grid=false;
};
enum class PendingSdr { Hdrsr, Prestyle, UltraPrestyle };
struct Shot {
    ClassicRawWitness fusion{};
    RawPair pair{};
    FaceGrid face;
    uint32_t pending_frame=0;
    uint32_t sdr_frame=0;
    int pending_height=0;
    PendingSdr pending_sdr=PendingSdr::Hdrsr;
    std::future<std::vector<uint16_t>> pending_input;
    Bytes hdrsr_sdr;
    std::future<Gain> work;
    Clock::time_point time=Clock::now();
};
using Key=std::pair<int64_t,std::string>;
static std::mutex mutex;
static std::map<Key,Shot> shots;
static Shot& shot_for(const Key& key){
    auto limit=Clock::now()-std::chrono::seconds(15);
    for(auto i=shots.begin();i!=shots.end();){
        if(i->second.time<limit) i=shots.erase(i);
        else ++i;
    }
    return shots[key];
}
extern "C" API bool classic_wants_face_grid(const char* name,int64_t first) {
    std::lock_guard lock(mutex);
    auto i=shots.find({first,name});
    return i!=shots.end()&&i->second.pending_sdr==PendingSdr::UltraPrestyle&&i->second.pending_input.valid();
}
extern "C" API void classic_accept_face_grid(const char* name,int64_t first,FaceGrid* grid) {
    std::lock_guard lock(mutex);
    auto i=shots.find({first,name});
    if(i!=shots.end()&&i->second.pending_sdr==PendingSdr::UltraPrestyle)
        i->second.face=std::move(*grid);
}
static bool raw_equal(const ClassicRawWitness& a,const ClassicRawWitness& b){
    return a.device==b.device&&a.inode==b.inode&&a.bytes==b.bytes&&a.timestamp==b.timestamp;
}

extern "C" API void classic_note_fusion(const char* name,int64_t first,const ClassicRawWitness* raw){
    try {
        std::lock_guard lock(mutex);
        const Key key{first,name};
        auto& shot=shot_for(key);
        shot.fusion=*raw;
        if(first!=raw->timestamp){
            auto hdr=shots.find({raw->timestamp,name});
            if(hdr!=shots.end()&&raw_equal(hdr->second.pair.raw,*raw)){
                shot.pair=std::move(hdr->second.pair);
                shots.erase(hdr);
            }
        }
    }catch(const std::exception&e){LOG("fusion: %s",e.what());}
}
static std::vector<uint16_t> pack_p010(const AHardwareBuffer_Planes& planes,int height){
    const size_t luma_size=(size_t)W*height;
    std::vector<uint16_t> pixels_out(luma_size*3/2);
    for(unsigned plane=0;plane<2;plane++){
        const auto& source=planes.planes[plane];
        auto* target=pixels_out.data()+(plane?luma_size:0);
        for(int row=0;row<(plane?height/2:height);row++)
            memcpy(target+row*W,static_cast<const uint8_t*>(source.data)+row*source.rowStride,W*2);
    }
    return pixels_out;
}

extern "C" API void classic_submit_pair(const char* name,const ClassicRawWitness* raw,
                                           const AHardwareBuffer_Planes* p010,const uint8_t* early,int height,bool ultra_rawhdr){
    try{
        RawPair pair;
        pair.raw=*raw;
        pair.p010=pack_p010(*p010,height);
        pair.height=height;
        pair.ultra_rawhdr=ultra_rawhdr;
        if(early)pair.early.assign(early,early+(size_t)W*height*3/2);
        std::lock_guard lock(mutex);
        auto i=std::find_if(shots.begin(),shots.end(),[&](const auto& item){
            const auto& fusion=item.second.fusion;
            return item.first.second==name&&raw_equal(fusion,*raw)&&(!early||fusion.frame==raw->frame);
        });
        // The Bayer anchor conversion can finish before the MFNR result arrives.
        // Keep it under its sensor timestamp until the fusion callback joins it.
        const int64_t first=i==shots.end()?raw->timestamp:i->first.first;
        shot_for({first,name}).pair=std::move(pair);
        LOG("paired %s frame=%u raw=%llu/%llu anchor=%lld first=%lld sdr=%s",name,raw->frame,
            (unsigned long long)raw->device,(unsigned long long)raw->inode,
            (long long)raw->timestamp,(long long)first,early?"early":"prestyle");
    }catch(const std::exception&e){LOG("pair: %s",e.what());}
}

extern "C" API void* classic_begin_p010(const char* name,int64_t timestamp,uint32_t frame,int height,const ClassicRawWitness* selected,bool ultrawide){
    try{
        auto source=std::unique_ptr<PendingSource>(new PendingSource{timestamp,frame,height,selected?*selected:ClassicRawWitness{},{}});
        std::lock_guard lock(mutex);
        auto& shot=shot_for({timestamp,name});
        shot.pending_frame=frame;
        shot.pending_height=height;
        shot.pending_sdr=ultrawide?PendingSdr::UltraPrestyle:(selected?PendingSdr::Prestyle:PendingSdr::Hdrsr);
        shot.pending_input=source->output.get_future();
        return source.release();
    }catch(const std::exception&e){LOG("P010 begin: %s",e.what());return nullptr;}
}

extern "C" API void classic_supply_p010(void* source,const char* name,const ClassicRawWitness* raw,
                                            const AHardwareBuffer_Planes* p010){
    auto& hdr=*static_cast<PendingSource*>(source);
    const bool snsc=hdr.selected_raw.bytes!=0;
    if(hdr.frame!=raw->frame||(snsc?!raw_equal(hdr.selected_raw,*raw):hdr.timestamp!=raw->timestamp))return;
    try{
        hdr.output.set_value(pack_p010(*p010,hdr.height));
        hdr.supplied=true;
        LOG("paired %s frame=%u raw=%llu/%llu anchor=%lld first=%lld sdr=%s",name,raw->frame,
            (unsigned long long)raw->device,(unsigned long long)raw->inode,
            (long long)raw->timestamp,(long long)hdr.timestamp,snsc?"snsc-prestyle":"hdrsr");
    }catch(const std::exception&e){LOG("paired P010: %s",e.what());}
}

extern "C" API void classic_end_p010(void* source){
    std::unique_ptr<PendingSource> hdr(static_cast<PendingSource*>(source));
    if(hdr&&!hdr->supplied)hdr->output.set_value({});
}

static Bytes gain_rgb(std::vector<uint16_t>& hdr,Bytes& early,int height) {
    using Factory=void*(*)(int,int,int,bool);
    const char* fn="_ZN16ProcessorCreator12createFilterEN12videoprocess11VideoFormatES1_S1_b";
    static const auto create=entry<Factory>(open_sdk("style.so"),fn);
    Filter f{create(3,1,4,false)};
    if(!f.self) throw std::runtime_error("gainmap filter");
    auto** t=f.table();
    const std::string config="GainmapGenerationEffect;sdrGamut=1;hdrGamut=1;grayScale=0";
    if(!reinterpret_cast<bool(*)(void*,const std::string&)>(t[11])(f.self,config))
        throw std::runtime_error("gainmap config");
    const size_t luma_size=(size_t)W*height;
    Bytes output(luma_size*3);
    Frame a{{hdr.data(),hdr.data()+luma_size},{W*2,W*2},W,height,{}};
    Frame b{{early.data(),early.data()+luma_size},{W,W},W,height,{}};
    Frame c{{output.data(),nullptr},{W*3,W*3},W,height,{}};
    reinterpret_cast<void(*)(void*,Frame*,Frame*,Frame*)>(t[14])(f.self,&a,&b,&c);
    return output;
}
static Bytes oriented_rgb(const Bytes& map,unsigned rotation,int height) {
    Bytes out(map.size());
    int w=portrait(rotation)?height:W,h=portrait(rotation)?W:height;
    for(int y=0;y<h;y++)for(int x=0;x<w;x++){
        float sx=x,sy=y;
        source_point(sx,sy,rotation,height);
        memcpy(out.data()+((size_t)y*w+x)*3,map.data()+((size_t)sy*W+(size_t)sx)*3,3);
    }
    return out;
}
struct FaceOptics {
    const FaceGrid& face;
    const ultra_optics::Grid& lens;
    ultra_optics::Point offset(float x,float y) const {
        float mx=x,my=y;
        face.middle(mx,my,lens.width,lens.height);
        auto optical=lens.offset(mx,my);
        return {mx-x+optical.x,my-y+optical.y};
    }
};
static Gain prepare_gain(RawPair pair,unsigned rotation,bool watermark) {
    const int height=pair.height;
    std::vector<uint16_t> hdr;
    const bool mapped_face=!pair.face.displacement.empty();
    if(pair.crop.width) {
        auto lens=ultra_optics::grid_for(pair.crop,W,height);
        if(mapped_face) {
            const FaceOptics combined{pair.face,*lens};
            hdr=adapt_hdr<true>(pair.p010.data(),height,&combined);
        }else hdr=adapt_hdr<true>(pair.p010.data(),height,lens.get());
    }else hdr=adapt_hdr<false>(pair.p010.data(),height);
    auto rgb=gain_rgb(hdr,pair.early,height);
    if(rotation) rgb=oriented_rgb(rgb,rotation,height);
    const unsigned w=portrait(rotation)?height:W,h=portrait(rotation)?W:height;
    if(!watermark)rgb=encode_rgb(rgb.data(),w,h,{w,h,0,0});
    return {std::move(rgb),w,h,watermark,mapped_face};
}

static void pack_half_sdr(const AHardwareBuffer_Planes& planes,Bytes& sdr,int height){
    // The camera node exposes V before U. The donor expects NV12.
    constexpr unsigned order[]={0,2,1};
    for(unsigned k=0;k<3;k++){
        const auto& src=planes.planes[order[k]];
        const unsigned w=k?W/2:W,h=k?height/2:height;
        auto* dst=sdr.data()+(k?(size_t)W*height+k-1:0);
        for(unsigned y=0;y<h;y++){
            const auto* top=static_cast<const uint8_t*>(src.data)+y*2*src.rowStride;
            const auto* bottom=top+src.rowStride;
            for(unsigned x=0;x<w;x++){
                const unsigned a=x*2*src.pixelStride,b=a+src.pixelStride;
                dst[(y*w+x)*(k?2:1)]=(top[a]+top[b]+bottom[a]+bottom[b]+2)/4;
            }
        }
    }
}

static bool read_prestyle_sdr(AHardwareBuffer* input,Bytes& sdr,int height){
    sdr.resize((size_t)W*height*3/2);
    AHardwareBuffer_Planes planes{};
    if(AHardwareBuffer_lockPlanes(input,AHARDWAREBUFFER_USAGE_CPU_READ_RARELY,-1,nullptr,&planes))
        return false;
    if(planes.planeCount==3)pack_half_sdr(planes,sdr,height);
    AHardwareBuffer_unlock(input,nullptr);
    return planes.planeCount==3;
}

extern "C" API void classic_submit_hdrsr_sdr(const char* name,int64_t timestamp,uint32_t frame,
                                              const AHardwareBuffer_Planes* planes,int height){
    try{
        Bytes sdr((size_t)W*height*3/2);
        pack_half_sdr(*planes,sdr,height);
        std::lock_guard lock(mutex);
        auto& shot=shot_for({timestamp,name});
        shot.sdr_frame=frame;
        shot.hdrsr_sdr=std::move(sdr);
    }catch(const std::exception&e){LOG("HDRSR SDR: %s",e.what());}
}

extern "C" API bool classic_start_gain_job(const char* name,int64_t timestamp,unsigned rotation,AHardwareBuffer* input,
                                            int height,bool watermark,ReadUltraCrop read_crop,const void* image,bool after_filter){
    try{
        const Key key{timestamp,name};
        std::unique_lock lock(mutex);
        auto i=shots.find(key);
        if(i==shots.end())return false;
        auto& shot=i->second;
        if(shot.pending_input.valid()){
            if(shot.pending_height!=height)return false;
            if(!after_filter&&shot.pending_sdr==PendingSdr::Hdrsr&&(shot.sdr_frame!=shot.pending_frame||
               shot.hdrsr_sdr.size()!=(size_t)W*height*3/2))return false;
            const auto source=shot.pending_sdr;
            auto hdr=std::move(shot.pending_input);
            RawPair pair;
            pair.height=height;
            pair.face=std::move(shot.face);
            pair.early=std::move(shot.hdrsr_sdr);
            lock.unlock();
            if(source==PendingSdr::UltraPrestyle&&!read_crop(image,pair.crop,!pair.face.displacement.empty()))return false;
            if((after_filter||source!=PendingSdr::Hdrsr)&&!read_prestyle_sdr(input,pair.early,height)){
                LOG("prestyle SDR read failed %s",name);
                return false;
            }
            auto work=std::async(std::launch::async,
                [hdr=std::move(hdr),pair=std::move(pair),rotation,watermark]() mutable {
                    pair.p010=hdr.get();
                    if(pair.p010.empty())return Gain{};
                    return prepare_gain(std::move(pair),rotation,watermark);
                });
            lock.lock();
            shot_for(key).work=std::move(work);
            return true;
        }
        if(shot.pair.p010.empty()||!raw_equal(shot.pair.raw,shot.fusion)||shot.pair.height!=height)return false;
        if(!shot.pair.early.empty()&&shot.pair.raw.frame!=shot.fusion.frame)return false;
        auto pair=std::move(shot.pair);
        lock.unlock();
        if(pair.ultra_rawhdr&&!read_crop(image,pair.crop,false))return false;
        if((after_filter||pair.early.empty())&&!read_prestyle_sdr(input,pair.early,pair.height)){
            LOG("prestyle SDR read failed %s",name);
            return false;
        }
        auto work=std::async(std::launch::async,prepare_gain,std::move(pair),rotation,watermark);
        lock.lock();
        shot_for(key).work=std::move(work);
        return true;
    }catch(const std::exception&e){LOG("start gain: %s",e.what());return false;}
}

extern "C" API size_t classic_finish_request(const char* name,int64_t timestamp,GetClassicJpegBuffers get_buffers,
                                    void* context){
    try{
        std::future<Gain> pending;
        {
            std::lock_guard lock(mutex);
            auto i=shots.find({timestamp,name});
            if(i==shots.end()||!i->second.work.valid())return 0;
            pending=std::move(i->second.work);
            shots.erase(i);
        }
        auto gain=pending.get();
        if(gain.data.empty()){LOG("no RGB result %s, using original gain path",name);return 0;}
        ClassicJpegBuffers buffers{};
        if(!get_buffers(context,gain.needs_encoding,buffers))throw std::runtime_error("JPEG buffer unavailable");
        const auto main=classic_jpeg::dimensions(buffers.primary,buffers.primary_bytes);
        GainCanvas canvas{gain.width,gain.height,0,0};
        if(main.width!=gain.width*2||main.height!=gain.height*2){
            const auto* rect=buffers.content_rect;
            if(!gain.needs_encoding||rect[0]<0||rect[1]<0||rect[2]!=int(gain.width*2)||rect[3]!=int(gain.height*2)||
               ((unsigned(rect[0])|unsigned(rect[1])|main.width|main.height)&1))
                throw std::runtime_error("watermark content rectangle unavailable; using original gain path");
            canvas={main.width/2,main.height/2,unsigned(rect[0])/2,unsigned(rect[1])/2};
        }
        if(gain.needs_encoding)gain.data=encode_rgb(gain.data.data(),gain.width,gain.height,canvas);
        auto result=pack_gain(buffers.primary,buffers.primary_bytes,gain.data);
        classic_jpeg::camera_marker_order(result);
        if(result.size()>buffers.capacity)throw std::runtime_error("JPEG/R exceeds output BLOB");
        memcpy(buffers.output,result.data(),result.size());
        LOG("saved %s rgb=1 gain=donor bytes=%zu%s",name,result.size(),gain.used_face_grid?" ldc=face-grid":"");
        return result.size();
    }catch(const std::exception& e){LOG("JPEG/R %s: %s",name,e.what());return 0;}
}

