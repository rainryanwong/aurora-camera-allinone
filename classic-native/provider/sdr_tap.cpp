// Native Leica style on the main YUV before the original JPEG encoder.
#include "mia14_minimal_layout.h"
#include "shot.h"
#include <android/hardware_buffer.h>
#include <android/log.h>
#include <dlfcn.h>
#include <atomic>
#include <algorithm>
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <cmath>
#include <string>
#include <new>
#include <map>
#include <set>
#include <sys/mman.h>
#include <unistd.h>
using namespace aurora_mia14;
#define LOG(...) __android_log_print(ANDROID_LOG_INFO,"AuroraSdrTap",__VA_ARGS__)
using FindName = MetadataEntry(*)(const void*,const char*);
using FindTag = MetadataEntry(*)(const void*,uint32_t);
using Import = int(*)(const AHardwareBuffer_Desc*,const void*,int,AHardwareBuffer**);
static FindName find_name;
static FindTag find_tag;
static bool (*metadata_empty)(const void*);
static Import import_handle;

struct Object {void** table;};
static MetadataEntry find(const void*m,const char*n){return m&&find_name?find_name(m,n):MetadataEntry{};}
static int integer(const MetadataEntry&e,int fallback=-1){
 if(!e.data||e.count!=1)return fallback;
 if(e.type==0)return *(const uint8_t*)e.data;
 if(e.type==1)return *(const int32_t*)e.data;
 return fallback;
}
static bool read_ultra_crop(const void* image,UltraCrop& crop,bool mapped_face){
 const auto& src=*static_cast<const ImageParams*>(image);
 if(!mapped_face&&integer(find(src.metadata,"xiaomi.distortion.ultraWideDistortionLevel"),0)!=1)return true;
 if(src.physical_metadata&&!metadata_empty)return false;
 const bool physical=src.physical_metadata&&!metadata_empty(src.physical_metadata);
 const void* md=physical?src.physical_metadata:src.metadata;
 const auto faces=find(md,"xiaomi.snapshot.faceRect");
 if(faces.count){
  uint32_t count=0;
  if(!faces.data||faces.type!=0||faces.count<sizeof(count))return false;
  memcpy(&count,faces.data,sizeof(count));
  if(count&&!mapped_face)return false; // Only use the geometry from this shutter.
 }
 const auto area=find(md,"xiaomi.snapshot.cropRegion");
 int w=src.width,h=src.height;
 if(area.count){
  if(area.type!=1||area.count!=4||!area.data)return false;
  int32_t rect[4];
  memcpy(rect,area.data,sizeof(rect));
  w=rect[2];h=rect[3];
 }
 if(w<=0||h<=0||w>4096||h>3072)return false;
 const float ratio=float(src.width)/src.height;
 const float crop_ratio=float(w)/h;
 if(std::fabs(ratio-crop_ratio)>.01f){
  if(ratio>crop_ratio)h=int(w/ratio)&~1;
  else w=int(h*ratio)&~1;
 }else if(physical){
  w=w*int(std::min(src.width,4096U))/4096;
  h=h*int(std::min(src.height,3072U))/3072;
 }
 if(w<2||h<2)return false;
 crop={w,h};
 return true;
}
static bool jpeg_request(const void* metadata){
 const auto name=find(metadata,"xiaomi.snapshot.imageName");
 return name.type==0&&classic_jpeg_request(static_cast<const char*>(name.data),name.count);
}
static bool enabled(void*,const void* opaque){
 if(!classic_scope_active())return false;
 auto m=opaque?*(const void*const*)opaque:nullptr;
 if(integer(find(m,"com.xiaomi.sessionparams.stylizationType"))!=1)return false;
 const int render=integer(find(m,"com.xiaomi.mivi2.renderType"));
 if(render<0)return false;
 if(jpeg_request(m))return true;
 // Leave other output formats on the pre-existing capture route.
 return render==0&&integer(find(m,"xiaomi.app.module"))==163&&
        integer(find(m,"com.xiaomi.liveshot.enabled"))==0;
}
struct Buffer {
 AHardwareBuffer*b=nullptr;AHardwareBuffer_Planes p{};bool locked=false;
 ~Buffer(){if(locked)AHardwareBuffer_unlock(b,nullptr);if(b)AHardwareBuffer_release(b);}
 bool import(const ImageParams&i){
  if(!i.native_handle||!i.width||!i.height)return false;
  AHardwareBuffer_Desc d{};d.width=i.width;d.height=i.height;d.layers=1;
  d.format=i.format;d.usage=0x333;d.stride=i.stride;
  return import_handle(&d,i.native_handle,3,&b)==0&&b;
 }
 bool lock(uint64_t usage){
  if(AHardwareBuffer_lockPlanes(b,usage,-1,nullptr,&p))return false;
  locked=true;return p.planeCount==3;
 }
};
static bool copy_image(Buffer&in,Buffer&out,unsigned w,unsigned h){
 if(!in.lock(AHARDWAREBUFFER_USAGE_CPU_READ_RARELY)||!out.lock(AHARDWAREBUFFER_USAGE_CPU_WRITE_RARELY))return false;
 for(unsigned k=0;k<3;k++){
  const auto&s=in.p.planes[k];const auto&d=out.p.planes[k];
  unsigned width=k?w/2:w,height=k?h/2:h;
  for(unsigned y=0;y<height;y++){
   auto*src=(const uint8_t*)s.data+y*s.rowStride;auto*dst=(uint8_t*)d.data+y*d.rowStride;
   if(s.pixelStride==1&&d.pixelStride==1)memcpy(dst,src,width);
   else for(unsigned x=0;x<width;x++)dst[x*d.pixelStride]=src[x*s.pixelStride];
  }
 }
 return true;
}
static int process_photo(const RequestPrefix*r,bool night){
 if(!r||(r->inputs.size!=1&&r->inputs.size!=2)||r->outputs.size!=1||!r->inputs.begin_node||!r->outputs.begin_node)return -22;
 const auto*in=(const MapNodePrefix*)r->inputs.begin_node;const auto*out=(const MapNodePrefix*)r->outputs.begin_node;
 if(!in->begin||!out->begin)return -22;
 const auto&a=*in->begin;const auto&b=*out->begin;
 Buffer input,output;
 bool aliased=a.native_handle==b.native_handle;
 if(!input.import(a)||(!aliased&&!output.import(b)))return -5;
 auto tag=find(a.metadata,"xiaomi.snapshot.imageName");
 auto st=find_tag(a.metadata,0xe0010);
 char name[80]{};
 int64_t ts=0;
 if(tag.data&&tag.type==0&&tag.count<sizeof(name))memcpy(name,tag.data,tag.count);
 if(st.data&&st.type==3&&st.count==1)memcpy(&ts,st.data,sizeof(ts));
 const int rotation=integer(find_tag(a.metadata,0x70003));
 const bool can_pair=name[0]&&ts>0&&(rotation==0||rotation==90||rotation==180||rotation==270)&&a.width==4096;
 const bool watermark=integer(find(a.metadata,"com.xiaomi.mivi2.watermarkType"),0)!=0;
 const int render=integer(find(a.metadata,"com.xiaomi.mivi2.renderType"));
 if(render>0){
  // FilterInstance0 has already produced the SDR picture. Forward it byte for byte.
  const bool paired=a.format==AHARDWAREBUFFER_FORMAT_Y8Cb8Cr8_420&&can_pair&&classic_scope_active()&&
   classic_start_gain_job(name,ts,rotation,input.b,a.height/2,watermark,read_ultra_crop,&a,true);
  if(night)LOG("night %s stock-filter render=%d gain-job=%d",name,render,paired);
  return aliased||copy_image(input,output,a.width,a.height)?0:-5;
 }
 auto exposure=find(a.metadata,"org.quic.camera2.statsconfigs.AECFrameControl");
 auto white=find(a.metadata,"org.quic.camera2.statsconfigs.AWBFrameControl");
 if(a.format==AHARDWAREBUFFER_FORMAT_Y8Cb8Cr8_420&&
    exposure.data&&exposure.type==0&&exposure.count>=100&&white.data&&white.type==0&&white.count>=16&&
    classic_scope_active()){
  float lux;unsigned cct;memcpy(&lux,(const uint8_t*)exposure.data+96,4);memcpy(&cct,(const uint8_t*)white.data+12,4);
  if(std::isfinite(lux)&&lux>=0&&lux<=999&&cct>=1&&cct<=10000){
   const auto detector=find(a.metadata,"xiaomi.ai.asd.algoSceneDetectedAIResult");
   int32_t detected_scene=0;
   if(detector.data&&detector.type==0&&detector.count>=sizeof(detected_scene))
    memcpy(&detected_scene,detector.data,sizeof(detected_scene));
   const auto faces=find_tag(a.metadata,0x110006);
   const bool has_face=faces.data&&faces.type==1&&faces.count>=4;
   const auto zoom_entry=find_tag(a.metadata,0x1002f);
   float zoom=1.f;
   if(zoom_entry.data&&zoom_entry.type==2&&zoom_entry.count==1){
    float value;memcpy(&value,zoom_entry.data,sizeof(value));
    if(std::isfinite(value)&&value>0.f)zoom=value;
   }
   Buffer scratch;
   Buffer*target=&output;
   if(aliased){
    AHardwareBuffer_Desc d{};AHardwareBuffer_describe(input.b,&d);
    if(!AHardwareBuffer_allocate(&d,&scratch.b))target=&scratch;
   }
   if(target->b&&classic_render(input.b,target->b,lux,cct,detected_scene,has_face,zoom)){
    // Night fusion may precede its own geometric and tonal processing. Read the
    // matching SDR here (after those nodes) rather than the early I2Y output.
    const bool paired=can_pair&&classic_start_gain_job(name,ts,rotation,input.b,a.height/2,watermark,read_ultra_crop,&a,night);
    if(aliased&&!copy_image(scratch,input,a.width,a.height))return -5;
    if(night)LOG("night %s styled size=%ux%u gain-job=%d",name,a.width,a.height,paired);
    else if(!paired)LOG("styled %s, no paired RGB job; using original gain path",name);
    return 0;
   }
  }
 }
 if(night)LOG("night %s style unavailable format=%u aec=%zu awb=%zu",name,a.format,
              static_cast<size_t>(exposure.count),static_cast<size_t>(white.count));
 return aliased||copy_image(input,output,a.width,a.height)?0:-5;
}
static int process(void*,const RequestPrefix*r){return process_photo(r,false);}
static int process_night(void*,const RequestPrefix*r){return process_photo(r,true);}
static int initialize(void*,void*,void*){return 0;}
static int zero(void*,void*){return 0;}static int unsupported(void*,void*){return -95;}
static void noop(void*){}static bool no(void*){return false;}
static void deleting(void*p){delete (Object*)p;}
static void* plugin_table[]={nullptr,nullptr,(void*)initialize,(void*)zero,(void*)process,(void*)unsupported,(void*)noop,(void*)zero,(void*)zero,(void*)noop,(void*)enabled,(void*)noop,(void*)noop,(void*)deleting,(void*)unsupported,(void*)no,(void*)no};
static int version(void*){return 1;}
static std::string type(void*){return "PluginWraper";}
static std::string name(){return "com.xiaomi.plugin.auroraclassicnative";}
static std::string night_name(){return "com.xiaomi.plugin.auroraclassicnight";}
static void* night_table[sizeof(plugin_table)/sizeof(plugin_table[0])];
static bool night_enabled(void*,const void* opaque){
 const auto* m=opaque?*(const void*const*)opaque:nullptr;
 // This provider is used only between the verified rear-night Filter and
 // Watermark nodes of the OEM JPEG graph. Some OEM request names omit ".jpg".
 return classic_scope_active()&&integer(find(m,"com.xiaomi.sessionparams.stylizationType"))==1&&
        integer(find(m,"com.xiaomi.mivi2.renderType"))>=0;
}
static void* night_create(void*){return new(std::nothrow) Object{night_table+2};}
static void* night_provider[8];
static void* create(void*){return new(std::nothrow) Object{plugin_table+2};}
static void* provider_table[]={nullptr,nullptr,(void*)noop,(void*)deleting,(void*)version,(void*)type,(void*)create,(void*)name};

// The additional MIA node owns a factory-created stock converter. Keep its
// vendor lifecycle, including size negotiation, intact on this private instance.
extern "C" void classic_tele75_scope(bool);
static void* (*stock_create)(void*);
static int (*stock_process)(void*,const RequestPrefix*);
static void* tele_table[28];
static void* tele_provider[8],*legacy_provider[8],*legacy_table[28];
static bool (*vendor_enabled)(void*,const void*);
static std::string yuv_name(){return "com.xiaomi.plugin.auroratelelegacy";}
static std::string tele_name(){return "com.xiaomi.plugin.auroratele75raw";}
static bool uses_ordinary_sr(void* self,const void* params){
 if(!enabled(self,params))return false;
 const auto* md=*(const void*const*)params;
 auto z=find_tag(md,0x1002f);
 float zoom=0;
 if(z.type==2&&z.count==1&&z.data)memcpy(&zoom,z.data,4);
 const auto sr=integer(find(md,"xiaomi.superResolution.enabled"));
 const auto hdr=integer(find(md,"xiaomi.hdr.sr.enabled"),0);
 // JPEG requests can use the fusion output of the running ordinary SR graph.
 // Preserve the older routing for other output formats.
 const bool legacy_tele=(zoom>=3.19f&&zoom<=3.21f)||(zoom>=4.99f&&zoom<=5.21f);
 return sr==1&&hdr==0&&(jpeg_request(md)||legacy_tele);
}
// The stock SAT pruner uses the original instance name even when the SR node
// is bypassed for a main-camera RawHDR shot. Retain the stock graph and change
// just its output-1 exclusion for an ordinary classic telephoto SR capture.
struct DisabledPort {
 uint32_t port;
 uint32_t direction;
 bool operator<(const DisabledPort& other) const {
  return direction*100+port < other.direction*100+other.port;
 }
};
using DisabledPorts = std::map<std::string,std::set<DisabledPort>>;
using StockUltraHdr = void(*)(void*,const std::string&,const void*,void*,void*,DisabledPorts&);
static StockUltraHdr stock_ultra_hdr;

static void select_ultra_hdr_ports(void* self,const std::string& pipeline,const void* metadata,
                                   void* nodes,void* paths,DisabledPorts& disabled){
 stock_ultra_hdr(self,pipeline,metadata,nodes,paths,disabled);
 if(!uses_ordinary_sr(nullptr,metadata))return;
 static const std::string sr_instance="SatSnapshot_SrInstance0";
 auto sr=disabled.find(sr_instance);
 if(sr==disabled.end())return;
 auto& ports=sr->second;
 if(ports.erase(DisabledPort{1,1})){
  if(ports.empty())disabled.erase(sr);
 }
}

static bool attach_sat_pruner(){
 constexpr char symbol[]=
  "_ZN7mialgo223QcomPrunerCustomization20customizeForUltraHdrERKNSt3__112basic_stringIcNS1_11char_traitsIcEENS1_9allocatorIcEEEENS1_10shared_ptrI10MiMetadataEERNS1_6vectorIS7_NS5_IS7_EEEERNS1_3mapIS7_NSD_INS_11throughPathENS5_ISI_EEEENS1_4lessIS7_EENS5_INS1_4pairIS8_SK_EEEEEERNSH_IS7_NS1_3setINS_11disablePortENSL_IST_EENS5_IST_EEEESM_NS5_INSN_IS8_SW_EEEEEE";
 void* lib=dlopen("/odm/lib64/libmialgoenginecustom.so",RTLD_NOW|RTLD_LOCAL);
 auto original=lib?reinterpret_cast<StockUltraHdr>(dlsym(lib,symbol)):nullptr;
 Dl_info info{};
 if(!original||!dladdr(reinterpret_cast<void*>(original),&info))return false;
 auto base=reinterpret_cast<uintptr_t>(info.dli_fbase);
 if(reinterpret_cast<uintptr_t>(original)-base!=0x1c598)return false;
 // Verified RELRO import in the aurora customization library, used by customizeFinal.
 auto slot=reinterpret_cast<StockUltraHdr*>(base+0x23820);
 if(*slot!=original)return false;
 const auto page_size=sysconf(_SC_PAGESIZE);
 if(page_size<=0)return false;
 auto page=reinterpret_cast<void*>(reinterpret_cast<uintptr_t>(slot)&~(uintptr_t(page_size)-1));
 if(mprotect(page,page_size,PROT_READ|PROT_WRITE))return false;
 stock_ultra_hdr=original;
 __atomic_store_n(slot,select_ultra_hdr_ports,__ATOMIC_RELEASE);
 if(mprotect(page,page_size,PROT_READ))LOG("SAT pruner protection restore failed");
 return true;
}
static bool raw_route(void* self,const void* params){
 return (stock_ultra_hdr&&uses_ordinary_sr(self,params))||vendor_enabled(self,params);
}
static bool yuv_route(void* self,const void* params){
 return !(stock_ultra_hdr&&uses_ordinary_sr(self,params))&&vendor_enabled(self,params);
}
// When the private converter ABI changes, both SAT aliases still create the
// original offline plugin through the engine's normal public name lookup.
static void* stock_alias(void*) {
 using Lookup=void*(*)(void*,std::string);
 static void* engine=dlopen("libmialgoengine.so",RTLD_NOW|RTLD_LOCAL);
 static auto lookup=engine?reinterpret_cast<Lookup>(dlsym(engine,"_ZN7mialgo213MPluginModule27getPluginWraperByPluginNameENSt3__112basic_stringIcNS1_11char_traitsIcEENS1_9allocatorIcEEEE")):nullptr;
 static auto singleton=engine?static_cast<void**>(dlsym(engine,"_ZZN7mialgo213MPluginModule11getInstanceEvE23s_pluginModuleSingleton")):nullptr;
 return lookup&&singleton&&*singleton?lookup(*singleton,"com.xiaomi.plugin.offlinepostproc"):nullptr;
}
static void* legacy_create(void* self){
 void* obj=stock_create(self);
 if(obj)*(void***)obj=legacy_table+2;
 return obj;
}
static int tele_process(void* self,const RequestPrefix* req){
 if(!req||!req->inputs.begin_node||!req->outputs.begin_node)return -22;
 const auto* in=((const MapNodePrefix*)req->inputs.begin_node)->begin;
 const auto* out=((const MapNodePrefix*)req->outputs.begin_node)->begin;
 if(!in||!out)return -22;
 const void* md=in->metadata;
 bool ordinary=uses_ordinary_sr(self,&md);
 classic_tele75_scope(ordinary);int rc=stock_process(self,req);classic_tele75_scope(false);
 if(rc)LOG("telephoto converter failed rc=%d",rc);
 return rc;
}
static void* tele_create(void* self){
 void* obj=stock_create(self);
 if(obj)*(void***)obj=tele_table+2;
 return obj;
}
extern "C" bool classic_attach_photo_source();
extern "C" __attribute__((visibility("default"))) int connect(void*manager){
 void*meta=dlopen("libcom.xiaomi.metadatautils.so",RTLD_NOW|RTLD_LOCAL);
 void*utils=dlopen("libcom.xiaomi.pluginutils.so",RTLD_NOW|RTLD_LOCAL);
 void*window=dlopen("libnativewindow.so",RTLD_NOW|RTLD_LOCAL);
 find_name=meta?(FindName)dlsym(meta,"_ZNK10MiMetadata4findEPKc"):nullptr;
 find_tag=meta?(FindTag)dlsym(meta,"_ZNK10MiMetadata4findEj"):nullptr;
 metadata_empty=meta?(decltype(metadata_empty))dlsym(meta,"_ZNK10MiMetadata7isEmptyEv"):nullptr;
 import_handle=window?(Import)dlsym(window,"AHardwareBuffer_createFromHandle"):nullptr;
 auto add=utils?(int(*)(void*,void*))dlsym(utils,"_ZN7mialgo215ProviderManager3addEPNS_8ProviderE"):nullptr;
 if(!manager||!add||!find_name||!find_tag||!import_handle){LOG("connect missing ABI symbol: add=%d metadata=%d import=%d",!!add,!!find_name,!!import_handle);return 0;}
 if(!classic_attach_photo_source()){LOG("classic photo source unavailable");return 0;}
 auto register_provider=[&](void** table) {
  auto* provider=new(std::nothrow) Object{table+2};
  return provider&&add(manager,provider); // add owns the object, including on rejection.
 };
 if(!register_provider(provider_table)){LOG("main style registration failed");return 0;}
 memcpy(night_table,plugin_table,sizeof(night_table));
 night_table[4]=(void*)process_night;night_table[10]=(void*)night_enabled;
 memcpy(night_provider,provider_table,sizeof(night_provider));
 night_provider[6]=(void*)night_create;night_provider[7]=(void*)night_name;
 if(!register_provider(night_provider))LOG("rear-night style registration failed");
 void* vendor=dlopen("/odm/lib64/camera/plugins/com.xiaomi.plugin.offlinepostproc.so",RTLD_NOW|RTLD_LOCAL);
 auto factory=vendor?(void**)dlsym(vendor,"_ZTV24ChiOfflinePluginProvider"):nullptr;
 auto methods=vendor?(void**)dlsym(vendor,"_ZTV16ChiOfflinePlugin"):nullptr;
 auto verify=vendor?dlsym(vendor,"_ZN16ChiOfflinePlugin9isEnabledE9MiaParams"):nullptr;
 bool compatible=factory&&methods&&verify&&methods[10]==verify;
 memcpy(tele_provider,provider_table,sizeof(tele_provider));
 memcpy(legacy_provider,provider_table,sizeof(legacy_provider));
 tele_provider[7]=(void*)tele_name;legacy_provider[7]=(void*)yuv_name;
 tele_provider[6]=(void*)stock_alias;legacy_provider[6]=(void*)stock_alias;
 if(compatible){
  stock_create=(decltype(stock_create))factory[6];stock_process=(decltype(stock_process))methods[4];
  vendor_enabled=(decltype(vendor_enabled))methods[10];
  memcpy(tele_table,methods,sizeof(tele_table));memcpy(legacy_table,methods,sizeof(legacy_table));
  tele_table[4]=(void*)tele_process;tele_table[10]=(void*)raw_route;legacy_table[10]=(void*)yuv_route;
  tele_provider[6]=(void*)tele_create;legacy_provider[6]=(void*)legacy_create;
 }
 const bool raw=register_provider(tele_provider),legacy=register_provider(legacy_provider);
 if(!compatible||!raw||!legacy||!attach_sat_pruner())
  LOG("ordinary telephoto enhancement unavailable abi=%d raw=%d legacy=%d",compatible,raw,legacy);
 return 1;
}
