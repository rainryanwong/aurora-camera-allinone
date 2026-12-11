// Aggregate the original main JPEG and the chosen in-memory RGB gain JPEG.
#include "mia14_minimal_layout.h"
#include "shot.h"
#include "watermark_gain.h"
#include <android/log.h>
#include <dlfcn.h>
#include <cstdio>
#include <cstring>
#include <cstdlib>
#include <cmath>
#include <atomic>
#include <new>
#include <unistd.h>
#include <sys/stat.h>
using namespace aurora_mia14;
#define LOG(...) __android_log_print(ANDROID_LOG_INFO,"AuroraAggregate",__VA_ARGS__)
static void *library;
static void *(*real_create)(void*);
static int(*real_process)(void*,const RequestPrefix*);
static MetadataEntry(*find_name)(const void*,const char*);
static MetadataEntry(*find_tag)(const void*,uint32_t);
static void*(*blob_of)(const void*);
static bool(*jpeg_size)(const void*,uint32_t*);

static void *plugin_table[17],*provider_table[8];
struct Blob {
 uint8_t* data=nullptr;
 uint8_t* footer=nullptr;
 size_t capacity=0;
 uint32_t size=0;
};
static Blob image_blob(void* plugin,const ImageParams& image,bool input){
 alignas(8) uint8_t description[80]{};
 auto vt=*(void***)plugin;
 ((void(*)(void*,const ImageParams*,void*))vt[12])(plugin,&image,description);
 Blob result;
 memcpy(&result.data,description+24,8);
 result.footer=(uint8_t*)blob_of(description);
 if(!result.data||!result.footer||result.footer<=result.data)return {};
 result.capacity=result.footer-result.data;
 if(input&&(!jpeg_size(description,&result.size)||result.size>result.capacity))return {};
 return result;
}
struct JpegRequest {
 void* plugin;
 const ImageParams& input;
 const ImageParams& output;
 Blob output_blob{};
 bool watermark=false;
 uint8_t* footer=nullptr;
};
static bool get_buffers(void* context,bool watermark,ClassicJpegBuffers& buffers){
 auto& req=*static_cast<JpegRequest*>(context);
 const Blob primary=image_blob(req.plugin,req.input,true);
 const Blob output=image_blob(req.plugin,req.output,false);
 if(!primary.size||!output.capacity)return false;
 buffers={primary.data,primary.size,output.data,output.capacity,{}};
 if(watermark){
  const auto area=find_name(req.input.metadata,"com.xiaomi.mivi2.removeWatermarkRect");
  if(area.type==1&&area.count==4&&area.data)memcpy(buffers.content_rect,area.data,sizeof(buffers.content_rect));
 }
 req.footer=output.footer;
 req.output_blob=output;
 req.watermark=watermark;
 return true;
}
static int process(void*self,const RequestPrefix*r){
 if(!r||!r->inputs.begin_node||r->outputs.size!=1||!r->outputs.begin_node)return real_process(self,r);
 auto*in=(const MapNodePrefix*)r->inputs.begin_node;auto*out=(const MapNodePrefix*)r->outputs.begin_node;
 uint32_t port;memcpy(&port,in->tree_and_key+0x20,sizeof(port));
 if(port!=0||!in->begin||!out->begin)return real_process(self,r);
 auto en=find_name(in->begin->metadata,"xiaomi.snapshot.imageName");
 auto st=find_tag(in->begin->metadata,0xe0010);
 char name[80]{};
 int64_t ts=0;
 if(en.data&&en.type==0&&en.count<sizeof(name))memcpy(name,en.data,en.count);
 if(st.data&&st.type==3&&st.count==1)memcpy(&ts,st.data,sizeof(ts));
 if(!name[0]||ts<=0)return real_process(self,r);
 JpegRequest request{self,*in->begin,*out->begin};
 size_t bytes=classic_finish_request(name,ts,get_buffers,&request);
 if(!bytes)return real_process(self,r);
 if(request.watermark){
  const auto& output=request.output_blob;
  Bytes gain;
  try{
   const auto range=classic_jpeg::gain_range({output.data,bytes});
   gain.assign(output.data+range.start,output.data+range.start+range.size);
  }catch(const std::exception& e){
   LOG("watermark %s: %s",name,e.what());
   return real_process(self,r);
  }
  const int status=real_process(self,r);
  if(status!=0)return status;
  try{
   const auto original=image_blob(self,request.output,true);
   if(!original.size)throw std::runtime_error("stock JPEG/R unavailable");
   Bytes stock(original.data,original.data+original.size);
   classic_jpeg::replace_stock_gain(stock,gain,original.capacity);
   memcpy(original.data,stock.data(),stock.size());
   request.footer=original.footer;
   bytes=stock.size();
   LOG("watermark %s stock metadata retained, RGB gain bytes=%zu",name,gain.size());
  }catch(const std::exception& e){
   LOG("watermark %s retained stock result: %s",name,e.what());
   return status;
  }
 }
 constexpr uint16_t id=255;
 uint32_t size=(uint32_t)bytes;
 memcpy(request.footer,&id,sizeof(id));
 memcpy(request.footer+4,&size,sizeof(size));
 return 0;
}
static void*create(void*self){
 void*p=real_create(self);if(!p)return p;auto vt=*(void***)p;Dl_info d{};
 if(!dladdr(vt[2],&d)||(uintptr_t)vt[2]-(uintptr_t)d.dli_fbase!=0x1a404){LOG("create original vtable mismatch; forwarding unchanged");return p;}
 real_process=(int(*)(void*,const RequestPrefix*))vt[2];memcpy(plugin_table,vt-2,sizeof(plugin_table));plugin_table[4]=(void*)process;*(void***)p=plugin_table+2;LOG("create wrapped process; original prepareImageBuffer retained");return p;
}
extern "C" __attribute__((visibility("default"))) int connect(void*manager){
 library=dlopen("/odm/lib64/camera/plugins/.aurora-native/.aurora-original-jpegr.bin",RTLD_NOW|RTLD_LOCAL);
 void*u=dlopen("libcom.xiaomi.pluginutils.so",RTLD_NOW|RTLD_LOCAL);void*m=dlopen("libcom.xiaomi.metadatautils.so",RTLD_NOW|RTLD_LOCAL);
 auto table=library?(void**)dlsym(library,"_ZTV23jpegrAggrPluginProvider"):nullptr;
 auto add=u?(int(*)(void*,void*))dlsym(u,"_ZN7mialgo215ProviderManager3addEPNS_8ProviderE"):nullptr;
 blob_of=u?(void*(*)(const void*))dlsym(u,"_ZN7mialgo211PluginUtils11getJpegBlobERKNS_13MiImageBufferE"):nullptr;
 jpeg_size=u?(bool(*)(const void*,uint32_t*))dlsym(u,"_ZN7mialgo211PluginUtils12findJpegSizeERKNS_13MiImageBufferEPj"):nullptr;
 find_name=m?(MetadataEntry(*)(const void*,const char*))dlsym(m,"_ZNK10MiMetadata4findEPKc"):nullptr;
 find_tag=m?(MetadataEntry(*)(const void*,uint32_t))dlsym(m,"_ZNK10MiMetadata4findEj"):nullptr;
 if(!manager||!table||!add||!blob_of||!jpeg_size||!find_name||!find_tag){LOG("connect missing ABI %s",dlerror());return 0;}
 memcpy(provider_table,table,sizeof(provider_table));real_create=(void*(*)(void*))table[6];provider_table[6]=(void*)create;
 void**p=(void**)operator new(sizeof(void*));*p=provider_table+2;int result=add(manager,p);LOG("connect original provider wrapped result=%d",result);return result;
}
