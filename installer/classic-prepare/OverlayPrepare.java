import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import org.json.JSONArray;
import org.json.JSONObject;

public final class OverlayPrepare {
    private static void patch(Path assets, Path session, String source, String name) throws IOException {
        Path output = session.resolve(name);
        Files.copy(Paths.get(source), output);
        try (DataInputStream edits = new DataInputStream(Files.newInputStream(assets.resolve(name + ".patch")));
             RandomAccessFile copy = new RandomAccessFile(output.toFile(), "rw")) {
            while (true) {
                int offset;
                try { offset = edits.readInt(); } catch (EOFException done) { break; }
                int size = edits.readInt();
                byte[] before = new byte[size], after = new byte[size], actual = new byte[size];
                edits.readFully(before);
                edits.readFully(after);
                copy.seek(offset);
                copy.readFully(actual);
                if (!Arrays.equals(before, actual)) {
                    throw new IOException(source + " incompatible instructions at 0x" + Integer.toHexString(offset));
                }
                copy.seek(offset);
                copy.write(after);
            }
        }
    }

    // Read the symbol names of this installed ELF and edit the private copy only.
    // Snapshot remap uses two GLES calls. All other imports resolve to stock GLES.
    private static void renameImports(Path source, Path output, String[][] names) throws IOException {
        Files.copy(source, output);
        try (RandomAccessFile elf = new RandomAccessFile(output.toFile(), "rw")) {
            elf.seek(40);
            long sections = Long.reverseBytes(elf.readLong());
            elf.seek(58);
            int size = Short.toUnsignedInt(Short.reverseBytes(elf.readShort()));
            int count = Short.toUnsignedInt(Short.reverseBytes(elf.readShort()));
            for (int i = 0; i < count; i++) {
                long header = sections + (long) i * size;
                elf.seek(header + 4);
                if (Integer.reverseBytes(elf.readInt()) != 11) continue; // SHT_DYNSYM
                elf.seek(header + 40);
                int linked = Integer.reverseBytes(elf.readInt());
                elf.seek(sections + (long) linked * size + 24);
                long offset = Long.reverseBytes(elf.readLong());
                long length = Long.reverseBytes(elf.readLong());
                if (length < 1 || length > elf.length() - offset || length > Integer.MAX_VALUE)
                    throw new IOException("invalid ELF dynamic string table");
                byte[] bytes = new byte[(int)length];
                elf.seek(offset);
                elf.readFully(bytes);
                for (String[] name : names) {
                    String old = name[0], replacement = name[1];
                    if (old.length() != replacement.length()) throw new IOException("different symbol lengths");
                    boolean found = false;
                    for (int begin = 0, end; begin < bytes.length; begin = end + 1) {
                        end = begin;
                        while (end < bytes.length && bytes[end] != 0) end++;
                        if (end - begin == old.length() &&
                            old.equals(new String(bytes, begin, end - begin, StandardCharsets.US_ASCII))) {
                            elf.seek(offset + begin);
                            elf.write(replacement.getBytes(StandardCharsets.US_ASCII));
                            found = true;
                        }
                    }
                    if (!found) throw new IOException("missing LDC dependency " + old);
                }
                return;
            }
            throw new IOException("no dynamic symbols");
        }
    }

    private static void prepareFaceLdc(Path assets, Path session) throws IOException {
        Path plugins = session.resolve("sdk");
        Path original = Paths.get("/odm/lib64/camera/plugins/com.xiaomi.plugin.ldc.so");
        Path sdk = plugins.resolve(".aurora-face-sdk.bin");
        Path impl = plugins.resolve(".aurora-face-ldc.bin");
        try {
            renameImports(Paths.get("/odm/lib64/libwa_widelens_undistort.so"), sdk, new String[][] {
                {"libwa_widelens_undistort.so", "libac_widelens_undistort.so"},
                {"libGLESv3.so", "libacGLv3.so"},
                {"glTexImage2D", "auTexImage2D"},
                {"glDrawArrays", "auDrawArrays"}
            });
            renameImports(original, impl, new String[][] {
                {"libwa_widelens_undistort.so", "libac_widelens_undistort.so"},
                {"com.xiaomi.plugin.ldc.so", "com.aurora.plugin.ldc.so"}
            });
            Files.copy(original, plugins.resolve(".aurora-original-ldc.bin"));
            Path adapter = plugins.resolve(".aurora-face-adapter.bin");
            Files.copy(assets.resolve("face_ldc.bin"), adapter);
            Files.move(adapter, session.resolve(original.getFileName()), java.nio.file.StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException incompatible) {
            System.err.println("Stock LDC retained: " + incompatible.getMessage());
        }
    }

    private static boolean graph(Path session, String source, String name) throws Exception {
        Path temporary = session.resolve(name + ".tmp");
        try {
            JSONObject document = new JSONObject(new String(Files.readAllBytes(Paths.get(source)), StandardCharsets.UTF_8));
            JSONArray nodes = document.getJSONObject("NodesList").getJSONArray("Node");
            JSONArray links = document.getJSONObject("PortLinkages").getJSONArray("Link");
            boolean night = "capture-rearsupernightsnapshot.json".equals(name);
            boolean manual = "capture-manualsnapshot.json".equals(name);
            String from = night || manual ? "FilterInstance0" : "M3Grain";
            if (!insertStyle(nodes, links, from, night)) {
                System.err.println(source + " has a different Leica JPEG route");
                return false;
            }
            if ("capture-satsnapshot.json".equals(name)) enableTeleSr(nodes);
            Files.write(temporary, document.toString(2).getBytes(StandardCharsets.UTF_8));
            Files.move(temporary,session.resolve(name),java.nio.file.StandardCopyOption.ATOMIC_MOVE);
            return true;
        } catch (IOException | org.json.JSONException failure) {
            System.err.println("Graph skipped " + name + ": " + failure);
            return false;
        }
    }

    private static void enableTeleSr(JSONArray nodes) throws Exception {
        JSONObject sr = null, raw = null, yuv = null;
        for (int i = 0; i < nodes.length(); i++) {
            JSONObject node = nodes.getJSONObject(i);
            switch (node.getString("NodeInstance")) {
                case "SrInstance0": sr = node; break;
                case "IdealRaw2YuvInstanceGainmap": raw = node; break;
                case "YuvReprocessInstanceGainmap": yuv = node; break;
            }
        }
        if (sr == null || raw == null || yuv == null) {
            System.err.println("Tele SR gain route unavailable in SAT graph");
            return;
        }
        raw.put("NodeName", "com.xiaomi.plugin.auroratele75raw");
        yuv.put("NodeName", "com.xiaomi.plugin.auroratelelegacy");
    }

    private static boolean insertStyle(JSONArray nodes, JSONArray links, String from, boolean night) throws Exception {
        for (int i = 0; i < links.length(); i++) {
            JSONObject link = links.getJSONObject(i);
            JSONObject input = link.getJSONObject("SrcPort");
            JSONObject output = link.getJSONObject("DstPort");
            if (!from.equals(input.getString("NodeInstance")) || input.getInt("PortId") != 0 ||
                !"WatermarkInstance0".equals(output.getString("NodeInstance")) || output.getInt("PortId") != 0) continue;
            String tap = night ? "AuroraClassicNight" : "AuroraClassicNative";
            nodes.put(new JSONObject().put("NodeName", night ? "com.xiaomi.plugin.auroraclassicnight" : "com.xiaomi.plugin.auroraclassicnative")
                                      .put("NodeInstance", tap));
            JSONObject port = new JSONObject().put("NodeInstance", tap).put("PortId", 0)
                .put("PortFormat", "YUV420_NV12").put("BufferType", "Gralloc");
            link.put("DstPort", port);
            links.put(new JSONObject().put("SrcPort", port).put("DstPort", output));
            return true;
        }
        return false;
    }

    public static void main(String[] args) throws Exception {
        Path assets = Paths.get(args[0]), session = Paths.get(args[1]);
        ClassicChiPort.prepare(Paths.get(args[2]), session.resolve("com.qti.chi.override.p010port.so"));
        patch(assets, session, args[3], "camera.qcom.sm8650.ipetrigger.so");
        ClassicOfflineColor.prepare(Paths.get(args[4]), session.resolve("libofflinefeatureintf.color.so"));
        prepareFaceLdc(assets, session);
        boolean sat = graph(session, args[5], "capture-satsnapshot.json");
        boolean leica = graph(session, args[6], "capture-leicasnapshot.json");
        if (!sat && !leica) throw new IOException("Leica JPEG route unavailable");
        graph(session, args[7], "capture-rearsupernightsnapshot.json");
        graph(session, args[8], "capture-manualsnapshot.json");
    }
}

