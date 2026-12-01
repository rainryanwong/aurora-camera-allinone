#include <dlfcn.h>
#include "request_path.h"
#include "shot.h"
#include <memory>
#include <link.h>
#include <android/log.h>
#include <atomic>
#include <algorithm>
#include <cstdint>
#include <cstring>
#include <cstdio>
#include <fcntl.h>
#include <unistd.h>
#include <sys/stat.h>
#include <sys/mman.h>
#include <sys/ioctl.h>
#include <linux/dma-buf.h>
#include <cerrno>
#include <cstdlib>
#include <pthread.h>
#ifndef AURORA_FEATURE4_IMAGE
#define AURORA_FEATURE4_IMAGE 0
#endif
#include <android/hardware_buffer.h>
#include <media/NdkImage.h>
#ifndef AURORA_SHADOW_ROUTE
#define AURORA_SHADOW_ROUTE 0
#endif
#ifndef AURORA_SHADOW_IMAGE
#define AURORA_SHADOW_IMAGE 0
#endif
#ifndef AURORA_FORCE_HDR_MODE
#define AURORA_FORCE_HDR_MODE 0
#endif
#ifndef AURORA_FORCE_IPE_PAIR
#define AURORA_FORCE_IPE_PAIR 0
#endif
#include "donor_hlg_curve.h"
#include "gamma950_default.h"
#include "gamma_ultra.h"
#include "madrid_tele_gamma.h"
#include <camera/NdkCameraMetadataTags.h>
#define LOG(...) __android_log_print(ANDROID_LOG_INFO,"AuroraBinding",__VA_ARGS__)
using Create=void*(*)(void*);using Process=uint32_t(*)(void*,void*);
static Create original_create;static Process original_pre,original_process;
static std::atomic<bool> classic_request{false};
static std::atomic<bool> ultrawide_request{false},tele_tuning_request{false};
static std::atomic<const char*> capture_bps_prefix{nullptr};
static std::atomic<long> capture_bps_camera{-1};
static bool match_capture_bps(const char* name,unsigned phase){
 const auto* prefix=capture_bps_prefix.load();
 if(!prefix)return false;
 const size_t length=strlen(prefix);
 if(!name||strncmp(name,prefix,length))return false;
 const char* first=name+length;
 char* end=nullptr;
 long camera=strtol(first,&end,10);
 if(end==first||*end||camera<0)return false;
 if(phase==4){
  long empty=-1;
  capture_bps_camera.compare_exchange_strong(empty,camera);
 }
 return capture_bps_camera.load()==camera;
}
static thread_local uint8_t shadow_creation[0x30];
struct CreationRecord { void* manager; uint8_t bytes[0x30]; };
static CreationRecord creation_records[64]{};
static unsigned creation_count=0;
static pthread_mutex_t creation_mutex=PTHREAD_MUTEX_INITIALIZER;
static bool load_creation(void*manager){
 bool found=false;pthread_mutex_lock(&creation_mutex);
 for(unsigned i=0;i<creation_count;i++)if(creation_records[i].manager==manager){memcpy(shadow_creation,creation_records[i].bytes,0x30);found=true;break;}
 pthread_mutex_unlock(&creation_mutex);return found;
}
static std::atomic<void*> shadow_source{nullptr};
static std::atomic_flag capture_busy=ATOMIC_FLAG_INIT;
static thread_local char capture_name[80];
using Destroy=void(*)(void*);
static Destroy original_destroy;
static std::atomic<void*> image_shadow{nullptr};
static std::atomic<unsigned> mapper_phase{0};
using HDRMode=uint32_t(*)(void*,uint64_t);
static HDRMode real_hdr_mode;
static uint32_t(*node_num_outputs)(void*);
static void*(*node_get_output)(void*,uint32_t);
static const char*(*node_pipeline_name)(void*);
static uint64_t trace_ipe(void*,void*,uintptr_t,uintptr_t);
static uint64_t trace_module(void*,void*,uintptr_t,uintptr_t);
static uint64_t trace_gamma(void*,void*,uintptr_t,uintptr_t);
static uint64_t trace_tmc_interp(void*,void*,uintptr_t);
static uint64_t trace_tmc_copy(void*,void*,size_t);
static uint64_t private_tmc_view(uint64_t);
static std::atomic<bool> pair_tmc_ready{false},pair_gamma_ready{false};
static std::atomic<unsigned> pair_gamma_channels{0};
static std::atomic<float> pair_drc{0},pair_lux{0};
static thread_local bool tmc_private_context=false;
static thread_local void* tmc_region_output=nullptr;
static thread_local bool tmc_region_changed=false;
static uint64_t trace_tmc_select(void*,void*,uintptr_t,uintptr_t);
static uint64_t trace_bps_gamma(void*,void*);
using IPECall=uint64_t(*)(void*,void*,uintptr_t,uintptr_t);
using PairCall=uint64_t(*)(void*,void*);
static IPECall real_ipe,real_module,real_gamma,real_tmc_select;
static PairCall real_bps_gamma;
static uint64_t(*real_tmc_interp)(void*,void*,uintptr_t);
static thread_local bool ipe_scope=false,bps_scope=false;
static std::atomic<void*> normal_bps_object{nullptr};
static std::atomic<unsigned> bps_applied{0},gamma_saved{0};

static uint64_t dispatch_color(void*node,uint64_t request,uintptr_t c,uintptr_t d,
                               uint64_t marker,uint64_t cookie){
 void*input=(void*)request;
 if(marker==0x4a495045&&cookie==0xb5b6afba)return trace_ipe(node,input,c,d);
 if(marker==0x4a4d4f44&&cookie==0xb5b2b0bb)return trace_module(node,input,c,d);
 if(marker==0x4a47414d&&cookie==0xb5b8beb2)return trace_gamma(node,input,c,d);
 if(marker==0x4a425047&&cookie==0xb5bdafb8)return trace_bps_gamma(node,input);
 if(marker==0x4a544d43&&cookie==0xb5abb2bc)return trace_tmc_copy(node,input,(size_t)c);
 if(marker==0x4a544d49&&cookie==0xb5abb2b6)return trace_tmc_interp(node,input,c);
 if(marker==0x4a544d53&&cookie==0xb5abb2ac)return trace_tmc_select(node,input,c,d);
 return real_hdr_mode(node,request);
}

static uint64_t trace_module(void*manager,void*name,uintptr_t modes,uintptr_t count){
 uint64_t result=real_module(manager,name,modes,count);
 if(name&&tmc_private_context&&strcmp((const char*)name,"tmc142_sw_v2")==0)return private_tmc_view(result);
 return result;
}
static bool pack_tele_gamma(uintptr_t vector,uint32_t* curve){
 if(!vector)return false;
 const float* limits[2];
 memcpy(limits,(const void*)vector,sizeof(limits));
 constexpr unsigned custom_aec5=40;
 const auto begin=(uintptr_t)limits[0],end=(uintptr_t)limits[1];
 if(!begin||end<begin||(end-begin)/sizeof(float)<=custom_aec5)return false;
 const float* values=limits[0];
 return madrid_tele_gamma::pack(values[custom_aec5],values[2],values[0],curve);
}
static uint64_t trace_gamma(void*input,void*output,uintptr_t c,uintptr_t d){
 unsigned phase=mapper_phase.load();
 uint64_t rc=real_gamma(input,output,c,d);
 if(rc||!output||phase!=3||!classic_request.load())return rc;
 if(bps_scope&&input&&!bps_applied.fetch_add(1)){
  uint32_t platform;uint16_t selector;
  memcpy(&platform,(char*)input+0x38,4);memcpy(&selector,(char*)input+0x3c,2);
  if(platform!=0x80800||selector!=0)return rc;
  for(unsigned k=0;k<3;k++){
   uint32_t*lut=nullptr;memcpy(&lut,(char*)output+8+k*8,8);if(!lut)continue;
   bool valid=true;for(unsigned i=0;i<256;i++)valid&=(lut[i]&0xff000000U)==0;
   if(!valid){LOG("BPS identity rejected packing channel=%u",k);continue;}
   for(unsigned i=0;i<256;i++){uint32_t base=i*16U,next=(i==255)?4095U:(i+1)*16U;lut[i]=base|((next-base)<<12);}
  }
 }else if(!bps_scope&&ipe_scope&&!gamma_saved.fetch_add(1)){
  uint32_t curve[256];
  const auto select=ultrawide_request.load()?ultra_gamma_pack:g950_pack;
  bool paired=pair_tmc_ready.load()&&(tele_tuning_request.load()?pack_tele_gamma(c,curve):select(pair_drc.load(),pair_lux.load(),curve));
  for(unsigned k=0;k<3;k++){
   uint32_t*lut=nullptr;memcpy(&lut,(char*)output+8+k*8,8);if(!lut)continue;
   bool valid=true;for(unsigned i=0;i<256;i++)valid&=(lut[i]&0xfff00000U)==0;
   if(!valid){LOG("donor HLG adapter rejected LUT packing channel=%u",k);continue;}
   memcpy(lut,paired?curve:donor_hlg_lut,1024);
   if(paired){unsigned bits=pair_gamma_channels.fetch_or(1U<<k)|(1U<<k);if(bits==7)pair_gamma_ready.store(true);}
  }
 }
 return rc;
}
static uint64_t trace_bps_gamma(void*object,void*input){
 unsigned phase=mapper_phase.load();bool previous=bps_scope;bps_scope=false;
 if(object&&input&&(phase==3||phase==4)){
  void*modes=nullptr;memcpy(&modes,(char*)input+0x1d20,8);
  bool snapshot=false;
  if(modes){uint32_t count;memcpy(&count,modes,4);if(count<=7){for(unsigned i=0;i<count;i++){uint32_t q[2];memcpy(q,(char*)modes+4+i*8,8);snapshot|=q[0]==2&&q[1]==1;}}}
  const char*identifier=nullptr;memcpy(&identifier,(char*)object+0x150,8);
  bool target=identifier&&(strcmp(identifier,"ZSLSnapshotYUVHAL_BPS0_cam0")==0||strcmp(identifier,"IdealRaw2YUV_BPS0_cam0")==0);
  if(ultrawide_request.load()||tele_tuning_request.load()){
   if(snapshot&&phase==4)match_capture_bps(identifier,phase);
   target=false;
  }
  if(snapshot&&target&&phase==4){void*empty=nullptr;normal_bps_object.compare_exchange_strong(empty,object);}
  void*normal=normal_bps_object.load();
  bps_scope=snapshot&&target&&normal&&((phase==4&&object==normal)||(phase==3&&object!=normal));
 }
 uint64_t result=real_bps_gamma(object,input);
 bps_scope=previous;return result;
}

static bool gain_p010_output(void*node){
 constexpr uint32_t camx_p010=0x16;
 constexpr uint32_t bt2020_itu_hlg=0x12060000;
 uint32_t n=node_num_outputs(node);if(n>16)return false;
 for(uint32_t i=0;i<n;i++){
  void*port=node_get_output(node,i);
  if(!port)continue;
  uint32_t format=0,color=0;memcpy(&format,(char*)port+0x54,4);memcpy(&color,(char*)port+0x58,4);
  if(color==bt2020_itu_hlg)return true;
  // IdealRaw2YUV can leave the dataspace unset on its P010 port.
  // Only the separate capture conversion reaches this check.
  if(!color&&format==camx_p010&&!strcmp(node_pipeline_name(node),"IdealRaw2YUV"))return true;
 }
 return false;
}
alignas(16) static unsigned char tmc_private_module[3][0xc0];
static pthread_mutex_t tmc_view_mutex=PTHREAD_MUTEX_INITIALIZER;
static uint64_t tmc_original_module[3]{};
static uint64_t private_tmc_view(uint64_t original){
 if(!original||!tmc_private_context||mapper_phase.load()!=3||!classic_request.load())return original;
 uint32_t version=0,enable=0;memcpy(&version,(char*)original+0x18,4);memcpy(&enable,(char*)original+0x40,4);
 if(version!=0x40001||enable>1){LOG("PAIRED TMC view rejected version=0x%x enable=%u",version,enable);return original;}
 pthread_mutex_lock(&tmc_view_mutex);
 const unsigned slot=tele_tuning_request.load()?2:ultrawide_request.load()?1:0;
 if(tmc_original_module[slot]!=original){
  auto* view=tmc_private_module[slot];
  memcpy(view,(void*)original,sizeof(tmc_private_module[slot]));
  uint32_t one=1;memcpy(view+0x40,&one,4);tmc_original_module[slot]=original;
 }
 uint64_t chosen=(uint64_t)tmc_private_module[slot];
 pthread_mutex_unlock(&tmc_view_mutex);
 return chosen;
}
static uint64_t trace_tmc_copy(void*dst,void*src,size_t bytes){
 memcpy(dst,src,bytes);
 if(tmc_private_context&&mapper_phase.load()==3&&dst==tmc_region_output&&bytes==0x170&&classic_request.load()){
  if(tele_tuning_request.load()){
   // The telephoto conversion retains its own BPS and interpolated tone anchors.
   tmc_region_changed=true;
   return (uint64_t)dst;
  }
  const unsigned offsets[5]={0x24,0x6c,0x70,0x88,0x8c};float before[5];bool valid=true;
  for(unsigned i=0;i<5;i++){memcpy(before+i,(char*)dst+offsets[i],4);valid&=before[i]>=0&&before[i]<=1023;}
  if(valid){
   for(unsigned i=ultrawide_request.load()?1:0;i<5;i++){float v=before[i]*.203f;memcpy((char*)dst+offsets[i],&v,4);}
   tmc_region_changed=true;
  }
 }
 return (uint64_t)dst;
}

static uint64_t trace_tmc_select(void*object,void*input,uintptr_t c,uintptr_t d){
 const char*name=nullptr;if(object)memcpy(&name,(char*)object+0x158,8);
 bool previous=tmc_private_context;
 const unsigned phase=mapper_phase.load();
 tmc_private_context=phase==3&&classic_request.load()&&name&&
     ((ultrawide_request.load()||tele_tuning_request.load())?match_capture_bps(name,phase):
      (!strcmp(name,"ZSLSnapshotYUVHAL_BPS0_cam0")||!strcmp(name,"IdealRaw2YUV_BPS0_cam0")));
 uint64_t rc=real_tmc_select(object,input,c,d);
 tmc_private_context=previous;
 return rc;
}
static uint64_t trace_tmc_interp(void*input,void*region,uintptr_t controls){
 void*previous_region=tmc_region_output;bool previous_changed=tmc_region_changed;
 tmc_region_output=region;tmc_region_changed=false;
 uint64_t rc=real_tmc_interp(input,region,controls);
 if(tmc_private_context&&tmc_region_changed&&rc==1){
  void*adrc=nullptr;memcpy(&adrc,(char*)input+0x40,8);uint32_t en=0,ver=0;
  if(adrc){memcpy(&en,adrc,4);memcpy(&ver,(char*)adrc+8,4);}
  float lux=0,drc=0;memcpy(&lux,(char*)input+0x10,4);memcpy(&drc,(char*)input+0x18,4);
  uint32_t platform=0;memcpy(&platform,(char*)input+8,4);
  if(platform==0x80800&&en==1&&ver==6&&drc>=1&&drc<=1000&&lux>=0&&lux<=2000){
   pair_drc.store(drc);pair_lux.store(lux);pair_tmc_ready.store(true);
  }
 }
 tmc_region_output=previous_region;tmc_region_changed=previous_changed;
 return rc;
}
static uint64_t trace_ipe(void*node,void*input,uintptr_t c,uintptr_t d){
 bool previous=ipe_scope;unsigned phase=mapper_phase.load();
 bool scoped=phase==3&&gain_p010_output(node);
 if(phase==4){const char*name=node_pipeline_name(node);scoped=!strcmp(name,"ZSLSnapshotYUVHAL")||!strcmp(name,"IdealRaw2YUV");}
 ipe_scope=scoped;
 uint64_t rc=real_ipe(node,input,c,d);
 ipe_scope=previous;
 return rc;
}
static void install_ipe_trace(uintptr_t base){
 real_tmc_interp=(decltype(real_tmc_interp))(base+0x1189854);
 real_tmc_select=(decltype(real_tmc_select))(base+0x118986c);
 real_module=(decltype(real_module))(base+0x118971c);
 real_bps_gamma=(decltype(real_bps_gamma))(base+0x1189794);
 real_gamma=(decltype(real_gamma))(base+0x1189734);
 real_ipe=(IPECall)(base+0x11896d4);
}
static void install_hdr_trace(){
 void*base=dlopen("/odm/lib64/hw/camera.qcom.so",RTLD_NOW|RTLD_NOLOAD);
 void*platform=dlopen("/odm/lib64/hw/camera.qcom.sm8650.so",RTLD_NOW|RTLD_NOLOAD);
 if(!base||!platform){LOG("hdr mode driver absent");return;}
 real_hdr_mode=(HDRMode)dlsym(base,"_ZN4CamX4Node10GetHDRModeEm");
 node_num_outputs=(uint32_t(*)(void*))dlsym(base,"_ZNK4CamX4Node17GetNumOutputPortsEv");
 node_get_output=(void*(*)(void*,uint32_t))dlsym(base,"_ZN4CamX4Node13GetOutputPortEj");
 node_pipeline_name=(const char*(*)(void*))dlsym(base,"_ZNK4CamX4Node15GetPipelineNameEv");
 if(!real_hdr_mode||!node_num_outputs||!node_get_output||!node_pipeline_name){LOG("hdr mode getters missing");return;}
 // The platform library imports GetHDRMode at this hash-pinned GOT slot.
 // dl_iterate_phdr gives the loaded platform base without an invented export.
 struct Locate {uintptr_t value;};Locate locate{};
 dl_iterate_phdr([](dl_phdr_info*info,size_t,void*data){if(info->dlpi_name&&strstr(info->dlpi_name,"/camera.qcom.sm8650.so")){((Locate*)data)->value=info->dlpi_addr;return 1;}return 0;},&locate);
 if(!locate.value){LOG("hdr mode platform base missing");return;}
 install_ipe_trace(locate.value);
 auto**slot=(void**)(locate.value+0x11c6980);if(*slot!=(void*)real_hdr_mode){LOG("hdr mode slot mismatch");return;}
 size_t page=(size_t)sysconf(_SC_PAGESIZE);if(page!=4096){LOG("hdr mode page size unsupported");return;}
 uintptr_t begin=(uintptr_t)slot&~(page-1);
 if(mprotect((void*)begin,page,PROT_READ|PROT_WRITE)){LOG("hdr mode GOT protection failed errno=%d",errno);return;}
 __atomic_store_n(slot,(void*)dispatch_color,__ATOMIC_RELEASE);
 int rc=mprotect((void*)begin,page,PROT_READ);LOG("color dispatch installed restore_protection=%d",rc);
}
static uint32_t u32(const void*p,unsigned n){uint32_t x;memcpy(&x,(const char*)p+n,4);return x;}
static void*ptr(const void*p,unsigned n){void*x;memcpy(&x,(const char*)p+n,8);return x;}
static void*trace_create(void*p){
 void*h=original_create(p);
 if(p&&h&&u32(p,12)==2&&((u32(p,16)==1&&u32(h,0x58)==5)||((u32(p,16)==0||u32(p,16)==17)&&u32(h,0x58)==4))){
 pthread_mutex_lock(&creation_mutex);unsigned i=0;
 for(;i<creation_count;i++)if(creation_records[i].manager==h)break;
 if(i<64){if(i==creation_count)creation_count++;creation_records[i].manager=h;memcpy(creation_records[i].bytes,p,0x30);}
 pthread_mutex_unlock(&creation_mutex);
 if(i==64)LOG("source creation registry full: original only");
}
 return h;
}
static uint32_t aec_tag,sensor_gain_tag,shot_name_tag,linear_frame_tag,hdrsr_tag;
static uint32_t camera_ids_tag,render_tag,app_module_tag,live_tag,night_motion_tag;
static void* single_input(void* p){
 if(!p||u32(p,0x10)!=1||u32(p,0x28)!=1)return nullptr;
 void* node=ptr(p,0);
 if(!node)return nullptr;
 void* input=ptr(node,0x28);
 return input&&(uintptr_t)ptr(node,0x30)==(uintptr_t)input+56?input:nullptr;
}
static const uint8_t* metadata_field(const void* opaque,uint32_t tag,uint8_t type,uint32_t count,uint32_t* found=nullptr){
 const auto* md=static_cast<const uint8_t*>(opaque);
 if(!md||!tag)return nullptr;
 const uint32_t size=u32(md,0),n=u32(md,12),start=u32(md,20),dn=u32(md,24),ds=u32(md,32);
 if(size<48||size>8*1024*1024||u32(md,4)!=1||start<48||start+uint64_t(n)*16>ds||ds+uint64_t(dn)>size)return nullptr;
 for(uint32_t i=0;i<n;i++){
  const auto* e=md+start+i*16;
  if(u32(e,0)!=tag||e[12]!=type)continue;
  const uint32_t entries=u32(e,4);
  if(count?entries!=count:entries==0||entries>=80)return nullptr;
  if(found)*found=entries;
  const uint32_t bytes=entries*(type==0?1:4);
  if(bytes<=4)return e+8;
  const uint32_t offset=u32(e,8);
  return offset+uint64_t(bytes)<=dn?md+ds+offset:nullptr;
 }
 return nullptr;
}
static thread_local bool ordinary_node=false;
struct HdrsrInput {
 alignas(8) uint8_t tree[0x40],entry[56];
 std::unique_ptr<uint8_t,decltype(&free)> metadata{nullptr,free};

 bool prepare(void* request,bool ordinary=false){
  auto* source=single_input(request);
  const auto* physical=source?ptr(source,0x28):nullptr;
  const auto* logical=ptr(request,0x30);
  const auto* auxiliary_aec=metadata_field(physical,aec_tag,0,0x130);
  const auto* capture_aec=metadata_field(logical,aec_tag,0,0x130);
  if(!physical||(!ordinary&&(!auxiliary_aec||!capture_aec)))return false;
  const size_t size=u32(physical,0);
  metadata.reset((uint8_t*)malloc(size));
  if(!metadata)return false;
  memcpy(metadata.get(),physical,size);
  if(ordinary){
   // The fusion output already has the framing of the logical shot.
   const auto* sensor_crop=metadata_field(physical,ACAMERA_SCALER_CROP_REGION,1,4);
   const auto* fused_crop=metadata_field(logical,ACAMERA_SCALER_CROP_REGION,1,4);
   if(sensor_crop&&fused_crop)memcpy(metadata.get()+(sensor_crop-(const uint8_t*)physical),fused_crop,4*sizeof(int32_t));
  }
  if(!ordinary){
  auto* aec=metadata.get()+(auxiliary_aec-(const uint8_t*)physical);
  constexpr unsigned exposure_fields[]={0x14,0x34,0x54,0x88,0x90};
  for(auto offset:exposure_fields)memcpy(aec+offset,capture_aec+offset,4);
  const auto* aux_sensor=metadata_field(physical,sensor_gain_tag,2,1);
  const auto* capture_sensor=metadata_field(logical,sensor_gain_tag,2,1);
  if(aux_sensor&&capture_sensor)memcpy(metadata.get()+(aux_sensor-(const uint8_t*)physical),capture_sensor,4);
  }
  memcpy(tree,ptr(request,0),sizeof(tree));
  memcpy(entry,source,sizeof(entry));
  void* cloned=metadata.get(),*first=entry,*end=entry+sizeof(entry);
  memcpy(entry+0x28,&cloned,8);
  memcpy(tree+0x28,&first,8);memcpy(tree+0x30,&end,8);memcpy(tree+0x38,&end,8);
  return true;
 }
 void apply(uint8_t* params){
  void* root=tree,*header=params+8;
  memcpy(tree+0x10,&header,8);
  memcpy(params,&root,8);memcpy(params+8,&root,8);
 }
};
static void shadow_size(void* node,bool main_i2y,uint32_t& width,uint32_t& height){
 width=u32(node,0x2c);
 height=u32(node,0x30);
 if(main_i2y||(ordinary_node&&width==4096)){width/=2;height/=2;}
}
static void shadow_capability(void*manager,void*p,HdrsrInput* hdrsr,bool snsc_main=false){
 if(AURORA_SHADOW_ROUTE==0)return;
 if(!original_destroy||manager!=shadow_source.load())return;
 void*md=ptr(p,0x30);uint32_t size=md?u32(md,0):0;
 void*node=ptr(p,0x18);
 if(size<48||size>2*1024*1024||u32(p,0x28)!=1||!node){LOG("capability rejected input bounds");return;}
 // Both cases use the same actual six creation words and copied metadata.
 // Callback/private pointers are intentionally absent; no image Process is run.
 uint8_t creation[0x30];memcpy(creation,shadow_creation,sizeof(creation));memset(creation+0x18,0,0x18);
 // Existing IdealRaw2Yuv routing uses mode2/type2; this is a separate route,
 // not an assertion that its RAW semantics equal the live Bayer branch.
 bool feature4=u32(manager,0x58)==4;
 uint32_t route=feature4?u32(creation,0x10):AURORA_SHADOW_ROUTE;memcpy(creation+0x10,&route,4);
 // Feature4 is its own native I2Y route, not the known-failing type2 B2Y path.
 const uint32_t format=54;{
  void*copy=malloc(size);if(!copy){LOG("capability metadata allocation failed");return;}memcpy(copy,md,size);
  uint8_t params[0x40],out_node[0x60]={0};memcpy(params,p,sizeof(params));
  if(hdrsr)hdrsr->apply(params);
  void*root=out_node;void*end=params+0x20;uintptr_t one=1;
  memcpy(params+0x18,&root,8);memcpy(params+0x20,&root,8);memcpy(params+0x28,&one,8);memcpy(params+0x30,&copy,8);
  memcpy(out_node+0x10,&end,8);out_node[0x18]=1;memcpy(out_node+0x20,(uint8_t*)node+0x20,0x40);memcpy(out_node+0x28,&format,4);
  if(feature4||snsc_main){
   uint32_t wh[2];
   shadow_size(node,!hdrsr,wh[0],wh[1]);
   memcpy(out_node+0x2c,wh,sizeof(wh));
  }
  void*h=original_create(creation);mapper_phase.store(2);uint32_t rc=h?original_pre(h,params):0xffffffff;mapper_phase.store(0);
  if(AURORA_SHADOW_IMAGE&&(!feature4||AURORA_FEATURE4_IMAGE)&&h&&rc==0&&format==54)image_shadow.store(h);
  else if(h)original_destroy(h);
  free(copy);
  if(rc!=0){LOG("P010 preprocess failed %s rc=%u",capture_name,rc);return;}
 }
}
static bool witness_timestamp(void*md,int64_t*out){
 if(!md)return false;uint32_t size=u32(md,0),n=u32(md,12),cap=u32(md,16),start=u32(md,20),dn=u32(md,24),dc=u32(md,28),ds=u32(md,32);
 if(size<48||size>8*1024*1024||u32(md,4)!=1||n>cap||cap>16384||start<48||start+(uint64_t)cap*16>ds||dn>dc||ds+(uint64_t)dc>size)return false;
 for(uint32_t i=0;i<n;i++){auto*e=(uint8_t*)md+start+i*16;if(u32(e,0)==0xe0010&&u32(e,4)==1&&e[12]==3){uint32_t off=u32(e,8);if((uint64_t)off+8>dn)return false;memcpy(out,(uint8_t*)md+ds+off,8);return *out>0;}}
 return false;
}
static bool witness_name(void*md,char*name){
 uint32_t size=md?u32(md,0):0;if(size<48||size>8*1024*1024)return false;
 unsigned matches=0;for(uint32_t i=0;i+5<size;i++)if(!memcmp((char*)md+i,"IMG_",4)){
  size_t len=strnlen((char*)md+i,std::min((size_t)79,(size_t)size-i));if(len<79&&i+len<size&&((char*)md)[i+len]==0){memcpy(name,(char*)md+i,len);name[len]=0;matches++;}}
 return matches==1&&capture_name_ok(name);
}
static bool snapshot_name(void* metadata,char* name){
 uint32_t length=0;
 if(const auto* value=metadata_field(metadata,shot_name_tag,0,0,&length)){
  memcpy(name,value,length);
  name[length]=0;
  return capture_name_ok(name);
 }
 return witness_name(metadata,name);
}
static bool read_witness(void*p,uint32_t feature,bool hdr,ClassicRawWitness& raw,int64_t& first,bool snsc_main=false){
 if(!p||u32(p,0x10)!=1||u32(p,0x28)!=1)return false;
 void*n=ptr(p,0);void*b=n?ptr(n,0x28):nullptr;void*end=n?ptr(n,0x30):nullptr;void*out=ptr(p,0x18);
 if(!b||!end||!out||(uintptr_t)end<=(uintptr_t)b)return false;
 size_t bytes=(uintptr_t)end-(uintptr_t)b;if(bytes%56||bytes>16*56)return false;unsigned count=bytes/56;
 const uint32_t format=hdr?54:35,width=hdr?2048:4096;
 const uint32_t height=u32(out,0x30);
 if((feature==9?count<2:count!=1)||u32(out,0x28)!=format||u32(out,0x2c)!=width||
    (height!=(hdr?1536:3072)&&height!=(hdr?1152:2304)))return false;
 const uint32_t raw_format=u32(b,0);
 if((raw_format!=AIMAGE_FORMAT_RAW16&&raw_format!=AIMAGE_FORMAT_RAW10)||u32(b,4)!=4096||
    (u32(b,8)!=3072&&u32(b,8)!=2304))return false;
 // I2Y and SNSC pass the fused RAW by fd. Legacy Bayer/MFNR uses a graphic handle.
 const auto kind=u32(b,0x1c);
 if(ordinary_node?(kind!=1&&(kind!=0||!ptr(b,0x10))):
    ((feature==4||snsc_main)?kind!=1:(kind!=0||!ptr(b,0x10))))return false;
 int fd=(int)u32(b,0x18);struct stat st{};if(fd<3||fstat(fd,&st)||st.st_size<=0)return false;
 int64_t global=0,output=0,timestamps[16]{};
 if(!witness_timestamp(ptr(p,0x30),&global)||!witness_timestamp(ptr(out,0x50),&output))return false;
 for(unsigned i=0;i<count;i++)if(!witness_timestamp(ptr((char*)b+i*56,0x28),&timestamps[i]))return false;
 if((!snsc_main&&global!=timestamps[0])||output!=timestamps[0]){LOG("fusion witness timestamp global=%lld input0=%lld output=%lld",(long long)global,(long long)timestamps[0],(long long)output);return false;}
 raw={(uint64_t)st.st_dev,(uint64_t)st.st_ino,(uint64_t)st.st_size,timestamps[0],u32(p,0x38)};
 first=snsc_main?global:*std::min_element(timestamps,timestamps+count);
 return true;
}

static void note_fusion(void*p,uint32_t feature,const char* name){
 ClassicRawWitness raw{};int64_t first=0;
 if(read_witness(p,feature,false,raw,first))classic_note_fusion(name,first,&raw);
}

static bool read_full_sdr(void*node,uint8_t*packed,const char* name=nullptr,int64_t timestamp=0,uint32_t frame=0){
 // The native I2Y branch returns a full-size GraphicBuffer, unlike v9's
 // half-size fd-backed B2Y output. Read that SAME original output and reduce
 // it to the matching producer dimensions for the gainmap.
 const uint32_t height=u32(node,0x30);
 if(u32(node,0x28)!=35||u32(node,0x2c)!=4096||(height!=3072&&height!=2304)||u32(node,0x44)!=0||!ptr(node,0x38))return false;
 const uint32_t half_height=height/2;
 void*w=dlopen("libnativewindow.so",RTLD_NOW|RTLD_LOCAL);if(!w)return false;
 auto import=w?(int(*)(const AHardwareBuffer_Desc*,const void*,int,AHardwareBuffer**))dlsym(w,"AHardwareBuffer_createFromHandle"):nullptr;
 auto lock=(decltype(&AHardwareBuffer_lockPlanes))dlsym(w,"AHardwareBuffer_lockPlanes");
 auto unlock=(decltype(&AHardwareBuffer_unlock))dlsym(w,"AHardwareBuffer_unlock");
 auto release=(decltype(&AHardwareBuffer_release))dlsym(w,"AHardwareBuffer_release");
 AHardwareBuffer*b=nullptr;AHardwareBuffer_Planes planes{};bool locked=false,ok=false;
 
 AHardwareBuffer_Desc d{};d.width=4096;d.height=height;d.layers=1;d.format=35;d.usage=0x333;d.stride=4096;
 if(import&&lock&&unlock&&release&&!import(&d,ptr(node,0x38),3,&b)&&b&&!lock(b,AHARDWAREBUFFER_USAGE_CPU_READ_RARELY,-1,nullptr,&planes)){
  locked=true;bool layout=planes.planeCount==3;
  for(unsigned k=0;k<3&&layout;k++){
   unsigned width=k?2048:4096;
   layout=planes.planes[k].data&&planes.planes[k].pixelStride==(k?2U:1U)&&planes.planes[k].rowStride>=(width-1)*planes.planes[k].pixelStride+1;
  }
  if(layout){
   if(name){
    classic_submit_hdrsr_sdr(name,timestamp,frame,&planes,half_height);
    ok=true;
   }else{
    for(unsigned k=0;k<3;k++){
     auto&v=planes.planes[k];unsigned cols=k?1024:2048,rows=k?half_height/2:half_height;
     for(unsigned y=0;y<rows;y++)for(unsigned x=0;x<cols;x++){
      const uint8_t*q=(const uint8_t*)v.data+y*2*v.rowStride+x*2*v.pixelStride;
      unsigned a=q[0]+q[v.pixelStride]+q[v.rowStride]+q[v.rowStride+v.pixelStride];
      // Feature 4 presents V/U planes. Store U/V for the gain SDK and range reference.
      size_t dest=k?2048U*half_height+y*2048+x*2+(2-k):y*2048+x;
      packed[dest]=(uint8_t)((a+2)/4);
     }
    }
    ok=true;
   }
  }
 }
 if(locked)unlock(b,nullptr);if(b&&release)release(b);dlclose(w);return ok;
}
static void shadow_image(void*manager,void*p,HdrsrInput* hdrsr,void* pending_source,bool snsc_main){
 if(manager!=shadow_source.load())return;
 void*h=image_shadow.exchange(nullptr);if(!h)return;
 void*md=ptr(p,0x30);uint32_t size=md?u32(md,0):0;void*node=ptr(p,0x18);
 if(size<48||size>2*1024*1024||u32(p,0x28)!=1||!node){LOG("image rejected descriptor");original_destroy(h);return;}
 bool feature4=u32(manager,0x58)==4;
 uint32_t width,height;
 shadow_size(node,(feature4&&!hdrsr)||snsc_main,width,height);
 if(width!=2048||(height!=1536&&height!=1152)){LOG("image rejected geometry %ux%u",width,height);original_destroy(h);return;}
 const size_t early_size=width*height*3/2;
 const bool ultrawide=ultrawide_request.load();
 std::unique_ptr<uint8_t,decltype(&free)> early(ultrawide||pending_source?nullptr:(uint8_t*)malloc(early_size),free);
 if(!ultrawide&&!pending_source&&!early){original_destroy(h);return;}
 if(feature4&&!hdrsr){
  if(!ultrawide&&!read_full_sdr(node,early.get())){original_destroy(h);return;}
  note_fusion(p,4,capture_name);
 }else if(!ultrawide&&!pending_source){
  int fd=(int)u32(node,0x40);struct stat st{};
  if(u32(node,0x28)!=35||u32(node,0x44)!=1||fd<3||fstat(fd,&st)||st.st_size!=(off_t)early_size){
   original_destroy(h);return;
  }
  dma_buf_sync sync{DMA_BUF_SYNC_START|DMA_BUF_SYNC_READ};
  if(ioctl(fd,DMA_BUF_IOCTL_SYNC,&sync)){original_destroy(h);return;}
  void*area=mmap(nullptr,early_size,PROT_READ,MAP_SHARED,fd,0);
  if(area!=MAP_FAILED){memcpy(early.get(),area,early_size);munmap(area,early_size);}
  sync.flags=DMA_BUF_SYNC_END|DMA_BUF_SYNC_READ;ioctl(fd,DMA_BUF_IOCTL_SYNC,&sync);
  if(area==MAP_FAILED){original_destroy(h);return;}
 }
 void*window=dlopen("libnativewindow.so",RTLD_NOW|RTLD_LOCAL);
 auto alloc=window?(decltype(&AHardwareBuffer_allocate))dlsym(window,"AHardwareBuffer_allocate"):nullptr;
 auto release=window?(decltype(&AHardwareBuffer_release))dlsym(window,"AHardwareBuffer_release"):nullptr;
 auto describe=window?(decltype(&AHardwareBuffer_describe))dlsym(window,"AHardwareBuffer_describe"):nullptr;
 auto lock=window?(decltype(&AHardwareBuffer_lockPlanes))dlsym(window,"AHardwareBuffer_lockPlanes"):nullptr;
 auto unlock=window?(decltype(&AHardwareBuffer_unlock))dlsym(window,"AHardwareBuffer_unlock"):nullptr;
 auto handle=window?(const int*(*)(AHardwareBuffer*))dlsym(window,"AHardwareBuffer_getNativeHandle"):nullptr;
 AHardwareBuffer_Desc desc{};desc.width=width;desc.height=height;desc.layers=1;desc.format=54;desc.usage=0x20033;
 AHardwareBuffer*buffer=nullptr;void*copy=nullptr;
 if(!alloc||!release||!describe||!lock||!unlock||!handle){LOG("image AHB symbols missing");goto finish;}
 {
  int ar=alloc(&desc,&buffer);if(ar||!buffer){LOG("image allocate failed rc=%d",ar);goto finish;}
  describe(buffer,&desc);const int*nh=handle(buffer);
  if(!nh||nh[0]!=12||nh[1]<1||nh[1]>4||nh[3]<3){LOG("image AHB handle rejected");goto finish;}
  copy=malloc(size);if(!copy)goto finish;memcpy(copy,md,size);
  uint8_t params[0x40],out_node[0x60]={0};memcpy(params,p,sizeof(params));
  if(hdrsr)hdrsr->apply(params);
  void*root=out_node;void*end=params+0x20;uintptr_t one=1;
  memcpy(params+0x18,&root,8);memcpy(params+0x20,&root,8);memcpy(params+0x28,&one,8);memcpy(params+0x30,&copy,8);
  memcpy(out_node+0x10,&end,8);out_node[0x18]=1;memcpy(out_node+0x20,(uint8_t*)node+0x20,0x40);
  uint32_t format=54,type=1;void*null_handle=nullptr;
  memcpy(out_node+0x2c,&width,4);memcpy(out_node+0x30,&height,4);memcpy(out_node+0x28,&format,4);memcpy(out_node+0x38,&null_handle,8);memcpy(out_node+0x40,nh+3,4);memcpy(out_node+0x44,&type,4);
  pair_tmc_ready.store(false);pair_gamma_ready.store(false);pair_gamma_channels.store(0);pair_drc.store(0);pair_lux.store(0);
  mapper_phase.store(3);uint32_t rc=original_process(h,params);mapper_phase.store(0);
  if(rc){LOG("P010 conversion failed %s rc=%u",capture_name,rc);goto finish;}
  if(!pair_tmc_ready.load()||!pair_gamma_ready.load()||pair_gamma_channels.load()!=7){LOG("P010 tuning unavailable %s TMC=%d gamma_channels=%u",capture_name,(int)pair_tmc_ready.load(),pair_gamma_channels.load());goto finish;}
  ClassicRawWitness witness{};int64_t first=0;
  if(!read_witness(params,feature4?4:5,true,witness,first,snsc_main||ordinary_node)){
   LOG("RAW witness unavailable %s frame=%u",capture_name,u32(p,0x38));
   goto finish;
  }
  if(u32(out_node,0x40)!=(uint32_t)nh[3]){LOG("P010 output handle changed %s",capture_name);goto finish;}
  AHardwareBuffer_Planes planes{};int lr=lock(buffer,AHARDWAREBUFFER_USAGE_CPU_READ_OFTEN,-1,nullptr,&planes);
  if(lr){LOG("P010 lock failed %s rc=%d",capture_name,lr);goto finish;}
  bool layout=planes.planeCount==3;
  for(unsigned k=0;k<planes.planeCount&&k<3;k++)layout&=planes.planes[k].data&&planes.planes[k].pixelStride==(k?4U:2U)&&planes.planes[k].rowStride>=width*2;
  if(layout&&(uintptr_t)planes.planes[2].data==(uintptr_t)planes.planes[1].data+2){
   if(pending_source)classic_supply_p010(pending_source,capture_name,&witness,&planes);
   else classic_submit_pair(capture_name,&witness,&planes,early.get(),height,feature4&&ultrawide);
  }else LOG("P010 layout mismatch %s",capture_name);
  unlock(buffer,nullptr);
 }
finish:
 original_destroy(h);if(copy)free(copy);if(buffer&&release)release(buffer);if(window)dlclose(window);
}
static uint32_t classic_tag;
static void setup_tags(){
 void*lib=dlopen("/odm/lib64/libcom.xiaomi.metadatautils.so",RTLD_NOW|RTLD_NOLOAD);
 auto get=lib?(int(*)(const char*,uint32_t*))dlsym(lib,"_ZN10MiMetadata14getTagFromNameEPKcPj"):nullptr;
 if(!get||get("com.xiaomi.sessionparams.stylizationType",&classic_tag))LOG("style tag unavailable");
 if(get){
  get("org.quic.camera2.statsconfigs.AECFrameControl",&aec_tag);
  get("com.qti.sensorbps.gain",&sensor_gain_tag);
  get("xiaomi.snapshot.imageName",&shot_name_tag);
  get("com.xiaomi.ultraHDR.linearFrame",&linear_frame_tag);
  get("xiaomi.hdr.sr.enabled",&hdrsr_tag);
  get("com.qti.chi.multicamerainfo.MultiCameraIds",&camera_ids_tag);
  get("xiaomi.nightmotioncapture.mode",&night_motion_tag);
  get("com.xiaomi.mivi2.renderType",&render_tag);
  get("xiaomi.app.module",&app_module_tag);
  get("com.xiaomi.liveshot.enabled",&live_tag);
 }
}
static bool is_classic(void*p){
#ifdef AURORA_USE_LSP_SCOPE
 if(!classic_scope_active())return false;
#endif
 void*md=ptr(p,0x30);
 if(!classic_tag||!md)return false;
 uint32_t size=u32(md,0),n=u32(md,12),cap=u32(md,16),start=u32(md,20),ds=u32(md,32);
 if(size<48||size>2*1024*1024||u32(md,4)!=1||n>cap||cap>16384||start<48||start+(uint64_t)cap*16>ds||ds>size)return false;
 bool classic=false,requires_jpeg=false;
 for(uint32_t i=0;i<n;i++){
  const uint8_t*e=(const uint8_t*)md+start+i*16;
  const uint32_t tag=u32(e,0);
  if(tag==classic_tag){
   if(e[12]!=0||u32(e,4)!=1||e[8]!=1)return false;
   classic=true;
  }else if(tag&&(tag==render_tag||tag==live_tag||tag==app_module_tag)){
   if(u32(e,4)!=1||(e[12]!=0&&e[12]!=1))continue;
   const uint32_t value=e[12]==0?e[8]:u32(e,8);
   if(value!=(tag==app_module_tag?163U:0U))requires_jpeg=true;
  }
 }
 if(!classic||!requires_jpeg)return classic;
 char name[80]{};
 return snapshot_name(md,name)&&classic_jpeg_request(name,strlen(name));
}
static bool feature4_source_eligible(void*p){
 if(!p||!linear_frame_tag||u32(p,0x28)!=1)return false;
 void*out=ptr(p,0x18);
 if(!out||u32(out,0x28)!=35||u32(out,0x2c)!=4096||
    (u32(out,0x30)!=3072&&u32(out,0x30)!=2304))return false;
 void*md=ptr(p,0x30);if(!md)return false;
 uint32_t size=u32(md,0),n=u32(md,12),cap=u32(md,16),start=u32(md,20),dn=u32(md,24),dc=u32(md,28),ds=u32(md,32);
 if(size<48||size>2*1024*1024||u32(md,4)!=1||n>cap||cap>16384||start<48||start+(uint64_t)cap*16>ds||dn>dc||ds+(uint64_t)dc>size)return false;
 // Do not run the new HDR producer on the original dedicated linearFrame
 // gainmap RAW branch. Its tuning/exposure contract is a different input.
 for(uint32_t i=0;i<n;i++){
  const uint8_t*e=(const uint8_t*)md+start+i*16;
  if(u32(e,0)==linear_frame_tag){
   if(e[12]!=0||u32(e,4)!=1||e[8]!=0)return false;
  }
 }
 return true;
}
static bool ultrawide_source(void* h,void* p){
 auto* md=(const uint8_t*)ptr(p,0x30);
 // MultiCameraIds identifies the physical camera behind this RAW input.
 auto* input=single_input(p);
 const auto* ids=input?metadata_field(ptr(input,0x28),camera_ids_tag,0,24):nullptr;
 if(!ids)ids=metadata_field(md,camera_ids_tag,0,24);
 if(ids&&u32(ids,12)==u32(shadow_creation,8)){
  const uint32_t role=u32(ids,16);
  if(role>=1&&role<=4)return role==1;
 }
 // Only the legacy Bayer route used the zoom fallback before roles were available.
 if(u32(h,0x58)!=5)return false;
 // is_classic already validated the metadata entries for this request.
 for(uint32_t i=0;i<u32(md,12);i++){
  const auto* e=md+u32(md,20)+i*16;
  if(u32(e,0)!=ACAMERA_CONTROL_ZOOM_RATIO||e[12]!=2||u32(e,4)!=1)continue;
  float zoom;memcpy(&zoom,e+8,sizeof(zoom));
  return zoom>0.f&&zoom<.8f;
 }
 return false;
}
static bool capture_uses_hdrsr(void* p){
 const auto* enabled=metadata_field(ptr(p,0x30),hdrsr_tag,0,1);
 return enabled&&*enabled==1;
}
extern "C" __attribute__((visibility("default"))) void classic_tele75_scope(bool active){ordinary_node=active;}
static bool gainmap_raw_source(void* p){
 void* input=single_input(p);
 void* out=input?ptr(p,0x18):nullptr;
 if(!out||u32(input,0)!=32||u32(input,4)!=4096||(u32(input,8)!=3072&&u32(input,8)!=2304)||u32(input,0x1c)!=1||
    u32(out,0x28)!=35||u32(out,0x2c)!=2048||(u32(out,0x30)!=1536&&u32(out,0x30)!=1152))return false;
 const auto* tag=metadata_field(ptr(input,0x28),linear_frame_tag,0,1);
 return tag&&*tag==1;
}
static void submit_hdrsr_sdr(void* p){
 const void* input=single_input(p);
 if(!input||u32(input,0)!=54)return;
 void* metadata=ptr(p,0x30);
 char name[80]{};
 int64_t timestamp=0;
 void* output=ptr(p,0x18);
 if(!output||!snapshot_name(metadata,name)||!witness_timestamp(metadata,&timestamp))return;
 if(u32(output,0x44)!=1){
  LOG("HDR full SDR completed=%d %s",read_full_sdr(output,nullptr,name,timestamp,u32(p,0x38)),name);
  return;
 }
 // The SAT graph specifies linear NV12 for YuvReprocessInstance0 port 0.
 const unsigned width=u32(output,0x2c),height=u32(output,0x30);
 if(u32(output,0x28)!=35||width!=4096||(height!=3072&&height!=2304))return;
 const size_t y_bytes=(size_t)width*height,bytes=y_bytes*3/2;
 int fd=(int)u32(output,0x40);
 struct stat st{};
 if(fd<3||fstat(fd,&st)||st.st_size!=(off_t)bytes){
  LOG("HDR full SDR fd layout %ux%u bytes=%lld expected=%zu",width,height,(long long)st.st_size,bytes);
  return;
 }
 dma_buf_sync sync{DMA_BUF_SYNC_START|DMA_BUF_SYNC_READ};
 if(ioctl(fd,DMA_BUF_IOCTL_SYNC,&sync))return;
 void* mem=mmap(nullptr,bytes,PROT_READ,MAP_SHARED,fd,0);
 if(mem!=MAP_FAILED){
  auto* uv=(uint8_t*)mem+y_bytes;
  AHardwareBuffer_Planes planes{};
  planes.planeCount=3;
  planes.planes[0]={mem,1,width};
  // pack_half_sdr takes the camera's Y,V,U plane order and emits NV12.
  planes.planes[1]={uv+1,2,width};
  planes.planes[2]={uv,2,width};
  classic_submit_hdrsr_sdr(name,timestamp,u32(p,0x38),&planes,height/2);
  munmap(mem,bytes);
 }
 sync.flags=DMA_BUF_SYNC_END|DMA_BUF_SYNC_READ;
 ioctl(fd,DMA_BUF_IOCTL_SYNC,&sync);
}
// The full-size SNSC Bayer node retains the selected RAW's exposure. The
// auxiliary node carries gain-map-specific exposure for the stock pipeline.
static const uint8_t* snsc_rear_ids(void* p){
 const auto* enabled=metadata_field(ptr(p,0x30),night_motion_tag,1,1);
 if(!enabled||!u32(enabled,0))return nullptr;
 auto* in=single_input(p);
 const auto* ids=in?metadata_field(ptr(in,0x28),camera_ids_tag,0,24):nullptr;
 if(!ids||u32(ids,12)!=u32(p,0x3c))return nullptr;
 const unsigned role=u32(ids,16);
 return role>=1&&role<=4?ids:nullptr;
}
static unsigned rear_role(const void* metadata){
 const auto* ids=metadata_field(metadata,camera_ids_tag,0,24);
 const unsigned role=ids?u32(ids,16):0;
 return role>=1&&role<=4?role:0;
}
static uint32_t trace_process(void*h,void*p){
 const unsigned feature=h?u32(h,0x58):0;
 if(feature!=3&&feature!=4&&feature!=5&&feature!=9)return original_process(h,p);
 const bool active=p&&is_classic(p);
 const bool ordinary=active&&ordinary_node&&feature==4&&single_input(p)&&u32(single_input(p),0)==32;
 unsigned ordinary_role=0;
 if(ordinary){
  ordinary_role=rear_role(ptr(single_input(p),0x28));
  if(!ordinary_role)ordinary_role=rear_role(ptr(p,0x30));
  if(!ordinary_role){
   LOG("ordinary SR physical camera unavailable frame=%u",u32(p,0x38));
   return original_process(h,p);
  }
 }
 const bool hdrsr=ordinary||(active&&feature==4&&gainmap_raw_source(p)&&capture_uses_hdrsr(p));
 const auto* snsc_ids=active&&feature==5?snsc_rear_ids(p):nullptr;
 const bool snsc_main=snsc_ids&&u32(ptr(p,0x18),0x2c)==4096;
 bool own=active&&((feature==5&&(!snsc_ids||snsc_main))||
                  (feature==4&&(hdrsr||feature4_source_eligible(p))))&&load_creation(h);
 bool locked=own&&!capture_busy.test_and_set();
 HdrsrInput tele_input;
 HdrsrInput* shadow_input=nullptr;
 void* pending_source=nullptr;
 if(own&&!locked){LOG("per-request busy: original only");return original_process(h,p);}
 if(locked){
  shadow_source.store(h);
  gamma_saved=0;bps_applied=0;normal_bps_object=nullptr;
  capture_name[0]=0;
  const unsigned snsc_role=snsc_ids?u32(snsc_ids,16):0;
  // The current CHI camera in MultiCameraIds is the BPS node suffix.
  capture_bps_camera.store(snsc_ids&&snsc_role!=2?static_cast<long>(u32(snsc_ids,0)):-1);
  capture_bps_prefix.store(feature==4?"IdealRaw2YUV_BPS0_cam":"ZSLSnapshotYUVHAL_BPS0_cam");
  // Use the physical input's calibration for this ordinary SR conversion.
  const unsigned role=ordinary?ordinary_role:snsc_role;
  ultrawide_request.store(role?role==1:(!hdrsr&&ultrawide_source(h,p)));
  tele_tuning_request.store((hdrsr&&!ordinary)||role>=3);
  classic_request.store(true);
  if(snapshot_name(ptr(p,0x30),capture_name)){
   if(hdrsr){
    int64_t timestamp=0;
    if(witness_timestamp(ptr(p,0x30),&timestamp)&&tele_input.prepare(p,ordinary)){
     ClassicRawWitness selected{};uint32_t w=0,h=0;shadow_size(ptr(p,0x18),false,w,h);
     auto* in=single_input(p);int fd=(int)u32(in,0x18);struct stat raw_stat{};int64_t raw_time=0;
     bool verified=true;
     if(ordinary){
      const unsigned kind=u32(in,0x1c);
      bool have_time=witness_timestamp(ptr(in,0x28),&raw_time);
      bool have_fd=fd>=3&&!fstat(fd,&raw_stat)&&raw_stat.st_size>0;
      verified=(kind==1||(kind==0&&ptr(in,0x10)))&&have_fd&&have_time;
     }
     if(ordinary&&verified)selected={(uint64_t)raw_stat.st_dev,(uint64_t)raw_stat.st_ino,
       (uint64_t)raw_stat.st_size,raw_time,u32(p,0x38)};
     if(verified)pending_source=classic_begin_p010(capture_name,timestamp,u32(p,0x38),h,ordinary?&selected:nullptr);
    }
    if(pending_source)shadow_input=&tele_input;
    else capture_name[0]=0;
   }else if(!snsc_main)shadow_capability(h,p,nullptr);
  }else capture_name[0]=0;
  mapper_phase.store(4);
 }
 uint32_t r=original_process(h,p);
 if(feature==9&&active&&!r){
  char name[80]{};
  if(snapshot_name(ptr(p,0x30),name))note_fusion(p,9,name);
 }
 if(feature==3&&active&&!r){
  if(capture_uses_hdrsr(p))submit_hdrsr_sdr(p);
 }
 if(locked)mapper_phase.store(0);
 if(locked){
  if(r==0&&capture_name[0]){
   if(snsc_main){
    ClassicRawWitness selected{};int64_t shutter=0;
    if(read_witness(p,5,false,selected,shutter,true)){
     const int height=u32(ptr(p,0x18),0x30)/2;
     pending_source=classic_begin_p010(capture_name,shutter,selected.frame,height,&selected,ultrawide_request.load());
     if(pending_source)shadow_capability(h,p,nullptr,true);
    }else LOG("SNSC main RAW unavailable %s",capture_name);
   }else if(shadow_input)shadow_capability(h,p,shadow_input);
   shadow_image(h,p,shadow_input,pending_source,snsc_main);
  }
  else {void*shadow=image_shadow.exchange(nullptr);if(shadow)original_destroy(shadow);}
  if(pending_source)classic_end_p010(pending_source);
  classic_request.store(false);
  ultrawide_request.store(false);
  tele_tuning_request.store(false);
  capture_name[0]=0;capture_busy.clear();
 }
 return r;
}
static bool attach_source(){
 void*h=dlopen("/odm/lib64/camera/plugins/com.xiaomi.plugin.offlinepostproc.so",RTLD_NOW|RTLD_LOCAL);
 if(!h){LOG("original load failed: %s",dlerror());return 0;}
 void*instance=dlsym(h,"_ZN14ChiPostProcLib9mInstanceE");
 // ELF symbol is a 56-byte static ChiPostProcLib object, not an object pointer.
 if(instance){
  original_create=(Create)ptr(instance,8);original_pre=(Process)ptr(instance,0x10);original_process=(Process)ptr(instance,0x18);
  void* client=dlopen("/odm/lib64/libofflinefeatureintf.so",RTLD_NOW|RTLD_NOLOAD);
  if(!client){LOG("offline photo client unavailable: %s",dlerror());return false;}
  original_destroy=(Destroy)dlsym(client,"CameraPostProc_Destroy");
  const bool valid=original_destroy&&original_create&&original_pre&&original_process&&
    original_create==(Create)dlsym(client,"CameraPostProc_Create")&&
    original_pre==(Process)dlsym(client,"CameraPostProc_PreProcess")&&
    original_process==(Process)dlsym(client,"CameraPostProc_Process");
  dlclose(client);
  if(valid){void*cre=(void*)trace_create;void*pro=(void*)trace_process;memcpy((char*)instance+8,&cre,8);memcpy((char*)instance+0x18,&pro,8);}
  else {LOG("photo source entry identity mismatch");return false;}
 }else {LOG("photo source singleton unavailable");return false;}
 setup_tags();
 install_hdr_trace();
 return true;
}
extern "C" __attribute__((visibility("default"))) bool classic_attach_photo_source(){
 // The camera registers its official plugin. Our style node needs its capture callbacks once.
 static const bool attached=attach_source();
 return attached;
}
