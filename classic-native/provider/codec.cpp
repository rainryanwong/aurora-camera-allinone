#include "codec.h"
#include "gainmap.h"
#include <stdexcept>
#include <string>
#include <dlfcn.h>
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <csetjmp>
#include <memory>
#include "../vendor/jpeg/jpeglib.h"

template<class Fn> static Fn symbol(void* lib,const char* name) {
    auto fn=reinterpret_cast<Fn>(dlsym(lib,name));
    if(!fn) throw std::runtime_error(name);
    return fn;
}
static void* library(const char* name) {
    void* lib=dlopen(name,RTLD_NOW|RTLD_LOCAL);
    if(!lib) throw std::runtime_error(dlerror());
    return lib;
}
struct JpegApi {
    void* lib=library("libjpeg.so");
    decltype(&jpeg_std_error) error=symbol<decltype(error)>(lib,"jpeg_std_error");
    decltype(&jpeg_CreateCompress) create=symbol<decltype(create)>(lib,"jpeg_CreateCompress");
    decltype(&jpeg_destroy_compress) destroy=symbol<decltype(destroy)>(lib,"jpeg_destroy_compress");
    decltype(&jpeg_mem_dest) dest=symbol<decltype(dest)>(lib,"jpeg_mem_dest");
    decltype(&jpeg_set_defaults) defaults=symbol<decltype(defaults)>(lib,"jpeg_set_defaults");
    decltype(&jpeg_set_quality) quality=symbol<decltype(quality)>(lib,"jpeg_set_quality");
    decltype(&jpeg_start_compress) start=symbol<decltype(start)>(lib,"jpeg_start_compress");
    decltype(&jpeg_write_scanlines) write=symbol<decltype(write)>(lib,"jpeg_write_scanlines");
    decltype(&jpeg_finish_compress) finish=symbol<decltype(finish)>(lib,"jpeg_finish_compress");
};
struct JpegError {
    jpeg_error_mgr error;
    jmp_buf jump;
    char text[JMSG_LENGTH_MAX];
};
struct Jpeg {
    jpeg_compress_struct encoder{};
    JpegError error{};
    unsigned char* compressed=nullptr;
    unsigned long size=0;
};
static void jpeg_error(j_common_ptr c) {
    auto* error=reinterpret_cast<JpegError*>(c->err);
    c->err->format_message(c,error->text);
    longjmp(error->jump,1);
}
Bytes encode_rgb(const uint8_t* rgb,unsigned width,unsigned height,GainCanvas canvas) {
    static const JpegApi api;
    if(width>canvas.width||height>canvas.height||canvas.left>canvas.width-width||
       canvas.top>canvas.height-height)throw std::runtime_error("gain rectangle outside JPEG");
    const bool framed=canvas.width!=width||canvas.height!=height;
    Bytes padded_row(framed?size_t(canvas.width)*3:0,0);
    auto owner=std::make_unique<Jpeg>();
    Jpeg& j=*owner;
    j.encoder.err=api.error(&j.error.error);
    j.error.error.error_exit=jpeg_error;
    if(setjmp(j.error.jump)){
        api.destroy(&j.encoder);
        free(j.compressed);
        throw std::runtime_error(j.error.text);
    }
    api.create(&j.encoder,JPEG_LIB_VERSION,sizeof(j.encoder));
    api.dest(&j.encoder,&j.compressed,&j.size);
    j.encoder.image_width=canvas.width;
    j.encoder.image_height=canvas.height;
    j.encoder.input_components=3;
    j.encoder.in_color_space=JCS_RGB;
    api.defaults(&j.encoder);
    api.quality(&j.encoder,98,TRUE);
    api.start(&j.encoder,TRUE);
    while(j.encoder.next_scanline<j.encoder.image_height){
        const unsigned y=j.encoder.next_scanline;
        JSAMPROW row;
        if(framed){
            if(y>=canvas.top&&y-canvas.top<height)
                memcpy(padded_row.data()+size_t(canvas.left)*3,rgb+size_t(y-canvas.top)*width*3,size_t(width)*3);
            else if(y==canvas.top+height)
                memset(padded_row.data(),0,padded_row.size());
            row=padded_row.data();
        }else{
            row=const_cast<JSAMPROW>(rgb+size_t(y)*width*3);
        }
        api.write(&j.encoder,&row,1);
    }
    api.finish(&j.encoder);
    api.destroy(&j.encoder);
    std::unique_ptr<uint8_t,decltype(&free)> compressed(j.compressed,free);
    return Bytes(compressed.get(),compressed.get()+j.size);
}

namespace {
struct Error { int code,has_detail; char detail[256]; };
struct Compressed { void* data; size_t size,capacity; int cg,ct,range; };
struct Meta { float max[3],min[3],gamma[3],os[3],oh[3],capmin,capmax; int usebase; };
static_assert(sizeof(Error)==264&&sizeof(Compressed)==40&&sizeof(Meta)==72);
void check(Error e,const char* name) {
    e.detail[255]=0;
    if(e.code) throw std::runtime_error(std::string(name)+": "+(e.has_detail?e.detail:"Ultra HDR codec error"));
}
void* open_hdr() {
    constexpr auto path="/odm/lib64/camera/plugins/.aurora-native/";
    for(const char* name:{"liba++.so","libaur_imio.so","libaur_jpg_enc.so","libaur_jpg_dec.so"})
        library((std::string(path)+name).c_str());
    return library((std::string(path)+"libaur_hdre.so").c_str());
}
struct Uhdr {
    void* lib=open_hdr();
    using encoderFn=void*(*)();
    encoderFn encoder=symbol<encoderFn>(lib,"uhdr_create_encoder");
    using releaseEncoderFn=void(*)(void*);
    releaseEncoderFn releaseEncoder=symbol<releaseEncoderFn>(lib,"uhdr_release_encoder");
    using setBaseFn=Error(*)(void*,Compressed*,int);
    setBaseFn setBase=symbol<setBaseFn>(lib,"uhdr_enc_set_compressed_image");
    using setGainFn=Error(*)(void*,Compressed*,Meta*);
    setGainFn setGain=symbol<setGainFn>(lib,"uhdr_enc_set_gainmap_image");
    using encodeFn=Error(*)(void*);
    encodeFn encode=symbol<encodeFn>(lib,"uhdr_encode");
    using streamFn=Compressed*(*)(void*);
    streamFn stream=symbol<streamFn>(lib,"uhdr_get_encoded_stream");
};
}

Bytes pack_gain(const uint8_t* primary,size_t length,const Bytes& gain) {
    static const Uhdr api;
    std::unique_ptr<void,decltype(api.releaseEncoder)> enc(api.encoder(),api.releaseEncoder);
    if(!enc) throw std::runtime_error("Ultra HDR encoder");
    constexpr float hi=donor_max_gain;
    Meta meta={{hi,hi,hi},{1,1,1},{1,1,1},{0,0,0},{0,0,0},1,hi,1};
    Compressed base{const_cast<uint8_t*>(primary),length,length,-1,3,1};
    Compressed map{const_cast<uint8_t*>(gain.data()),gain.size(),gain.size(),-1,3,1};
    check(api.setBase(enc.get(),&base,2),"primary JPEG");
    check(api.setGain(enc.get(),&map,&meta),"gain JPEG");
    check(api.encode(enc.get()),"pack JPEG/R");
    auto* stream=api.stream(enc.get());
    if(!stream||!stream->data||stream->size==0) throw std::runtime_error("empty JPEG/R");
    auto* bytes=static_cast<const uint8_t*>(stream->data);
    return Bytes(bytes,bytes+stream->size);
}
