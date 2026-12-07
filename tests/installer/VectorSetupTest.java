import org.json.JSONArray;
import org.json.JSONObject;
import java.io.File;
import java.nio.file.Files;
import java.util.*;

public class VectorSetupTest {
    static final String[] PKGS = CameraLspSetup.MODULES;
    static final String CLASSIC = CameraLspSetup.CLASSIC_STANDALONE;
    static final String PHOENIX = CameraLspSetup.PHOENIX[0];
    static final String FOREIGN = "user.other/10";
    static class Fixture extends CameraVectorSetup {
        final Map<String,Boolean> enabled = new TreeMap<>();
        final Map<String,Set<String>> scopes = new TreeMap<>();
        String ignoreNext;
        Fixture(File dir) {
            super(dir);
            for (String p : PKGS) {
                enabled.put(p,false);
                scopes.put(p,new TreeSet<>(Arrays.asList("prior.app/0", FOREIGN)));
            }
            enabled.put(CLASSIC,true);
            enabled.put(PHOENIX,true);
        }
        @Override Object command(String... a) throws Exception {
            String action = a.length > 1 ? a[0] + " " + a[1] : a[0];
            String pkg = a.length > 2 ? a[2] : "";
            boolean skip = (action + " " + pkg).equals(ignoreNext);
            if (skip) ignoreNext=null;
            JSONArray rows = new JSONArray();
            switch(action) {
                case "status": return new JSONObject().put("Framework Version","2.2");
                case "modules ls":
                    for (Map.Entry<String,Boolean> e: enabled.entrySet()) rows.put(new JSONObject()
                            .put("PACKAGE",e.getKey()).put("STATUS",e.getValue()?"enabled":"disabled"));
                    return rows;
                case "scope ls":
                    for(String p:scopes.get(pkg)){
                        String[] parts=p.split("/");
                        rows.put(new JSONObject().put("USER_ID",Integer.parseInt(parts[1])).put("APP_PACKAGE",parts[0]));
                    }
                    return rows;
                case "scope add": case "scope rm":
                    if (!skip) {
                        List<String> targets=Arrays.asList(a).subList(3,a.length);
                        if (action.equals("scope add")) { scopes.get(pkg).addAll(targets);enabled.put(pkg,true); }
                        else scopes.get(pkg).removeAll(targets);
                    }
                    return "success";
                case "modules enable": case "modules disable":
                    if (!skip) enabled.put(pkg,action.endsWith(" enable"));
                    return new JSONObject().put("Failed",new JSONArray());
                default: throw new AssertionError(action);
            }
        }
    }

    static void check(boolean condition, String description) {
        if (!condition) throw new AssertionError(description);
    }

    public static void main(String[] args) throws Exception {
        File dir = new File(args[0]); dir.mkdirs();
        File apk = new File(dir,"module.apk"); Files.createFile(apk.toPath());
        String[] apply = {"apply",apk.toString(),apk.toString(),apk.toString()};
        Fixture f = new Fixture(dir);
        f.run(new String[]{"check"});
        f.ignoreNext = "scope rm "+PKGS[1];
        boolean failed = false;
        try { f.run(apply); } catch(IllegalStateException e) { failed=true; }
        check(failed,"silent CLI failure must be detected");
        for(String p:PKGS) {
            check(!f.enabled.get(p),"enabled state rolled back");
            check(f.scopes.get(p).equals(new TreeSet<>(Arrays.asList("prior.app/0",FOREIGN))),"scopes rolled back");
        }
        f.run(apply);
        f.run(apply);
        for(int i=0;i<PKGS.length;i++){
            Set<String> expected=new TreeSet<>();
            expected.add(FOREIGN);
            for(String s:CameraLspSetup.SCOPES[i])expected.add(s+"/0");
            check(f.scopes.get(PKGS[i]).equals(expected),"full scope "+PKGS[i]);
            check(f.enabled.get(PKGS[i]),"enabled");
        }
        check(!f.enabled.get(CLASSIC),"classic disabled");
        f.run(new String[]{"phoenix-list"});
        f.run(new String[]{"phoenix-disable",PHOENIX});
        check(!f.enabled.get(PHOENIX),"phoenix disabled");
        f.run(new String[]{"phoenix-restore",PHOENIX});
        check(f.enabled.get(PHOENIX),"phoenix restored");
        f.ignoreNext = "modules disable "+PKGS[1];
        failed=false;
        try { f.run(new String[]{"restore"}); } catch(IllegalStateException e) { failed=true; }
        check(failed,"partial restore detected");
        f.scopes.get(PKGS[2]).add("user.later/0");
        f.run(new String[]{"restore"});
        check(f.enabled.get(CLASSIC),"classic restored");
        check(!f.enabled.get(PKGS[1]) && f.scopes.get(PKGS[1]).contains("prior.app/0"),"retry partial restore");
        check(f.scopes.get(PKGS[2]).contains("user.later/0"),"preserve user's later change");

        // A pre-CameraCompat backup had only the M3 and LiveMotion keys.
        File oldDir = new File(dir,"migration");oldDir.mkdirs();Fixture migrated=new Fixture(oldDir);
        JSONObject old=new JSONObject().put("format",1);
        for(int i=0;i<2;i++)old.put(PKGS[i],new JSONObject().put("state_exists",false)
                .put("scopes", new JSONArray(Arrays.asList("legacy.app"))));
        Files.write(new File(oldDir,"settings.before.json").toPath(),old.toString().getBytes("UTF-8"));
        migrated.run(apply);
        migrated.run(new String[]{"restore"});
        for(int i=0;i<2;i++)check(migrated.scopes.get(PKGS[i]).equals(new TreeSet<>(Arrays.asList("legacy.app/0",FOREIGN))),"legacy snapshot");
        check(migrated.scopes.get(PKGS[2]).contains("prior.app/0"),"new target snapshot");
        System.out.println("PASS Vector apply, restore, legacy migration, retry, rollback, Classic, Phoenix and non-owner scopes");
    }
}
