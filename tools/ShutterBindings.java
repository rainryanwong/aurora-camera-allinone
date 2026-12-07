import com.aurora.camera.compat.editor.abi250.Dex250;
import com.aurora.camera.compat.editor.abi250.Dex250.Clazz;
import com.aurora.camera.compat.editor.abi250.Dex250.Index;
import com.aurora.camera.compat.editor.abi250.Dex250.Method;
import java.io.IOException;
import java.util.*;

final class ShutterBindings {
    private static String name(String s) { return s.substring(1,s.length()-1).replace('/','.'); }
    private static Method one(List<Method> list, String role) throws IOException {
        if (list.size()!=1) throw new IOException(role+" matches "+list.size());
        return list.get(0);
    }
    private static void print(String role, Method m) {
        System.out.println("SHUTTER_"+role+"\t"+name(m.owner)+"\t"+m.name);
    }
    static void emit(Index dex) throws IOException {
        CameraRole.emit("HEADPHONE_SOUND", CameraRole.find(dex, "LE1/", "()Z",
                "062fe583747da31cc7980786303c120426609e8141b76034f37f58e36843cf3a", "pref_camerasound_key"));
        CameraRole.emit("HEADPHONE_DISPATCH", CameraRole.find(dex, "LE1/", "(Ljava/lang/Object;)V", null,
                "E: play sound(soundId = ", "X: play sound(soundId = ", "MiuiCameraSound"));
        List<Method> selection=new ArrayList<>(), material=new ArrayList<>(), click=new ArrayList<>();
        for (var owner : dex.classes.values()) for (var m : owner.methods) {
            if (m.descriptor.equals("()Ljava/lang/String;") && m.strings().containsAll(List.of(
                    "pref_shutter_button_type_key","pref_legend_shutter_button_type_key","custom_shutter_default"))) selection.add(m);
            if (m.descriptor.startsWith("(Landroid/content/Context;Ljava/lang/String;L") && m.descriptor.endsWith(";)V") &&
                    m.strings().containsAll(List.of("custom_shutter_legendary","custom_shutter_equip_2","custom_shutter_grey"))) material.add(m);
            if (m.descriptor.equals("(IZZ)V") && m.strings().containsAll(List.of("pref_legend_shutter_button_type_key",
                    "pref_shutter_button_type_key","custom_shutter_custom4"))) click.add(m);
        }
        print("SELECT",one(selection,"shutter selection")); print("PAINT",one(material,"shutter material")); print("CLICK",one(click,"shutter choice"));
        var snap=dex.clazz("Lcom/android/camera/ui/CameraSnapView;");
        Method setup=one(snap.methods.stream().filter(m->m.name.equals("setParameters")&&m.descriptor.matches("\\(L[^;]+;\\)V")).toList(),"shutter parameters");
        System.out.println("SHUTTER_PARAMS\t"+name(setup.descriptor.substring(1,setup.descriptor.indexOf(')'))));
        // The stock editor asks each mode UI provider for its candidate menu. Limit installation to its declared implementations.
        var sample=dex.clazz("Lcom/android/camera/features/mode/equipstreet/a;");
        List<Clazz> contracts=new ArrayList<>();
        for (Clazz c=sample;c!=null;c=dex.clazz(c.superType)) for (String iface:c.interfaces) {
            Clazz type=dex.clazz(iface);
            if (type!=null && type.methods.stream().anyMatch(m->m.name.equals("l") &&
                    m.descriptor.equals("()Ljava/util/ArrayList;"))) contracts.add(type);
        }
        if(contracts.size()!=1) throw new IOException("Ambiguous mode UI menu interface");
        String contract=contracts.get(0).name;
        SortedSet<String> owners=new TreeSet<>();
        for (Clazz c:dex.classes.values()) {
            if(c.methods.stream().noneMatch(m->m.codeOffset!=0 && m.name.equals("l") && m.descriptor.equals("()Ljava/util/ArrayList;"))) continue;
            for(Clazz ancestor=c;ancestor!=null;ancestor=dex.clazz(ancestor.superType)) {
                if(ancestor.interfaces.contains(contract)) { owners.add(name(c.name)); break; }
            }
        }
        if(owners.isEmpty())throw new IOException("No mode UI menu providers");
        System.out.println("SHUTTER_PROVIDERS\t"+String.join(",",owners));
    }
}
