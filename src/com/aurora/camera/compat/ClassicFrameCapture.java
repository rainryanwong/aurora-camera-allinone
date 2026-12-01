package com.aurora.camera.compat;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;

final class ClassicFrameCapture extends ByteArrayOutputStream {
    interface Reporter {
        void converted(int bytes);
        void failed(RuntimeException failure);
    }
    private final OutputStream destination;
    private final Reporter report;

    ClassicFrameCapture(OutputStream destination, int size, Reporter report) {
        super(size);
        this.destination = destination;
        this.report = report;
    }

    void finish(boolean complete) throws IOException {
        ClassicFrameRgb.Result result = null;
        if (complete) {
            try {
                result = ClassicFrameRgb.compose(buf, count);
            } catch (RuntimeException failure) {
                report.failed(failure);
            }
        }
        if (result == null) {
            writeTo(destination);
            return;
        }
        result.write(destination);
        report.converted(result.gainSize());
    }
}
