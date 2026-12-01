#pragma once
#include <algorithm>
#include <cmath>
#include <vector>

struct FaceGrid {
    int columns=0,rows=0;
    float edge[2]{},scale[2]{};
    std::vector<float> displacement;
    // Main RGB draw uses an RG32F, linearly sampled, mirrored-repeat texture.
    // The texture coordinates below stay in [0,1]. At either end mirroring
    // duplicates the boundary texel for the half-texel interpolation footprint.
    void middle(float& x,float& y,int width,int height) const {
        const float u=(x+.5f)*edge[0]/width,v=(y+.5f)*edge[1]/height;
        const float gx=std::clamp(u*columns-.5f,0.f,float(columns-1));
        const float gy=std::clamp(v*rows-.5f,0.f,float(rows-1));
        const int ix=int(gx),iy=int(gy),next_x=std::min(ix+1,columns-1);
        const int next_y=std::min(iy+1,rows-1);
        const float fx=gx-ix,fy=gy-iy;
        const auto* a=displacement.data()+iy*columns*2;
        const auto* b=displacement.data()+next_y*columns*2;
        auto value=[&](int c) {
            const float top=a[ix*2+c]+fx*(a[next_x*2+c]-a[ix*2+c]);
            const float bottom=b[ix*2+c]+fx*(b[next_x*2+c]-b[ix*2+c]);
            return top+fy*(bottom-top);
        };
        // The stock bicubic RGB shader addresses integer texels at size * uv.
        // Transform their full-size centres to our half-size P010 lattice.
        x=std::clamp((u+value(0)*scale[0])*width-.25f,0.f,float(width-1));
        y=std::clamp((v+value(1)*scale[1])*height-.25f,0.f,float(height-1));
    }
};
