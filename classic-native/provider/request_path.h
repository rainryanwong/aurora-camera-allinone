#pragma once
#include <cstdio>
#include <cstring>
#include <cstdint>
#include <sys/stat.h>
#include <sys/statvfs.h>
#include <dirent.h>
#include <unistd.h>
static constexpr const char* request_root="/data/vendor/camera/aurora_classic_perf4/requests";
static bool capture_name_ok(const char*n){
 size_t z=strnlen(n,80);if(z<8||z>=80||strncmp(n,"IMG_",4))return false;
 for(size_t i=0;i<z;i++)if(!((n[i]>='0'&&n[i]<='9')||(n[i]>='A'&&n[i]<='Z')||(n[i]>='a'&&n[i]<='z')||n[i]=='_'||n[i]=='.'))return false;
 return strstr(n,"..") == nullptr;
}
[[maybe_unused]] static bool request_prefix(const char*n,char*out,size_t cap){
 if(!capture_name_ok(n))return false;
 char d[256];int z=snprintf(d,sizeof(d),"%s/%s",request_root,n);if(z<=0||(size_t)z>=sizeof(d))return false;
 if(access(d,F_OK)!=0){
  DIR*dir=opendir(request_root);if(!dir)return false;
  unsigned count=0;while(auto*e=readdir(dir))if(e->d_name[0]!='.')count++;closedir(dir);
  struct statvfs space{};
  if(count>=8||statvfs(request_root,&space)||(uint64_t)space.f_bavail*space.f_frsize<256ULL*1024*1024)return false;
 }
 if(mkdir(d,0770)&&access(d,F_OK))return false;
 z=snprintf(out,cap,"%s/",d);return z>0&&(size_t)z<cap;
}
