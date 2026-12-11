#pragma once
#include "codec.h"
#include <algorithm>
#include <cstring>
#include <stdexcept>

namespace classic_jpeg {
struct Dimensions {unsigned width, height;};
inline Dimensions dimensions(const uint8_t* data,size_t size) {
    if(size<2||data[0]!=0xff||data[1]!=0xd8)throw std::runtime_error("invalid primary JPEG");
    for(size_t p=2;p<size;){
        if(data[p++]!=0xff)break;
        while(p<size&&data[p]==0xff)++p;
        if(p==size)break;
        const unsigned tag=data[p++];
        if(tag==0xda||tag==0xd9)break;
        if(tag==1||(tag>=0xd0&&tag<=0xd7))continue;
        if(size-p<2)break;
        const size_t length=(unsigned(data[p])<<8)|data[p+1];
        if(length<2||length>size-p)break;
        if(tag>=0xc0&&tag<=0xcf&&tag!=0xc4&&tag!=0xc8&&tag!=0xcc){
            if(length<8)break;
            return {(unsigned(data[p+5])<<8)|data[p+6],(unsigned(data[p+3])<<8)|data[p+4]};
        }
        p+=length;
    }
    throw std::runtime_error("primary JPEG dimensions unavailable");
}
// Borrowed JPEG bytes; parsing a hardware buffer does not require copying the main image.
struct JpegView {
    const uint8_t* bytes;
    size_t length;
    JpegView(const uint8_t* data,size_t size):bytes(data),length(size){}
    JpegView(const Bytes& image):JpegView(image.data(),image.size()){}
    const uint8_t* data()const{return bytes;}
    size_t size()const{return length;}
    uint8_t operator[](size_t i)const{return bytes[i];}
};
struct Header {
    size_t firstMetadata=0,mpf=0;
    std::vector<std::pair<size_t,size_t>> icc;
};
inline Header header(JpegView jpeg) {
    Header result;
    for(size_t p=2;p+4<=jpeg.size()&&jpeg[p]==255;){
        unsigned tag=jpeg[p+1];
        if(tag==0xda||tag==0xd9) break;
        size_t length=(size_t)jpeg[p+2]*256+jpeg[p+3];
        if(length<2||p+2+length>jpeg.size()) throw std::runtime_error("JPEG marker length");
        const uint8_t* value=jpeg.data()+p+4;
        if(tag==0xe2&&length>=14&&!memcmp(value,"ICC_PROFILE\0",12)) result.icc.emplace_back(p,p+2+length);
        if(tag==0xe2&&length>=6&&!memcmp(value,"MPF\0",4)){
            result.mpf=p;
            if(!result.firstMetadata)result.firstMetadata=p;
        }
        if(tag==0xe1&&length>=28&&!memcmp(value,"http://ns.adobe.com/xap/1.0/",26)&&!result.firstMetadata)
            result.firstMetadata=p;
        p+=2+length;
    }
    return result;
}
struct MpfOffsets {
    size_t tiff,secondaryField;
    bool little;
    uint32_t read32(JpegView jpeg,size_t p)const{
        uint32_t result=0;
        for(unsigned i=0;i<4;i++) result|=(uint32_t)jpeg[p+i]<<(little?8*i:8*(3-i));
        return result;
    }
    void write32(Bytes& jpeg,size_t p,uint32_t value)const{
        for(unsigned i=0;i<4;i++)jpeg[p+i]=(uint8_t)(value>>(little?8*i:8*(3-i)));
    }
};
inline MpfOffsets offsets(JpegView jpeg,size_t mpf){
    if(!mpf||mpf>jpeg.size()||jpeg.size()-mpf<4)throw std::runtime_error("missing MPF");
    size_t start=mpf+8,end=mpf+2+(size_t)jpeg[mpf+2]*256+jpeg[mpf+3];
    auto fail=[](){throw std::runtime_error("MPF image entries");};
    if(end>jpeg.size()||start+8>end)fail();
    MpfOffsets result{start,0,jpeg[start]=='I'&&jpeg[start+1]=='I'};
    if(!result.little&&(jpeg[start]!='M'||jpeg[start+1]!='M'))fail();
    auto read16=[&](size_t p)->unsigned{
        if(p+2>end)fail();
        return result.little?jpeg[p]+(jpeg[p+1]<<8):(jpeg[p]<<8)+jpeg[p+1];
    };
    if(read16(start+2)!=42)fail();
    size_t ifd=start+result.read32(jpeg,start+4);
    unsigned count=read16(ifd);
    for(unsigned i=0;i<count;i++){
        size_t p=ifd+2+12*i;
        if(p+12>end)fail();
        if(read16(p)==0xb002){
            size_t entries=start+result.read32(jpeg,p+8);
            if(result.read32(jpeg,p+4)!=32||entries+32>end)fail();
            result.secondaryField=entries+24;
            return result;
        }
    }
    fail();
    return {};
}
inline void camera_marker_order(Bytes& jpeg) {
    auto old=header(jpeg);
    if(!old.mpf) throw std::runtime_error("JPEG/R missing MPF");
    auto original=offsets(jpeg,old.mpf);
    size_t secondary=original.tiff+original.read32(jpeg,original.secondaryField);
    if(secondary+2>jpeg.size()||jpeg[secondary]!=255||jpeg[secondary+1]!=216)
        throw std::runtime_error("JPEG/R secondary offset");
    size_t dest=old.firstMetadata;
    for(auto [start,end]:old.icc){
        if(start<=dest)continue;
        std::rotate(jpeg.begin()+dest,jpeg.begin()+start,jpeg.begin()+end);
        dest+=end-start;
    }
    auto moved=offsets(jpeg,header(jpeg).mpf);
    moved.write32(jpeg,moved.secondaryField,(uint32_t)(secondary-moved.tiff));
}
}

