import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

final class ClassicOfflineColor {
    // Existing stream colour adjustment. Its last instruction returns to the stock caller.
    private static final int[] CODE = {
        0xb9000f19, 0xd10043ff, 0xa90047f0, 0x7100db3f, 0x54000261, 0xb9400310,
        0x35000230, 0xb9400710, 0x7120021f, 0x540001c1, 0xb9400b10, 0x7118021f,
        0x54000161, 0xb9402310, 0x35000130, 0xb9405710, 0x3100061f, 0x540000c1,
        0x52800010, 0x72a240d0, 0xb9002310, 0x52800210, 0xb9005710, 0xa94047f0,
        0x910043ff
    };

    private static IOException incompatible(String reason) {
        return new IOException("libofflinefeatureintf.so: " + reason);
    }

    private static int branch(int from, int to) throws IOException {
        int words = (to - from) / 4;
        if (words < -(1 << 25) || words >= (1 << 25)) throw incompatible("branch out of range");
        return 0x14000000 | (words & 0x03ffffff);
    }

    static void prepare(Path input, Path output) throws IOException {
        byte[] bytes = Files.readAllBytes(input);
        ByteBuffer elf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
        if (bytes.length < 64 || elf.getInt(0) != 0x464c457f || bytes[4] != 2 ||
            bytes[5] != 1 || elf.getShort(18) != 183 || elf.getShort(54) != 56)
            throw incompatible("expected ARM64 ELF");
        long table = elf.getLong(32);
        int count = Short.toUnsignedInt(elf.getShort(56));
        if (table < 0 || table + 56L * count > bytes.length) throw incompatible("invalid segment table");
        int header = -1;
        for (int i = 0; i < count; i++) {
            int h = (int)table + 56 * i;
            if (elf.getInt(h) == 1 && elf.getInt(h + 4) == 5) {
                if (header >= 0) throw incompatible("ambiguous executable segment");
                header = h;
            }
        }
        if (header < 0) throw incompatible("missing executable segment");
        long start = elf.getLong(header + 8), length = elf.getLong(header + 32);
        int size = (CODE.length + 1) * 4;
        if (start < 0 || length < 20 || start > bytes.length - length - size ||
            (length & 3) != 0 || elf.getLong(header + 40) != length)
            throw incompatible("invalid executable segment extent");
        int tail = (int)(start + length);
        long virtualEnd = elf.getLong(header + 16) + length;
        for (int i = 0; i < count; i++) {
            int h = (int)table + 56 * i;
            long offset = elf.getLong(h + 8), address = elf.getLong(h + 16);
            if ((offset >= tail && offset < tail + size) ||
                (elf.getInt(h) == 1 && address >= virtualEnd && address < virtualEnd + size))
                throw incompatible("no room after executable segment");
        }
        for (int p = tail; p < tail + size; p++)
            if (bytes[p] != 0) throw incompatible("executable padding is occupied");
        int site = -1;
        for (int p = (int)start + 8; p + 12 <= tail; p += 4) {
            if (elf.getInt(p - 8) == 0xb90003f9 && (elf.getInt(p - 4) >>> 26) == 0x25 &&
                elf.getInt(p) == CODE[0] && elf.getInt(p + 4) == 0x17ffff58 &&
                elf.getInt(p + 8) == 0x39401365) {
                if (site >= 0) throw incompatible("ambiguous stream format store");
                site = p;
            }
        }
        if (site < 0) throw incompatible("missing stream format store");
        for (int i = 0; i < CODE.length; i++) elf.putInt(tail + 4 * i, CODE[i]);
        elf.putInt(tail + size - 4, branch(tail + size - 4, site + 4));
        elf.putInt(site, branch(site, tail));
        elf.putLong(header + 32, length + size);
        elf.putLong(header + 40, length + size);
        Files.write(output, bytes, StandardOpenOption.CREATE_NEW);
    }
}
