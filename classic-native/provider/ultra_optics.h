#pragma once
#include <algorithm>
#include <array>
#include <cmath>
#include <cstdint>
#include <memory>
#include <mutex>
#include <vector>
#include "shot.h"

namespace ultra_optics {
struct Point { float x, y; };
struct Camera { float fx, fy, cx, cy; };
// Xiaomi N1 UW factory profile used by WideLensUndistort, in its 4096 x 3072 calibration space.
constexpr float focal=1442.8571777f;
inline float radial(float r2) {
    return (1.f+r2*(-.0234682f+r2*(.0168798f+r2*.0253812f))) /
           (1.f+r2*(-.0236742f+r2*(.0152620f+r2*.0263505f)));
}
inline Point tangential(float x,float y,float r2) {
    constexpr float p1=.0001409f, p2=.0002923f;
    return {2*p1*x*y+p2*(r2+2*x*x), 2*p2*x*y+p1*(r2+2*y*y)};
}
inline Point undistort(float x0,float y0) {
    Point n{x0,y0};
    for(int i=0;i<5;i++) {
        const float r=n.x*n.x+n.y*n.y;
        const auto d=tangential(n.x,n.y,r);
        const float scale=radial(r);
        n={(x0-d.x)/scale,(y0-d.y)/scale};
    }
    return n;
}
inline Camera output_camera(const Camera& in,int width,int height) {
    // The factory uses the inscribed rectangle of its 9 x 9 calibration grid (alpha = 0).
    float left=-INFINITY,right=INFINITY,top=-INFINITY,bottom=INFINITY;
    for(int i=0;i<=8;i++) {
        const float t=float(i)/8;
        const float x=(t-in.cx)/in.fx,y=(t-in.cy)/in.fy;
        left=std::max(left,undistort(-in.cx/in.fx,y).x);
        right=std::min(right,undistort((1-in.cx)/in.fx,y).x);
        top=std::max(top,undistort(x,-in.cy/in.fy).y);
        bottom=std::min(bottom,undistort(x,(1-in.cy)/in.fy).y);
    }
    const float fx=(1.f-1.f/width)/(right-left),fy=(1.f-1.f/height)/(bottom-top);
    return {fx,fy,-left*fx,-top*fy};
}
class Grid {
    static constexpr int spacing=16;
    const int cols;
    std::vector<Point> offsets;
public:
    const UltraCrop crop;
    const int width,height;
    Grid(UltraCrop view,int w,int h):cols((w+spacing-1)/spacing+1),crop(view),width(w),height(h) {
        // The SDK recentres the calibrated principal point on the working crop.
        const Camera in{focal/view.width,focal/view.height,.5f,.5f};
        const Camera out=output_camera(in,view.width,view.height);
        const float radius2=.25f*(w*w+h*h);
        const int rows=(h+spacing-1)/spacing+1;
        offsets.reserve(cols*rows);
        for(int i=0;i<rows;i++)for(int j=0;j<cols;j++) {
            const float px=j*spacing+.5f,py=i*spacing+.5f;
            const float dx=px-w*.5f,dy=py-h*.5f;
            const float blend=std::clamp(((dx*dx+dy*dy)/radius2-.36f)/(.49f-.36f),0.f,1.f);
            const float u=px/w,v=py/h,x=(u-out.cx)/out.fx,y=(v-out.cy)/out.fy;
            const float r2=x*x+y*y,scale=radial(r2);
            const auto t=tangential(x,y,r2);
            offsets.push_back({(in.fx*(x*scale+t.x)+in.cx-u)*w*blend,
                               (in.fy*(y*scale+t.y)+in.cy-v)*h*blend});
        }
    }
    Point offset(float x,float y)const {
        const int i=int(y)/spacing,j=int(x)/spacing;
        const float fx=(x-j*spacing)/spacing,fy=(y-i*spacing)/spacing;
        const auto* a=offsets.data()+i*cols+j;
        const auto* b=a+cols;
        auto lerp=[](float v,float u,float f){return v+(u-v)*f;};
        return {lerp(lerp(a[0].x,a[1].x,fx),lerp(b[0].x,b[1].x,fx),fy),
                lerp(lerp(a[0].y,a[1].y,fx),lerp(b[0].y,b[1].y,fx),fy)};
    }
};
inline std::shared_ptr<const Grid> grid_for(const UltraCrop& view,int w,int h) {
    static std::mutex mutex;
    static std::shared_ptr<const Grid> last;
    std::lock_guard lock(mutex);
    if(!last||last->width!=w||last->height!=h||!(last->crop==view))
        last=std::make_shared<Grid>(view,w,h);
    return last;
}
inline std::array<float,4> cubic(float f) {
    const float g=1-f;
    return {-.75f*f*g*g,1-f*f*(2.25f-1.25f*f),1-g*g*(2.25f-1.25f*g),-.75f*g*f*f};
}
template<int step>
inline float sample(const uint16_t* pixels,int w,int h,int x,int y,Point d) {
    if(d.x==0.f&&d.y==0.f)return pixels[(y*w+x)*step]>>6;
    const float sx=std::clamp(x+d.x,0.f,float(w-1)),sy=std::clamp(y+d.y,0.f,float(h-1));
    const int ix=int(sx),iy=int(sy);
    const auto wx=cubic(sx-ix),wy=cubic(sy-iy);
    float result=0;
    for(int row=0;row<4;row++) {
        const auto* src=pixels+std::clamp(iy+row-1,0,h-1)*w*step;
        float sum=0;
        for(int col=0;col<4;col++)sum+=wx[col]*(src[std::clamp(ix+col-1,0,w-1)*step]>>6);
        result+=wy[row]*sum;
    }
    return std::clamp(result,0.f,1023.f);
}
}

