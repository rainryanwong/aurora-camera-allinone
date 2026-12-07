import com.aurora.camera.compat.editor.abi250.Dex250;
import com.aurora.camera.compat.editor.abi250.Dex250.Clazz;
import com.aurora.camera.compat.editor.abi250.Dex250.Index;
import java.io.IOException;
import java.util.TreeSet;

final class MeteringBindings {
    static boolean modeUi(Index dex, Clazz type) {
        if(type==null) return false;
        if(type.name.equals("Ly3/t;")) return true;
        for(String parent:type.interfaces) if(modeUi(dex,dex.clazz(parent))) return true;
        return modeUi(dex,dex.clazz(type.superType));
    }
    static void emit(Index dex) throws IOException {
        var providers=new TreeSet<String>();
        var modes = java.util.Set.of(162,163,168,173,175,225,256);
        var seen = new TreeSet<Integer>();
        var topProviders = new TreeSet<String>();
        var topModes = java.util.Set.of(162,180,171,175);
        for(var c:dex.classes.values()) {
            if(!modeUi(dex,c)) continue;
            for(var m:c.methods) if(m.name.equals("getModuleId") && m.descriptor.equals("()I")) {
                int[] code=m.code();
                if(code.length!=3 || (code[0]&255)!=0x13 || (code[2]&255)!=0x0f
                        || (code[0]>>>8)!=(code[2]>>>8)) continue;
                if(topModes.contains(code[1])) topProviders.add(CameraRole.binary(c.name));
                if(!modes.contains(code[1])) continue;
                seen.add(code[1]);
                for(Clazz parent=c; parent!=null; parent=dex.clazz(parent.superType)) {
                    var menu=parent.methods.stream().filter(n->n.name.equals("l") && n.descriptor.equals("()Ljava/util/ArrayList;")).findFirst();
                    if(menu.isPresent()) {providers.add(CameraRole.binary(parent.name)); break;}
                }
            }
        }
        if(!seen.equals(modes)) throw new IOException("Incomplete metering mode providers "+seen);
        System.out.println("TOP_CONTROL_PROVIDERS\t"+String.join(",",topProviders));
        System.out.println("METER_PROVIDERS\t"+String.join(",",providers));
        var key=CameraRole.find(dex,"Lr2/","(I)Ljava/lang/String;",null,"pref_camera_autoexposure_key","pref_cinemaster_autoexposure_key");
        System.out.println("METER_COMPONENT\t"+CameraRole.binary(key.owner));
        var selected=new java.util.ArrayList<Dex250.Method>();
        for(var c:dex.classes.values()) if(c.name.startsWith("Lcom/android/camera/data/data/"))
            for(var m:c.methods) if(m.descriptor.equals("()I")){
                int[] code=m.code();
                for(int pc=0;pc<code.length;pc+=Dex250.width(code,pc)) {
                    var f=m.fieldAt(pc); if(f!=null && f.name.equals("pref_camera_autoexposure_default")) {selected.add(m);break;}
                }
            }
        if(selected.size()!=1)throw new IOException("Ambiguous default metering reader");
        CameraRole.emit("METER_SELECTION",selected.get(0));
    }
}
