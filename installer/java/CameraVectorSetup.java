import android.util.AtomicFile;
import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/** Installer operations against the running Vector daemon's CLI. */
public class CameraVectorSetup {
    private static final String[] MODULES = CameraLspSetup.MODULES;
    private static final String CLASSIC = CameraLspSetup.CLASSIC_STANDALONE;
    private final File legacy;
    private final File backup;

    CameraVectorSetup(File directory) {
        legacy = new File(directory, "settings.before.json");
        backup = new File(directory, "settings.vector.before.json");
    }

    Object command(String... arguments) throws Exception {
        // Same entry point as Vector's cli script, using only the installed daemon.
        List<String> args = new ArrayList<>(Arrays.asList("/system/bin/app_process",
                "-Djava.class.path=/data/adb/modules/zygisk_vector/daemon.apk",
                "/system/bin", "--nice-name=VectorCli", "org.matrix.vector.daemon.Cli", "--json"));
        Collections.addAll(args, arguments);
        ProcessBuilder builder = new ProcessBuilder(args);
        builder.environment().remove("CLASSPATH");
        // Android's runtime may write warnings to stderr; keep stdout strictly JSON.
        builder.redirectError(ProcessBuilder.Redirect.INHERIT);
        Process child = builder.start();
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (InputStream input = child.getInputStream()) {
            byte[] buffer = new byte[4096];
            int count;
            while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
        } finally {
            child.getOutputStream().close();
        }
        int code = child.waitFor();
        String reply = output.toString("UTF-8").trim();
        JSONObject json;
        try {
            json = new JSONObject(reply);
        } catch (Exception e) {
            throw new IllegalStateException("Vector CLI returned invalid JSON for " + Arrays.toString(arguments)
                    + " (exit " + code + "): " + reply, e);
        }
        if (code != 0 || !json.getBoolean("success"))
            throw new IllegalStateException("Vector " + Arrays.toString(arguments) + ": " + json.optString("error", reply));
        return json.get("data");
    }

    Map<String, Boolean> modules() throws Exception {
        JSONArray list = (JSONArray) command("modules", "ls");
        Map<String, Boolean> result = new LinkedHashMap<>();
        for (int i = 0; i < list.length(); i++) {
            JSONObject row = list.getJSONObject(i);
            String state = row.getString("STATUS");
            if (!state.equals("enabled") && !state.equals("disabled"))
                throw new IllegalStateException("Unexpected Vector module status: " + state);
            result.put(row.getString("PACKAGE"), state.equals("enabled"));
        }
        return result;
    }

    private TreeSet<String> ownerScope(String module) throws Exception {
        TreeSet<String> result = new TreeSet<>();
        JSONArray list = (JSONArray) command("scope", "ls", module);
        for (int i = 0; i < list.length(); i++) {
            JSONObject row = list.getJSONObject(i);
            if (row.getInt("USER_ID") == 0) result.add(row.getString("APP_PACKAGE"));
        }
        return result;
    }

    private static final class State {
        final boolean enabled;
        final TreeSet<String> scope;
        State(boolean enabled, TreeSet<String> scope) { this.enabled = enabled; this.scope = scope; }
        State(JSONObject obj) throws Exception {
            enabled = obj.getBoolean("state_exists") && obj.getInt("enabled") == 1;
            scope = CameraLspSetup.scopeSet(obj.getJSONArray("scopes"));
        }
        JSONObject json() throws Exception {
            return new JSONObject().put("state_exists", true).put("enabled", enabled ? 1 : 0)
                    .put("scopes", new JSONArray(scope));
        }
        boolean same(State other) { return enabled == other.enabled && scope.equals(other.scope); }
    }

    private State wanted(int i) {
        return new State(true, new TreeSet<>(Arrays.asList(CameraLspSetup.SCOPES[i])));
    }

    private State current(String module, Map<String, Boolean> list) throws Exception {
        Boolean enabled = list.get(module);
        if (enabled == null) throw new IllegalStateException("Vector has not discovered " + module);
        return new State(enabled, ownerScope(module));
    }

    private void enabled(String module, boolean value) throws Exception {
        JSONObject result = (JSONObject) command("modules", value ? "enable" : "disable", module);
        if (result.getJSONArray("Failed").length() != 0 || !Boolean.valueOf(value).equals(modules().get(module)))
            throw new IllegalStateException("Vector enabled-state readback failed: " + module);
    }

    private void scopeDiff(String action, String module, TreeSet<String> from, TreeSet<String> exclude) throws Exception {
        List<String> args = new ArrayList<>(Arrays.asList("scope", action, module));
        for (String pkg : from) if (!exclude.contains(pkg)) args.add(pkg + "/0");
        if (args.size() > 3) command(args.toArray(new String[0]));
    }

    private void set(String module, State target) throws Exception {
        State old = current(module, modules());
        if (target.same(old)) return;
        if (!target.scope.equals(old.scope)) {
            scopeDiff("add", module, target.scope, old.scope);
            scopeDiff("rm", module, old.scope, target.scope);
            if (!ownerScope(module).equals(target.scope))
                throw new IllegalStateException("Vector scope readback failed: " + module);
        }
        // Vector scope add can enable the module. Always read the resulting switch.
        if (!Boolean.valueOf(target.enabled).equals(modules().get(module))) enabled(module, target.enabled);
    }

    private static JSONObject read(File path) throws Exception {
        JSONObject obj = new JSONObject(new String(new AtomicFile(path).readFully(), StandardCharsets.UTF_8));
        if (obj.getInt("format") != 1) throw new IllegalStateException("Unsupported backup: " + path);
        return obj;
    }

    private void write(JSONObject obj) throws Exception {
        File parent = backup.getParentFile();
        if (!parent.isDirectory() && !parent.mkdirs()) throw new IllegalStateException("Cannot create " + parent);
        AtomicFile file = new AtomicFile(backup);
        FileOutputStream stream = file.startWrite();
        try {
            stream.write(obj.toString(2).getBytes(StandardCharsets.UTF_8));
            file.finishWrite(stream);
        } catch (Throwable failure) {
            file.failWrite(stream);
            throw failure;
        }
    }

    Map<String, Boolean> installedModules() throws Exception {
        // Package-install broadcasts and Vector's package scan run asynchronously.
        Map<String, Boolean> list = modules();
        long end = System.nanoTime() + 15_000_000_000L;
        while (!list.keySet().containsAll(Arrays.asList(MODULES)) && System.nanoTime() < end) {
            Thread.sleep(500);
            list = modules();
        }
        return list;
    }

    private void apply() throws Exception {
        Map<String, Boolean> list = installedModules();
        Map<String, State> previous = new LinkedHashMap<>();
        JSONObject original = backup.isFile() ? read(backup)
                : legacy.isFile() ? read(legacy) : new JSONObject().put("format", 1);
        for (String module : MODULES) {
            State now = current(module, list);
            previous.put(module, now);
            if (!original.has(module)) original.put(module, now.json());
            new State(original.getJSONObject(module));
        }
        Boolean classic = list.get(CLASSIC);
        if (classic != null && !original.has(CLASSIC)) original.put(CLASSIC, classic);
        write(original);

        List<String> touched = new ArrayList<>();
        boolean classicTouched = false;
        try {
            for (int i = 0; i < MODULES.length; i++) {
                if (!previous.get(MODULES[i]).same(wanted(i))) {
                    touched.add(MODULES[i]);
                    set(MODULES[i], wanted(i));
                }
            }
            if (Boolean.TRUE.equals(classic)) { classicTouched = true; enabled(CLASSIC, false); }
        } catch (Exception failure) {
            if (classicTouched) {
                try { enabled(CLASSIC, true); } catch (Exception e) { failure.addSuppressed(e); }
            }
            Collections.reverse(touched);
            for (String module : touched) {
                try { set(module, previous.get(module)); } catch (Exception e) { failure.addSuppressed(e); }
            }
            throw failure;
        }
        System.out.println("Vector verified the three modules and their owner scopes");
    }

    private void restore() throws Exception {
        File source = backup.isFile() ? backup : legacy;
        if (!source.isFile()) return;
        JSONObject original = read(source);
        Map<String, Boolean> list = modules();
        boolean skipped = false;
        for (int i = 0; i < MODULES.length; i++) {
            String module = MODULES[i];
            if (!original.has(module)) continue;
            State old = new State(original.getJSONObject(module));
            if (!list.containsKey(module)) continue;
            State now = current(module, list);
            if (now.same(old)) continue;
            if (!now.same(wanted(i))) {
                System.out.println("Preserved later user changes: " + module);
                skipped = true;
                continue;
            }
            try {
                set(module, old);
            } catch (Exception failure) {
                // Restore the pre-attempt state so a later restore can still recognize it.
                try { set(module, now); } catch (Exception e) { failure.addSuppressed(e); }
                throw failure;
            }
        }
        if (original.has(CLASSIC) && original.getBoolean(CLASSIC) && Boolean.FALSE.equals(list.get(CLASSIC)))
            enabled(CLASSIC, true);
        if (!skipped && source.equals(backup)) new AtomicFile(backup).delete();
    }

    private void phoenix(String operation, String[] names) throws Exception {
        List<String> allowed = Arrays.asList(CameraLspSetup.PHOENIX);
        Map<String, Boolean> list = modules();
        if (operation.equals("phoenix-list")) {
            for (String name : allowed) if (Boolean.TRUE.equals(list.get(name))) System.out.println(name);
            return;
        }
        if (!allowed.containsAll(Arrays.asList(names))) throw new IllegalArgumentException("Unexpected Phoenix module");
        boolean value = operation.equals("phoenix-restore");
        List<String> changed = new ArrayList<>();
        try {
            for (String name : new java.util.LinkedHashSet<>(Arrays.asList(names))) {
                if (!Boolean.valueOf(!value).equals(list.get(name))) continue;
                changed.add(name);
                enabled(name, value);
            }
        } catch (Exception failure) {
            for (String name : changed) {
                try { enabled(name, !value); } catch (Exception e) { failure.addSuppressed(e); }
            }
            throw failure;
        }
        for (String name : changed) System.out.println(name);
    }

    void run(String[] args) throws Exception {
        switch (args[0]) {
            case "check":
                JSONObject status = (JSONObject) command("status");
                modules();
                System.out.println("Vector " + status.getString("Framework Version") + " CLI ready");
                break;
            case "apply":
                if (args.length != 4) throw new IllegalArgumentException("Expected installed M3, LiveMotion and Compat paths");
                for (int i = 1; i < args.length; i++)
                    if (!new File(args[i]).isFile()) throw new IllegalArgumentException("Missing installed APK: " + args[i]);
                apply();
                break;
            case "restore": restore(); break;
            case "phoenix-list": case "phoenix-disable": case "phoenix-restore":
                phoenix(args[0], Arrays.copyOfRange(args, 1, args.length)); break;
            default: throw new IllegalArgumentException("Unknown operation: " + args[0]);
        }
    }

    public static void main(String[] args) {
        try {
            new CameraVectorSetup(CameraLspSetup.BACKUP.getParentFile()).run(args);
        } catch (Exception e) {
            e.printStackTrace(System.err);
            System.exit(1);
        }
    }
}
