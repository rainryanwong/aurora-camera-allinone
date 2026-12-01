package com.aurora.camera.compat;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Replaces only the compressed outer gain JPEG of a reversible Madrid photo. */
final class ClassicFrameRgb {
    private static final String XMP = "http://ns.adobe.com/xap/1.0/\0";
    private static final Pattern FRAME = Pattern.compile("&lt;madrid_image\\s+([^&]*(?:&(?!gt;)[^&]*)*)&gt;");
    private static final Pattern ORIGINAL = Pattern.compile("&lt;original_image\\s+([^&]*(?:&(?!gt;)[^&]*)*)&gt;");
    private static final Pattern ITEM = Pattern.compile("<Container:Item\\b[^>]*>");
    private static final Pattern LENGTH = Pattern.compile("\\bItem:Length=\"(\\d+)\"");

    static final class Result {
        final byte[] data, header, gain;
        final int scan, firstEnd, pairEnd, size, metadata, metadataSize;
        Result(byte[] data, int size, Jpeg outer, Jpeg rgb, byte[] header, byte[] gain) {
            this.data=data; this.size=size; this.header=header; this.gain=gain;
            scan=outer.scan; firstEnd=outer.second; pairEnd=outer.pairEnd;
            metadata=rgb.xmp; metadataSize=rgb.xmpSize;
        }
        int gainSize() { return gain.length + metadataSize; }
        void write(OutputStream out) throws IOException {
            out.write(header);
            out.write(data, scan, firstEnd-scan);
            out.write(gain, 0, 2);
            out.write(data, metadata, metadataSize);
            out.write(gain, 2, gain.length-2);
            out.write(data, pairEnd, size-pairEnd);
        }
    }

    private static int u16(byte[] data, int p) {
        return ((data[p]&255)<<8) | (data[p+1]&255);
    }
    private static boolean starts(byte[] data, int pos, int end, String text) {
        if (text.length()>end-pos) return false;
        for (int i=0; i<text.length(); i++) if ((data[pos+i]&255)!=text.charAt(i)) return false;
        return true;
    }

    // vf.b.S supplies only JPEG header segments in its first write.
    static boolean declaresFrame(byte[] header) {
        for (int pos=2; pos<=header.length-4;) {
            int length=u16(header,pos+2);
            if ((header[pos]&255)!=255 || length<2 || length>header.length-pos-2) return false;
            int end=pos+2+length;
            if ((header[pos+1]&255)==0xe1 && starts(header,pos+4,end,XMP)) {
                int xmlStart=pos+4+XMP.length();
                String xml=new String(header,xmlStart,end-xmlStart,StandardCharsets.ISO_8859_1);
                if (FRAME.matcher(xml).find() && ORIGINAL.matcher(xml).find()) return true;
            }
            pos=end;
        }
        return false;
    }

    private static final class Jpeg {
        int scan, xmp, xmpSize, width, height, channels, tiff, second, pairEnd;
        ByteOrder order;
        String xml(byte[] b) {
            int pos=xmp+4+XMP.length();
            return new String(b,pos,xmp+xmpSize-pos,StandardCharsets.ISO_8859_1);
        }
        static Jpeg read(byte[] b, int start, int limit) {
            if (start<0 || limit>b.length || start>limit-4 || u16(b,start)!=0xffd8) return null;
            Jpeg j=new Jpeg();
            for (int p=start+2; p<=limit-4;) {
                if ((b[p]&255)!=255) return null;
                int marker=b[p+1]&255, length=u16(b,p+2);
                if (length<2 || length>limit-p-2) return null;
                if (marker==0xda) { j.scan=p; return j; }
                if (marker==0xe1 && starts(b,p+4,p+2+length,XMP)) {
                    if (j.xmp!=0) return null;
                    j.xmp=p; j.xmpSize=length+2;
                }
                if (marker==0xc0 && length>=8) {
                    j.height=u16(b,p+5); j.width=u16(b,p+7); j.channels=b[p+9]&255;
                }
                if (marker==0xe2 && starts(b,p+4,p+2+length,"MPF\0")) {
                    if (length!=88 || j.tiff!=0) return null;
                    j.tiff=p+8;
                    int order=u16(b,j.tiff);
                    if (order!=0x4949 && order!=0x4d4d) return null;
                    j.order=order==0x4949?ByteOrder.LITTLE_ENDIAN:ByteOrder.BIG_ENDIAN;
                    ByteBuffer bb=ByteBuffer.wrap(b).order(j.order);
                    int t=j.tiff;
                    if (bb.getShort(t+2)!=42 || bb.getInt(t+4)!=8 || bb.getShort(t+8)!=3 ||
                            (bb.getShort(t+22)&65535)!=0xb001 || bb.getInt(t+30)!=2 ||
                            (bb.getShort(t+34)&65535)!=0xb002 || bb.getInt(t+38)!=32 ||
                            bb.getInt(t+42)!=50 || bb.getInt(t+58)!=0) return null;
                    int offset=bb.getInt(t+74), gainSize=bb.getInt(t+70);
                    if (offset<=0 || offset>limit-t || gainSize<4 || gainSize>limit-t-offset) return null;
                    j.second=t+offset;
                    j.pairEnd=j.second+gainSize;
                }
                p+=2+length;
            }
            return null;
        }
    }

    private static int layoutInt(String fields, String key) {
        Matcher m=Pattern.compile("\\b"+key+"=&quot;(\\d{1,9})&quot;").matcher(fields);
        return m.find()?Integer.parseInt(m.group(1)):-1;
    }
    private static float gainMax(String xml) {
        for (String attribute:new String[]{"Version=\"1.0\"","GainMapMin=\"0\"","Gamma=\"1\"",
                "OffsetSDR=\"0\"","OffsetHDR=\"0\"","HDRCapacityMin=\"0\"","BaseRenditionIsHDR=\"False\""}) {
            if (!xml.contains("hdrgm:"+attribute)) return 0;
        }
        Matcher max=Pattern.compile("hdrgm:GainMapMax=\"([0-9]+(?:\\.[0-9]+)?)\"").matcher(xml);
        if (!max.find() || !xml.contains("hdrgm:HDRCapacityMax=\""+max.group(1)+"\"")) return 0;
        float value=Float.parseFloat(max.group(1));
        return Float.isFinite(value) ? value : 0;
    }
    private static boolean validPair(byte[] b,Jpeg j,int limit) {
        return j!=null && j.tiff!=0 && j.xmp!=0 && j.scan<j.second-2 && j.pairEnd<=limit &&
                u16(b,j.second-2)==0xffd9 && u16(b,j.second)==0xffd8 && u16(b,j.pairEnd-2)==0xffd9;
    }

    static Result compose(byte[] b,int size) {
        Jpeg outer=Jpeg.read(b,0,size);
        if (!validPair(b,outer,size) || outer.pairEnd==size) return null;
        String xml=outer.xml(b);
        Matcher layout=FRAME.matcher(xml), attachment=ORIGINAL.matcher(xml);
        if (!layout.find() || !attachment.find()) return null;
        String detail=attachment.group(1);
        if (!detail.contains("type=&quot;jpeg&quot;")) return null;
        int offset=layoutInt(detail,"offset"), length=layoutInt(detail,"length");
        if (length<=0 || offset<length || offset>size-outer.pairEnd) return null;
        int originalStart=size-offset, originalEnd=originalStart+length;
        Jpeg original=Jpeg.read(b,originalStart,originalEnd);
        if (!validPair(b,original,originalEnd) || original.pairEnd!=originalEnd ||
                original.order!=ByteOrder.BIG_ENDIAN) return null;
        String f=layout.group(1);
        int x=layoutInt(f,"paddingx"), y=layoutInt(f,"paddingy"), w=layoutInt(f,"width"), h=layoutInt(f,"height");
        if (x<0 || y<0 || w<=0 || h<=0 || (x|y|w|h)%2!=0 || w!=original.width || h!=original.height) return null;
        Jpeg gray=Jpeg.read(b,outer.second,outer.pairEnd);
        Jpeg rgb=Jpeg.read(b,original.second,originalEnd);
        if (gray==null || rgb==null || gray.xmp==0 || rgb.xmp==0 || gray.channels!=1 || rgb.channels!=3 ||
                gray.width*2!=outer.width || gray.height*2!=outer.height ||
                rgb.width*2!=w || rgb.height*2!=h || x>outer.width-w || y>outer.height-h) return null;
        float oldMax=gainMax(gray.xml(b)), newMax=gainMax(rgb.xml(b));
        if (oldMax<=0 || newMax<=0) return null;
        int oldLength=outer.pairEnd-outer.second;
        Matcher items=ITEM.matcher(xml);
        while (items.find()) {
            if (!items.group().contains("Item:Semantic=\"GainMap\"")) continue;
            Matcher entry=LENGTH.matcher(items.group());
            if (!entry.find() || !entry.group(1).equals(Integer.toString(oldLength))) return null;
            byte[] gain=ClassicFrameBitmap.encode(b,outer.second,oldLength,original.second,originalEnd-original.second,
                    x/2,y/2,w/2,h/2,oldMax/newMax);
            if (gain==null) return null;
            byte[] digits=Integer.toString(gain.length+rgb.xmpSize).getBytes(StandardCharsets.US_ASCII);
            int pos=outer.xmp+4+XMP.length()+items.start()+entry.start(1);
            int n=entry.group(1).length(), delta=digits.length-n;
            if (outer.xmpSize-2+delta>65535) return null;
            byte[] header=new byte[outer.scan+delta];
            System.arraycopy(b,0,header,0,pos);
            System.arraycopy(digits,0,header,pos,digits.length);
            System.arraycopy(b,pos+n,header,pos+digits.length,outer.scan-pos-n);
            ByteBuffer bb=ByteBuffer.wrap(header);
            bb.putShort(outer.xmp+2,(short)(outer.xmpSize-2+delta));
            int t=outer.tiff+(outer.tiff>pos?delta:0);
            bb.order(outer.order);
            bb.putInt(t+54,outer.second+delta);
            bb.putInt(t+70,gain.length+rgb.xmpSize);
            bb.putInt(t+74,outer.second+delta-t);
            return new Result(b,size,outer,rgb,header,gain);
        }
        return null;
    }
}
