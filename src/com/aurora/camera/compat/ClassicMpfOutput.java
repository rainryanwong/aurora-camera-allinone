package com.aurora.camera.compat;

import java.io.FilterOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.function.BooleanSupplier;

// vf.b.S writes the completed JPEG header in one call, just before copying
// the SOS marker and the remaining input. Both supported inputs seek in memory.
final class ClassicMpfOutput extends FilterOutputStream {
    private InputStream tail;

    private final BooleanSupplier enabled;
    private final ClassicFrameCapture.Reporter report;
    private ClassicFrameCapture capture;

    ClassicMpfOutput(OutputStream destination, InputStream source, BooleanSupplier enabled,
                     ClassicFrameCapture.Reporter report) {
        super(destination);
        tail = source;
        this.enabled = enabled;
        this.report = report;
    }

    void finish() throws IOException {
        if (capture != null) capture.finish(true);
    }

    @Override
    public void write(byte[] data, int offset, int length) throws IOException {
        InputStream source = tail;
        tail = null;
        if (source != null && offset == 0 && length == data.length) {
            boolean hasAttachments = repairHeader(data, source);
            if (hasAttachments && !(out instanceof ClassicFrameCapture) &&
                    ClassicFrameRgb.declaresFrame(data) && enabled.getAsBoolean()) {
                capture = new ClassicFrameCapture(out, length + 2 + source.available(), report);
                out = capture;
            }
        }
        out.write(data, offset, length);
    }

    @Override
    public void write(int value) throws IOException {
        tail = null;
        out.write(value);
    }

    private static boolean repairHeader(byte[] header, InputStream source) throws IOException {
        ByteBuffer b = ByteBuffer.wrap(header); // JPEG segment lengths are always big-endian.
        if (header.length < 4 || b.getShort(0) != (short) 0xffd8) return false;
        for (int pos = 2; pos <= header.length - 4;) {
            if (header[pos] != (byte) 0xff) return false;
            int length = b.getShort(pos + 2) & 0xffff;
            if (length < 2 || length > header.length - pos - 2) return false;
            if (header[pos + 1] == (byte) 0xe2 && length == 88 &&
                    b.getInt(pos + 4) == 0x4d504600) {
                int tiff = pos + 8;
                // Confirm the two-entry MP index and the offsets of its fields.
                short order = b.getShort(tiff);
                if (order == 0x4949) b.order(ByteOrder.LITTLE_ENDIAN);
                else if (order != 0x4d4d) return false;
                if (b.getShort(tiff + 2) != 42 || b.getInt(tiff + 4) != 8 ||
                        b.getShort(tiff + 8) != 3 || (b.getShort(tiff + 22) & 0xffff) != 0xb001 ||
                        b.getShort(tiff + 24) != 4 ||
                        b.getInt(tiff + 26) != 1 || b.getInt(tiff + 30) != 2 ||
                        (b.getShort(tiff + 34) & 0xffff) != 0xb002 || b.getShort(tiff + 36) != 7 || b.getInt(tiff + 38) != 32 ||
                        b.getInt(tiff + 42) != 50 || b.getInt(tiff + 58) != 0) return false;
                long end = (long) tiff + b.getInt(tiff + 74);
                int secondSize = b.getInt(tiff + 70);
                long tailStart = (long) header.length + 2;
                long pairEnd = end + secondSize;
                long fileEnd = tailStart + source.available();
                if (end <= tailStart + 2 || end > Integer.MAX_VALUE ||
                        secondSize < 4 ||
                        pairEnd > fileEnd) return false;
                if (end == b.getInt(tiff + 54)) return pairEnd < fileEnd;
                // Verify EOI and the adjacent gain-map SOI before touching the index.
                long distance = end - 2 - tailStart;
                source.mark(0);
                boolean boundary;
                try {
                    boundary = source.skip(distance) == distance && jpegEnd(source) && jpegStart(source);
                    if (boundary && pairEnd != fileEnd) {
                        // Framed originals and in-frame watermark sidecars both start with
                        // another JPEG. The latter can end in PNG buffers outside the MP index.
                        boundary = fileEnd - pairEnd >= 4 &&
                                source.skip(secondSize - 4L) == secondSize - 4L &&
                                jpegEnd(source) && jpegStart(source) && source.read() == 255;
                        if (boundary) {
                            int firstMarker = source.read();
                            boundary = firstMarker == 0xe0 || firstMarker == 0xe1;
                        }
                    }
                } finally {
                    source.reset();
                }
                if (boundary) b.putInt(tiff + 54, (int) end);
                return boundary && pairEnd < fileEnd;
            }
            pos += 2 + length;
        }
        return false;
    }
    private static boolean jpegEnd(InputStream source) throws IOException {
        return source.read() == 255 && source.read() == 217;
    }

    private static boolean jpegStart(InputStream source) throws IOException {
        return source.read() == 255 && source.read() == 216;
    }

}
