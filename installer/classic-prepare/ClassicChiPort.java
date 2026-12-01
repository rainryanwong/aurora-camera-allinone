import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

final class ClassicChiPort {
    private static final String FUNCTION = "_ZN16ChiFeature2Utils15GetTargetStreamEPK17LogicalCameraInfoPK23ChiTargetPortDescriptorPP9ChiStreamjS8_S7_RNSt3__16vectorIiNS9_9allocatorIiEEEERNSA_IS7_NSB_IS7_EEEEPKci";
    private static final byte[] FORMAT_VECTOR = hex("2f7b76f8e30d40b97f00146be1f6ff549f8a0071");
    private static final byte[] HAL3_FORMAT = hex("387b76f8090f40b93f890071c0f6ff543f8d0071");
    // Cam18 2.1.26 P010 code and its HAL3 string. Only the four external exits move.
    private static final byte[] P010 = hex(
        "3fd9007141000054b202f4173f890071fa02f417000000000000000000000000" +
        "7f00146ba00400547fd80071610400549f8e007121040054ff4300d1f04700a9" +
        "b0035ff8100240f9100240f9b10300581f0211eba1020054b0035ff8100240f9" +
        "100640f9310300581f0211ebe1010054b0035ff8100240f9100a40f910de4092" +
        "910200581f0211eb0101005410008052d040a272f02100b910028052f05500b9" +
        "7f00036b020000147f00146bf04740a9ff430091ba01f4177f00146bb801f417" +
        "5441524745545f4255464645525f5955565f48414c330000");

    private static byte[] hex(String text) {
        byte[] bytes = new byte[text.length()/2];
        for (int i=0; i<bytes.length; i++)
            bytes[i]=(byte)Integer.parseInt(text.substring(2*i,2*i+2),16);
        return bytes;
    }

    private static void require(boolean ok, String reason) throws IOException {
        if (!ok) throw new IOException("com.qti.chi.override.so: " + reason);
    }

    private static int span(long start, long size, int limit) throws IOException {
        require(start>=0 && size>=0 && start<=limit && size<=limit-start, "invalid ELF file range");
        return (int)start;
    }

    private static int u16(ByteBuffer b, int offset) { return b.getShort(offset)&65535; }
    private static long aligned(long value, int alignment) {
        return (value+alignment-1) & -(long)alignment;
    }

    private static int compareSite(byte[] file, int start, int length, byte[] pattern,
                                   String label) throws IOException {
        int found=-1;
        for (int pos=start; pos<=start+length-pattern.length; pos+=4) {
            int i=0;
            while (i<pattern.length && file[pos+i]==pattern[i]) i++;
            if (i==pattern.length) {
                require(found<0, "ambiguous " + label + " in GetTargetStream");
                found=pos+8;
            }
        }
        require(found>=0, "missing " + label + " in GetTargetStream");
        return found;
    }

    private static void branch(ByteBuffer output, int offset, long pc, long target) throws IOException {
        long distance=target-pc;
        require((distance&3)==0 && distance>=-(1L<<27) && distance<(1L<<27),
                "P010 branch destination out of range");
        output.putInt(offset,0x14000000 | ((int)(distance>>2)&0x03ffffff));
    }

    private static long[] function(ByteBuffer b, int sections, int count) throws IOException {
        byte[] name=(FUNCTION+"\0").getBytes(StandardCharsets.US_ASCII);
        for (int i=0;i<count;i++) {
            int s=sections+64*i;
            if (b.getInt(s+4)!=11) continue; // SHT_DYNSYM
            int link=b.getInt(s+40);
            require(link>=0 && link<count && b.getLong(s+56)==24, "invalid dynamic symbols");
            int str=sections+64*link;
            long strSize=b.getLong(str+32), size=b.getLong(s+32);
            int strings=span(b.getLong(str+24),strSize,b.capacity());
            int symbols=span(b.getLong(s+24),size,b.capacity());
            for (int j=0;j+24<=size;j+=24) {
                int sym=symbols+j;
                long n=Integer.toUnsignedLong(b.getInt(sym));
                if (n+name.length>strSize || u16(b,sym+6)==0) continue;
                int k=0;
                while (k<name.length && b.get(strings+(int)n+k)==name[k]) k++;
                if (k==name.length) return new long[]{b.getLong(sym+8),b.getLong(sym+16)};
            }
        }
        throw new IOException("com.qti.chi.override.so: GetTargetStream missing");
    }

    static void prepare(Path source, Path output) throws IOException {
        byte[] file=Files.readAllBytes(source);
        ByteBuffer b=ByteBuffer.wrap(file).order(ByteOrder.LITTLE_ENDIAN);
        require(file.length>=64 && b.getInt(0)==0x464c457f && file[4]==2 && file[5]==1
                && u16(b,16)==3 && u16(b,18)==183, "expected ARM64 ELF shared library");
        int phnum=u16(b,56), shnum=u16(b,60);
        require(u16(b,54)==56 && u16(b,58)==64 && phnum>0 && (phnum+1)*56<=65536,
                "unsupported ELF header table");
        int ph=span(b.getLong(32),56L*phnum,file.length);
        int sh=span(b.getLong(40),64L*shnum,file.length);
        long[] fn=function(b,sh,shnum);
        int functionFile=-1, phdrIndex=-1;
        long end=0;
        for (int i=0;i<phnum;i++) {
            int h=ph+56*i, type=b.getInt(h);
            if (type==6) phdrIndex=i;
            if (type!=1) continue;
            long v=b.getLong(h+16), size=b.getLong(h+32), memory=b.getLong(h+40);
            require(v>=0 && memory>=size && memory<=Long.MAX_VALUE-v-65536, "invalid load segment");
            end=Math.max(end,v+memory);
            if ((b.getInt(h+4)&1)!=0 && fn[0]>=v && fn[1]>0 && fn[0]-v<=size-fn[1])
                functionFile=span(b.getLong(h+8)+(fn[0]-v),fn[1],file.length);
        }
        require(phdrIndex>=0 && functionFile>=0, "missing mapped function or program headers");
        int vector=compareSite(file,functionFile,(int)fn[1],FORMAT_VECTOR,"format vector comparison");
        int hal3=compareSite(file,functionFile,(int)fn[1],HAL3_FORMAT,"HAL3 format comparison");
        long vectorPc=fn[0]+vector-functionFile, hal3Pc=fn[0]+hal3-functionFile;
        int acceptInstruction=b.getInt(hal3+4);
        require((acceptInstruction&0xff00001f)==0x54000000, "HAL3 accept branch changed");
        long accept=hal3Pc+4+((acceptInstruction<<8)>>13)*4L;
        require(accept>=fn[0] && accept<fn[0]+fn[1], "HAL3 accept path outside GetTargetStream");

        long offset=aligned(file.length,16384), address=aligned(end,16384);
        int headerBytes=(phnum+1)*56, codeOffset=(int)aligned(headerBytes,16);
        int segmentSize=codeOffset+P010.length;
        ByteBuffer tail=ByteBuffer.allocate(segmentSize).order(ByteOrder.LITTLE_ENDIAN);
        tail.put(file,ph,phnum*56);
        // Move the program header table with the new segment, keeping its original ordering.
        tail.position(phdrIndex*56+8);
        tail.putLong(offset).putLong(address).putLong(address).putLong(headerBytes).putLong(headerBytes);
        tail.position(phnum*56);
        tail.putInt(1).putInt(5).putLong(offset).putLong(address).putLong(address)
            .putLong(segmentSize).putLong(segmentSize).putLong(16384);
        tail.position(codeOffset);
        tail.put(P010);
        long code=address+codeOffset;
        branch(tail,codeOffset+8,code+8,accept);
        branch(tail,codeOffset+16,code+16,hal3Pc+4);
        branch(tail,codeOffset+180,code+180,vectorPc+4);
        branch(tail,codeOffset+188,code+188,vectorPc+4);
        branch(b,vector,vectorPc,code+32);
        branch(b,hal3,hal3Pc,code);
        b.putLong(32,offset);
        b.putShort(56,(short)(phnum+1));
        try (OutputStream stream=Files.newOutputStream(output,StandardOpenOption.CREATE_NEW)) {
            stream.write(file);
            stream.write(new byte[(int)(offset-file.length)]);
            stream.write(tail.array());
        }
    }
}

