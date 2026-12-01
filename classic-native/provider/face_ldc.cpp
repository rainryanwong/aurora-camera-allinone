#include "mia14_minimal_layout.h"
#include "shot.h"
#include "face_grid.h"
#include <GLES3/gl3.h>
#include <android/log.h>
#include <cstring>
#include <dlfcn.h>
#include <memory>
#include <mutex>
#include <new>
using namespace aurora_mia14;
#define API __attribute__((visibility("default")))
#define FAIL(...) __android_log_print(ANDROID_LOG_WARN,"AuroraLdc",__VA_ARGS__)

// This adapter is linked only by the private copy of the still-photo LDC SDK.
struct Observation {
    const float* upload=nullptr;
    GLuint texture=0;
    int columns=0,rows=0;
    FaceGrid result;
};
static thread_local Observation* current;

extern "C" API void auTexImage2D(GLenum target,GLint level,GLint internal,GLsizei w,GLsizei h,
                                  GLint border,GLenum format,GLenum type,const void* data) {
    glTexImage2D(target,level,internal,w,h,border,format,type,data);
    if(!current||!data||target!=GL_TEXTURE_2D||internal!=GL_RG32F||format!=GL_RG||type!=GL_FLOAT||level!=0)return;
    GLint texture;
    glGetIntegerv(GL_TEXTURE_BINDING_2D,&texture);
    current->texture=texture;
    current->columns=w;
    current->rows=h;
    // The SDK owns this cv::Mat until both its synchronous draws finish.
    current->upload=static_cast<const float*>(data);
}
extern "C" API void auDrawArrays(GLenum mode,GLint first,GLsizei count) {
    glDrawArrays(mode,first,count);
    if(!current||!current->upload||mode!=GL_TRIANGLE_STRIP||count!=4)return;
    GLint program;
    glGetIntegerv(GL_CURRENT_PROGRAM,&program);
    // Only the main RGB-to-YUV shader has both the map and yuv_format uniforms.
    const GLint map=glGetUniformLocation(program,"map");
    if(map<0||glGetUniformLocation(program,"yuv_format")<0)return;
    GLint active,unit,texture;
    glGetIntegerv(GL_ACTIVE_TEXTURE,&active);
    glGetUniformiv(program,map,&unit);
    glActiveTexture(GL_TEXTURE0+unit);
    glGetIntegerv(GL_TEXTURE_BINDING_2D,&texture);
    glActiveTexture(active);
    if(GLuint(texture)!=current->texture)return;
    const GLint edge=glGetUniformLocation(program,"edge"),scale=glGetUniformLocation(program,"scale");
    if(edge<0||scale<0)return;
    auto& grid=current->result;
    grid.columns=current->columns;
    grid.rows=current->rows;
    glGetUniformfv(program,edge,grid.edge);
    glGetUniformfv(program,scale,grid.scale);
    try {
        grid.displacement.assign(current->upload,current->upload+size_t(grid.columns)*grid.rows*2);
    } catch(const std::bad_alloc&) {
        FAIL("face grid allocation failed");
    }
    current->upload=nullptr;
}

using Process=int(*)(void*,const RequestPrefix*);
static Process stock_process;
static MetadataEntry(*find_name)(const void*,const char*);
static MetadataEntry(*find_tag)(const void*,uint32_t);
static int process(void* self,const RequestPrefix* request) {
    if(!request||!request->inputs.begin_node)return stock_process(self,request);
    auto* port=static_cast<const MapNodePrefix*>(request->inputs.begin_node);
    uint32_t number;
    memcpy(&number,port->tree_and_key+0x20,sizeof(number));
    if(number!=0||!port->begin||!port->begin->metadata)return stock_process(self,request);
    auto* md=port->begin->metadata;
    auto name_entry=find_name(md,"xiaomi.snapshot.imageName");
    auto time_entry=find_tag(md,0xe0010);
    char name[80]{};
    if(name_entry.type!=0||!name_entry.data||!name_entry.count||name_entry.count>=sizeof(name)||
       time_entry.type!=3||!time_entry.data||time_entry.count!=1)return stock_process(self,request);
    memcpy(name,name_entry.data,name_entry.count);
    int64_t first;
    memcpy(&first,time_entry.data,sizeof(first));
    if(!classic_wants_face_grid(name,first))return stock_process(self,request);
    Observation shot;
    struct Scope {
        Observation* before;
        explicit Scope(Observation* observation):before(current){current=observation;}
        ~Scope(){current=before;}
    } scope(&shot);
    const int rc=stock_process(self,request);
    if(rc==0&&!shot.result.displacement.empty())classic_accept_face_grid(name,first,&shot.result);
    return rc;
}

static void* (*stock_create)(void*);
static void* provider_table[8];
static void* plugin_table[17];
static std::once_flag methods;
static void* create(void* provider) {
    void* object=stock_create(provider);
    if(!object)return nullptr;
    auto table=*static_cast<void***>(object);
    if(table[2]!=reinterpret_cast<void*>(stock_process))return object;
    std::call_once(methods,[table]{
        memcpy(plugin_table,table-2,sizeof(plugin_table));
        plugin_table[4]=reinterpret_cast<void*>(process);
    });
    *static_cast<void***>(object)=plugin_table+2;
    return object;
}
extern "C" API int connect(void* manager) {
    auto sdk=dlopen("/odm/lib64/camera/plugins/.aurora-native/.aurora-face-sdk.bin",RTLD_NOW|RTLD_LOCAL);
    auto stock=sdk?dlopen("/odm/lib64/camera/plugins/.aurora-native/.aurora-face-ldc.bin",RTLD_NOW|RTLD_LOCAL):nullptr;
    if(!stock){FAIL("private snapshot LDC unavailable: %s",dlerror());}
    auto m=dlopen("libcom.xiaomi.metadatautils.so",RTLD_NOW|RTLD_LOCAL);
    auto u=dlopen("libcom.xiaomi.pluginutils.so",RTLD_NOW|RTLD_LOCAL);
    find_name=m?reinterpret_cast<decltype(find_name)>(dlsym(m,"_ZNK10MiMetadata4findEPKc")):nullptr;
    find_tag=m?reinterpret_cast<decltype(find_tag)>(dlsym(m,"_ZNK10MiMetadata4findEj")):nullptr;
    auto add=u?reinterpret_cast<int(*)(void*,void*)>(dlsym(u,"_ZN7mialgo215ProviderManager3addEPNS_8ProviderE")):nullptr;
    auto table=stock?static_cast<void**>(dlsym(stock,"_ZTVN7mialgo217LDCPluginProviderE")):nullptr;
    stock_process=stock?reinterpret_cast<Process>(dlsym(stock,"_ZN7mialgo29LDCPlugin14processRequestEP18ProcessRequestInfo")):nullptr;
    if(!manager||!add||!table||!stock_process||!find_name||!find_tag) {
        // The ordinary, untouched plugin remains available if the optional face adapter cannot load.
        auto original=dlopen("/odm/lib64/camera/plugins/.aurora-native/.aurora-original-ldc.bin",RTLD_NOW|RTLD_LOCAL);
        auto forward=original?reinterpret_cast<int(*)(void*)>(dlsym(original,"connect")):nullptr;
        FAIL("using stock snapshot LDC");
        return forward?forward(manager):0;
    }
    memcpy(provider_table,table,sizeof(provider_table));
    stock_create=reinterpret_cast<decltype(stock_create)>(provider_table[6]);
    provider_table[6]=reinterpret_cast<void*>(create);
    auto object=new(std::nothrow) void**(provider_table+2);
    if(!object)return 0;
    int rc=add(manager,object);
    if(!rc)delete object;
    return rc;
}
