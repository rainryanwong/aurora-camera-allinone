package com.aurora.camera.compat;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

final class RootCameraSwitch {
    private RootCameraSwitch() {}

    static void run(String command) throws IOException, InterruptedException {
        Process proc = new ProcessBuilder("su", "-c", command)
            .redirectErrorStream(true).start();
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (InputStream in = proc.getInputStream()) {
            byte[] buffer = new byte[1024];
            int count;
            while ((count = in.read(buffer)) != -1) output.write(buffer, 0, count);
        }
        if (proc.waitFor() != 0) throw new java.io.IOException(output.toString(StandardCharsets.UTF_8.name()));
    }
}
