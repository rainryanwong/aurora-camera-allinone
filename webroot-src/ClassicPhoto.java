import android.graphics.Bitmap;
import android.graphics.ImageDecoder;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Paths;

public final class ClassicPhoto {
    static void need(boolean ok, String message) throws IOException {
        if (!ok) throw new IOException(message);
    }
    static int u16(byte[] b, int i) {
        return ((b[i] & 255) << 8) | (b[i + 1] & 255);
    }
    // Read header segments only. The entropy-coded pixels may also contain marker-like bytes.
    static int[] header(byte[] b, int start, int end) throws IOException {
        need(end - start >= 4 && u16(b,start)==0xffd8, "缺少 JPEG 开头");
        int tiff = -1, limit = -1, channels = 0;
        for (int p=start+2; p+4<=end;) {
            need((b[p++] & 255)==255, "JPEG 标记无效");
            while (p<end && (b[p] & 255)==255) p++;
            need(p+3<=end, "JPEG 标记不完整");
            int m=b[p++] & 255;
            if (m==0xda) break;
            int n=u16(b,p);
            need(n>=2 && n<=end-p, "JPEG 段长度无效");
            if (m==0xe2 && n>=6 && b[p+2]=='M' && b[p+3]=='P' && b[p+4]=='F' && b[p+5]==0) {
                tiff=p+6; limit=p+n;
            }
            if (m>=0xc0 && m<=0xcf && m!=0xc4 && m!=0xc8 && m!=0xcc) {
                need(n>=8,"JPEG 图像头不完整");
                channels=b[p+7]&255;
            }
            p+=n;
        }
        need(channels>0,"未找到 JPEG 图像头");
        return new int[]{tiff,limit,channels};
    }
    static int[] lengths(byte[] b, int t, int end) throws IOException {
        need(t+8<=end,"MPF 头不完整");
        ByteBuffer f=ByteBuffer.wrap(b,t,end-t).slice();
        int order=f.getShort(0)&65535;
        need(order==0x4949 || order==0x4d4d,"MPF 字节序无效");
        f.order(order==0x4949 ? ByteOrder.LITTLE_ENDIAN : ByteOrder.BIG_ENDIAN);
        need(f.getShort(2)==42,"MPF 格式无效");
        int dir=f.getInt(4);
        need(dir>=8 && dir<=f.limit()-2,"MPF 目录超出范围");
        int count=f.getShort(dir)&65535, table=-1, images=0, size=0;
        need(count<=(f.limit()-dir-2)/12,"MPF 目录不完整");
        for (int i=0;i<count;i++) {
            int p=dir+2+i*12, tag=f.getShort(p)&65535;
            if (tag==0xb001) images=f.getInt(p+8);
            if (tag==0xb002) {size=f.getInt(p+4); table=f.getInt(p+8);}
        }
        need(images==2,"当前仅支持检查 MPF 双图，索引图数为 "+images);
        need(size==32 && table>=0 && table<=f.limit()-32,"MPF 双图索引不完整");
        int main=f.getInt(table+4), aux=f.getInt(table+20);
        long auxStart=t+Integer.toUnsignedLong(f.getInt(table+24));
        need(f.getInt(table+8)==0 && main>=4 && main==auxStart && aux>=4 &&
            aux<=b.length-main,"主图长度、辅助图起点或长度不符");
        need(u16(b,main-2)==0xffd9 && u16(b,main+aux-2)==0xffd9,"图像结束标记不完整");
        return new int[]{main,aux};
    }
    static String decode(byte[] bytes, int offset, int length) throws IOException {
        ByteBuffer data=ByteBuffer.wrap(bytes,offset,length).slice();
        Bitmap bitmap=ImageDecoder.decodeBitmap(ImageDecoder.createSource(data),
            (decoder,info,source)->decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE));
        try { return bitmap.getWidth()+" × "+bitmap.getHeight(); }
        finally { bitmap.recycle(); }
    }
    public static void main(String[] args) {
        try {
            byte[] b=Files.readAllBytes(Paths.get(args[0]));
            int[] h=header(b,0,b.length);
            if (h[0]<0) {
                System.out.println("主图可解码（"+decode(b,0,b.length)+"），未找到 MPF 增益图索引。");
                return;
            }
            int[] n=lengths(b,h[0],h[1]);
            int channels=header(b,n[0],n[0]+n[1])[2];
            String main=decode(b,0,n[0]), aux=decode(b,n[0],n[1]);
            String kind=channels==1?"灰度":channels==3?"三通道":"通道数 "+channels;
            System.out.println("MPF 双图边界正确，均可解码。\n主图 "+main+"；辅助图 "+aux+"（"+kind+"）。");
        } catch (IOException | RuntimeException e) {
            System.err.println("原片检查未完成："+e.getMessage());
            System.exit(1);
        }
    }
}
