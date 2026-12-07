import com.aurora.camera.compat.editor.abi250.Dex250;
import com.aurora.camera.compat.editor.abi250.Dex250.*;
import java.io.IOException;
import java.util.*;

final class MirrorBindings {
    private static final String MIRROR="Lcom/android/camera/features/mode/cosmeticmirror/CosmeticMirrorModule;";
    static void emit(Index dex) throws IOException {
        var entry=dex.clazz(MIRROR.replace("Module;", "ModuleEntry;"));
        var devices = new ArrayList<Clazz>();
        for (var m:entry.methods) if (m.name.equals("getModuleDevice")) {
            int[] code=m.code();
            for(int pc=0;pc<code.length;pc+=Dex250.width(code,pc))
                if((code[pc]&255)==0x22) devices.add(dex.clazz(m.typeAt(pc)));
        }
        if(devices.size()!=1) throw new IOException("Missing cosmetic mirror device");
        List<Method> sessions=new ArrayList<>(), readers=new ArrayList<>(), savers=new ArrayList<>();
        for(var m:devices.get(0).methods) if(m.descriptor.matches("\\(L[^;]+;\\)I")) {
            var code=m.code();
            if(code.length==4 && (code[0]&255)==0x14 && code[1]==0x900a && code[2]==0 && (code[3]&255)==0x0f) sessions.add(m);
        }
        for(var c:dex.classes.values()) for(var m:c.methods) {
            if(m.name.equals("onImageAvailable") && m.descriptor.equals("(Landroid/media/ImageReader;)V")
                    && m.strings().containsAll(List.of("GLImageUtil","ScreenshotRenderer"))) readers.add(m);
            if(m.descriptor.equals("([BIIILandroid/graphics/ColorSpace;)V") && c.fields.stream()
                    .filter(f->f.type.equals(MIRROR)).count()==1) savers.add(m);
        }
        for(var pair:Map.of("SESSION",sessions,"READER",readers,"SAVE",savers).entrySet()){
            if(pair.getValue().size()!=1) throw new IOException("Cosmetic mirror "+pair.getKey()+" matches "+pair.getValue().size());
            Method m=pair.getValue().get(0); System.out.println("MIRROR_"+pair.getKey()+"\t"+binary(m.owner)+"\t"+m.name);
        }
        Method s=sessions.get(0);
        System.out.println("MIRROR_SESSION_ARG\t"+binary(s.descriptor.substring(1,s.descriptor.indexOf(')'))));
        System.out.println("MIRROR_FIELD\t"+dex.clazz(savers.get(0).owner).fields.stream().filter(f->f.type.equals(MIRROR)).findFirst().get().name);
    }
    private static String binary(String desc){return desc.substring(1,desc.length()-1).replace('/','.');}
}
