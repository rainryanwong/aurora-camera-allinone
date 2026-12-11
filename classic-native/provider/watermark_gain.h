#pragma once
#include "jpeg_order.h"
#include <string>
#include <string_view>

namespace classic_jpeg {
struct GainRange {
    size_t start, size;
};
inline GainRange gain_range(JpegView image) {
    const auto mpf=offsets(image,header(image).mpf);
    const auto primary=mpf.read32(image,mpf.secondaryField-20);
    const size_t start=mpf.tiff+mpf.read32(image,mpf.secondaryField);
    const size_t size=mpf.read32(image,mpf.secondaryField-4);
    // The stock Madrid frame ends at the gain JPEG. Other layouts can carry
    // extra images between the two, whose EOF-relative offsets would need rebasing.
    if(primary!=start||start<2||start>image.size()||size<4||size>image.size()-start||
       image[start-2]!=255||image[start-1]!=217||image[start]!=255||image[start+1]!=216||
       image[start+size-2]!=255||image[start+size-1]!=217)
        throw std::runtime_error("unsupported JPEG/R image layout");
    return {start,size};
}
struct GainLength {
    size_t marker, digits, count;
};
inline GainLength xmp_gain_length(const Bytes& image,size_t expected) {
    static constexpr char xmp[]="http://ns.adobe.com/xap/1.0/";
    const std::string length="Item:Length=\""+std::to_string(expected)+"\"";
    for(size_t p=2;p+4<=image.size()&&image[p]==255;){
        const auto tag=image[p+1];
        if(tag==0xda||tag==0xd9)break;
        const size_t n=size_t(image[p+2])*256+image[p+3];
        if(n<2||n>image.size()-p-2)break;
        if(tag==0xe1&&n>=2+sizeof(xmp)&&!memcmp(image.data()+p+4,xmp,sizeof(xmp))){
            const std::string_view xml(reinterpret_cast<const char*>(image.data()+p+4),n-2);
            const auto gain=xml.find("Item:Semantic=\"GainMap\"");
            if(gain!=xml.npos){
                const auto item=xml.rfind('<',gain),end=xml.find('>',gain);
                if(item!=xml.npos&&end!=xml.npos){
                    const auto pos=xml.substr(item,end-item).find(length);
                    if(pos!=xml.npos)return {p,p+4+item+pos+sizeof("Item:Length=\"")-1,length.size()-sizeof("Item:Length=\"")};
                }
            }
        }
        p+=2+n;
    }
    throw std::runtime_error("stock gain XMP length unavailable");
}
inline void replace_stock_gain(Bytes& stock,const Bytes& donor,size_t capacity) {
    const auto original=gain_range(stock);
    const auto length=xmp_gain_length(stock,original.size);
    const auto digits=std::to_string(donor.size());
    const ptrdiff_t delta=ptrdiff_t(digits.size())-ptrdiff_t(length.count);
    const size_t primary=original.start+delta;
    const size_t xmp_size=size_t(stock[length.marker+2])*256+stock[length.marker+3]+delta;
    if(xmp_size>65535||stock.size()-original.size+donor.size()+delta>capacity)
        throw std::runtime_error("stock JPEG/R output capacity");
    if(delta==0){
        std::copy(digits.begin(),digits.end(),stock.begin()+length.digits);
    }else{
        stock.erase(stock.begin()+length.digits,stock.begin()+length.digits+length.count);
        stock.insert(stock.begin()+length.digits,digits.begin(),digits.end());
    }
    stock[length.marker+2]=uint8_t(xmp_size>>8);
    stock[length.marker+3]=uint8_t(xmp_size);
    const auto mpf=offsets(stock,header(stock).mpf);
    mpf.write32(stock,mpf.secondaryField-20,primary);
    mpf.write32(stock,mpf.secondaryField-4,donor.size());
    mpf.write32(stock,mpf.secondaryField,primary-mpf.tiff);
    stock.erase(stock.begin()+primary,stock.begin()+primary+original.size);
    stock.insert(stock.begin()+primary,donor.begin(),donor.end());
}
}
