#pragma once
#include <algorithm>
#include <cmath>
#include <cstdint>
#include <cstddef>
#include <vector>
#include "ultra_optics.h"
inline float clip(float a){return std::min(1.f,std::max(0.f,a));}
inline float inv_hlg(float x){return x<=.5f?x*x/3.f:(expf((x-.55991073f)/.17883277f)+.28466892f)/12.f;}
inline float enc_hlg(float x){return x<=1.f/12?sqrtf(3*std::max(0.f,x)):.17883277f*logf(12*x-.28466892f)+.55991073f;}
static constexpr int W=2048,H=1536;
static constexpr size_t pixels=(size_t)W*H;
static constexpr float donor_max_gain=1000.f/203.f;

template<bool corrected,class Geometry=ultra_optics::Grid>
static inline std::vector<uint16_t> adapt_hdr(const uint16_t* raw,int height,const Geometry* grid=nullptr){
 static constexpr float M[9]={.822444499f,.177556708f,1.99638853e-05f,
  .0331982002f,.966794252f,-2.01286621e-05f,.0170792956f,.0723830163f,.910519719f};
 const size_t luma_size=(size_t)W*height;
 std::vector<uint16_t> adapted(luma_size*3/2);
 for(int y=0;y<height;y+=2)for(int x=0;x<W;x+=2){size_t a=luma_size+(size_t)(y/2)*W+x;
  float cb=raw[a]>>6,cr=raw[a+1]>>6;
  if constexpr(corrected){
   auto offset=grid->offset(x+.5f,y+.5f);
   offset.x*=.5f;offset.y*=.5f;
   cb=ultra_optics::sample<2>(raw+luma_size,W/2,height/2,x/2,y/2,offset);
   cr=ultra_optics::sample<2>(raw+luma_size+1,W/2,height/2,x/2,y/2,offset);
  }
  float u=(cb-512.f)/1023.f,v=(cr-512.f)/1023.f,us=0,vs=0;
  for(int dy=0;dy<2;dy++)for(int dx=0;dx<2;dx++){
   size_t n=(size_t)(y+dy)*W+x+dx;float code=raw[n]>>6;
   if constexpr(corrected)
    code=ultra_optics::sample<1>(raw,W,height,x+dx,y+dy,grid->offset(x+dx,y+dy));
   float Y=code/1023.f;
   float source[3]={inv_hlg(clip(Y+1.402f*v)),inv_hlg(clip(Y-.344136f*u-.714136f*v)),inv_hlg(clip(Y+1.772f*u))};
   float linear[3]{},e[3]{};for(unsigned c=0;c<3;c++){for(unsigned k=0;k<3;k++)linear[c]+=M[c*3+k]*source[k];linear[c]=clip(linear[c]);e[c]=enc_hlg(linear[c]);}
   float yy=.299f*e[0]+.587f*e[1]+.114f*e[2];adapted[n]=(uint16_t)lrintf(clip(yy)*1023)<<6;us+=(e[2]-yy)/1.772f+.5f;vs+=(e[0]-yy)/1.402f+.5f;

  }
  adapted[a]=(uint16_t)lrintf(clip(us*.25f)*1023)<<6;adapted[a+1]=(uint16_t)lrintf(clip(vs*.25f)*1023)<<6;
 }
 return adapted;
}

static inline bool portrait(unsigned rotation){return rotation==90||rotation==270;}
static inline void source_point(float&x,float&y,unsigned r,int height=H){
 float u=x,v=y;
 switch(r){
  case 90:x=v;y=height-1-u;break;
  case 180:x=W-1-u;y=height-1-v;break;
  case 270:x=W-1-v;y=u;break;
 }
}
