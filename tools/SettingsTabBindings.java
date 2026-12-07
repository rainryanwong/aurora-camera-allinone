import com.aurora.camera.compat.editor.abi250.Dex250;
import com.aurora.camera.compat.editor.abi250.Dex250.Clazz;
import com.aurora.camera.compat.editor.abi250.Dex250.Field;
import com.aurora.camera.compat.editor.abi250.Dex250.Method;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** Follow the stock settings activity's own advanced-tab entry and ActionBar calls. */
public final class SettingsTabBindings {
    private static String binary(String descriptor) {
        return descriptor.substring(1, descriptor.length()-1).replace('/', '.');
    }

    private static <T> T only(List<T> values, String role) throws IOException {
        if (values.size() != 1) throw new IOException("Settings tab " + role + ": found " + values.size());
        return values.get(0);
    }

    private static void method(String role, Method m) {
        System.out.println("SETTINGS_" + role + "\t" + binary(m.owner) + "\t" + m.name);
    }

    public static void emit(Dex250.Index dex) throws IOException {
        Clazz activity = dex.clazz("Lcom/android/camera/CameraPreferenceActivity;");
        String advanced = "Lcom/android/camera/fragment/settings/CameraAdvancePreferenceFragment;";
        String common = "Lcom/android/camera/fragment/settings/CameraCommonPreferenceFragment;";
        List<Method> builders = new ArrayList<>();
        for (Method m : activity.methods) {
            if (!m.descriptor.equals("(Landroid/os/Bundle;)V")) continue;
            int[] code = m.code();
            for (int pc=0; pc<code.length; pc+=Dex250.width(code,pc))
                if (advanced.equals(m.typeAt(pc))) builders.add(m);
        }
        Method builder = only(builders, "builder");
        int[] code = builder.code();
        boolean betweenTabs = false;
        List<Field> flags = new ArrayList<>();
        List<Integer> titles = new ArrayList<>();
        List<Method> appendCalls = new ArrayList<>(), tabCalls = new ArrayList<>(), titleCalls = new ArrayList<>();
        for (int pc=0; pc<code.length; pc+=Dex250.width(code,pc)) {
            String type = builder.typeAt(pc);
            if (common.equals(type)) betweenTabs = true;
            if (advanced.equals(type)) betweenTabs = false;
            if (betweenTabs && (code[pc]&255)==0x63) flags.add(builder.fieldAt(pc));
            if (betweenTabs && (code[pc]&255)==0x14 && (code[pc+2]>>>8)==0x7f)
                titles.add(code[pc+1] | code[pc+2]<<16);
            Method callee = builder.methodAt(pc);
            if (callee==null) continue;
            String sig = callee.descriptor;
            if (sig.startsWith("(Landroid/os/Bundle;") && sig.endsWith("Ljava/lang/Class;Ljava/lang/String;)I"))
                appendCalls.add(callee);
            if (sig.startsWith("()Lmiuix/appcompat/internal/app/widget/")) tabCalls.add(callee);
            if (callee.owner.startsWith("Lmiuix/appcompat/internal/app/widget/") && sig.equals("(I)"+callee.owner))
                titleCalls.add(callee);
        }
        Method tab = only(tabCalls,"tab factory"), title = only(titleCalls,"set title");
        Method append = only(appendCalls,"append");
        if (!tab.descriptor.equals("()"+title.owner)) throw new IOException("Settings tab title owner changed");
        List<Method> implementations = new ArrayList<>();
        for (Clazz c : dex.classes.values()) {
            if (!c.name.startsWith("Lmiuix/appcompat/")) continue;
            for (Method m : c.methods) {
                if (m.codeOffset==0 || !m.name.equals(append.name) || !m.descriptor.equals(append.descriptor)) continue;
                for (Clazz parent=c; parent!=null; parent=dex.clazz(parent.superType))
                    if (parent.name.equals(append.owner)) { implementations.add(m); break; }
            }
        }
        method("BUILD",builder);
        method("APPEND",only(implementations,"concrete append"));
        method("TAB",tab);
        method("TITLE",title);
        String parameter = append.descriptor.substring("(Landroid/os/Bundle;".length(),append.descriptor.indexOf("Ljava/lang/Class;"));
        System.out.println("SETTINGS_TAB_TYPE\t"+binary(parameter));
        Field flag=only(flags,"stock tab visibility");
        System.out.println("SETTINGS_FLAG\t"+binary(flag.owner)+"\t"+flag.name);
        System.out.println("SETTINGS_TITLE_ID\t"+only(titles,"stock tab title resource"));
    }
}
