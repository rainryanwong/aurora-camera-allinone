import com.aurora.camera.compat.editor.abi250.Dex250;
import com.aurora.camera.compat.editor.abi250.Dex250.*;
import java.io.IOException;
import java.util.*;

final class GalleryBindings {
    static void emit(Index dex)throws IOException {
        CameraRole.emit("WATERMARK_FILTER_TITLE", CameraRole.find(dex, "Lcom/xiaomi/camera/effect/EffectController;", "(Landroid/content/Context;I)Ljava/lang/String;", null));
        CameraRole.emit("WATERMARK_RENDER_FILTER", CameraRole.find(dex,"Lcom/xiaomi/cam/watermark/","(Ljava/lang/String;)V",null,"filterName","@filter="));
        CameraRole.emit("WATERMARK_RENDER_LENS", CameraRole.find(dex,"Lcom/xiaomi/cam/watermark/","(Ljava/lang/String;)V",null,"cvLensName","@type_leica_lens"));
        String preference="Lcom/android/camera/fragment/watermark/wmSettingV2/WmGalleryPreference;";
        var gallery=dex.clazz(preference);
        Method load=CameraRole.find(dex,"Lv5/","()V",null,"loadWatermarksAsync: cost time -> ","WmGalleryPreference");
        CameraRole.emit("WM_GALLERY_LOAD",load);
        var fk=dex.clazz(load.owner).fields.stream().filter(f->f.type.equals(preference)).toList();
        if(fk.size()!=1)throw new IOException("Ambiguous gallery loader owner");
        System.out.println("WM_GALLERY_LOAD_FIELD\t"+fk.get(0).name);
        Set<String> workers=new HashSet<>();
        for(var m:gallery.methods){
            int[] code=m.code();
            for(int pc=0;pc<code.length;pc+=Dex250.width(code,pc))if((code[pc]&255)==0x22)workers.add(m.typeAt(pc));
        }
        Map<String,Method> updates=new HashMap<>(); Set<String> fields=new HashSet<>();
        for(String owner:workers) {
            var type=dex.clazz(owner);
            if(type==null || !type.interfaces.contains("Ljava/lang/Runnable;"))continue;
            for(var m:type.methods)if(m.name.equals("run") && m.descriptor.equals("()V")){
                int[] code=m.code();
                for(int pc=0;pc<code.length;pc+=Dex250.width(code,pc)){
                    if((code[pc]&255)!=0x54)continue;
                    var f=m.fieldAt(pc);int next=pc+Dex250.width(code,pc);
                    if(next>=code.length || (code[next]&255)!=0x1f || !preference.equals(m.typeAt(next))
                            || ((code[pc]>>>8)&15)!=(code[next]>>>8) || !f.owner.equals(owner))continue;
                    updates.put(m.id(),m);fields.add(f.name);
                }
            }
        }
        if(updates.size()!=1 || fields.size()!=1)throw new IOException("Ambiguous gallery thumbnail update: "+updates.keySet()+" "+fields);
        CameraRole.emit("WM_GALLERY_UPDATE",updates.values().iterator().next());
        System.out.println("WM_GALLERY_UPDATE_FIELD\t"+fields.iterator().next());
        var contexts=gallery.fields.stream().filter(f->f.type.equals("Landroid/content/Context;")).toList();
        if(contexts.size()!=1)throw new IOException("Ambiguous gallery context");
        System.out.println("WM_GALLERY_CONTEXT\t"+contexts.get(0).name);
        var wm=gallery.fields.stream().filter(f->f.type.startsWith("LGg/")).toList();
        if(wm.size()!=1)throw new IOException("Ambiguous gallery watermark manager");
        System.out.println("WM_GALLERY_MANAGER\t"+wm.get(0).name);
    }
}
