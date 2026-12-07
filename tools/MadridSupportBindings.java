import com.aurora.camera.compat.editor.abi250.Dex250;
import com.aurora.camera.compat.editor.abi250.Dex250.Index;
import com.aurora.camera.compat.editor.abi250.Dex250.Method;
import java.io.IOException;
import java.util.*;

final class MadridSupportBindings {
    private final Index dex;
    MadridSupportBindings(Index dex) { this.dex=dex; }
    Method member(String owner,String name,String desc) throws IOException {
        var clazz=dex.clazz("L"+owner+";");
        if(clazz!=null) for(var m:clazz.methods) if(m.name.equals(name) && m.descriptor.equals(desc))return m;
        throw new IOException("Missing stock feature consumer "+owner+"."+name+desc);
    }
    private List<Method> calls(Method m,String desc,boolean device)throws IOException{
        var found=new ArrayList<Method>();int[] code=m.code();
        for(int pc=0;pc<code.length;pc+=Dex250.width(code,pc)){
            var target=m.methodAt(pc);
            if(target==null||!target.descriptor.equals(desc))continue;
            if(device ? (target.owner.length()>10 && !target.owner.contains("/")) : target.owner.equals("LPe/b;")) found.add(target);
        }
        return found;
    }
    String flag(Method m,String desc,int expected,int position)throws IOException{
        var items=calls(m,desc,true);
        if(items.size()!=expected)throw new IOException("Changed device feature calls "+m.id()+" "+items.size());
        return items.get(position).name;
    }
    static void emit(Index dex)throws IOException{
        var r=new MadridSupportBindings(dex);
        String mode="com/android/camera/features/mode/";
        var flags=new ArrayList<String>();
        flags.add(r.flag(r.member(mode+"shothelper/FriendModuleEntry","support","()Z"),"()Z",1,0));
        flags.add(r.flag(r.member("Pe/b","H1","()Z"),"()Z",2,1));
        flags.add(r.flag(r.member(mode+"moon/MoonModuleEntry","support","()Z"),"()Z",1,0));
        flags.add(r.flag(r.member("Pe/b","h2","()Z"),"()Z",2,0));
        flags.add(r.flag(r.member(mode+"aiwatermark/a","l","()Ljava/util/ArrayList;"),"()Z",1,0));
        flags.add(r.flag(CameraRole.find(dex,"Lcom/android/camera/data/data/","()Z",null,"pref_camera_video_tag_key"),"()Z",1,0));
        flags.add(r.flag(r.member("com/android/camera/fragment/settings/common/RetainCameraStatusFragment","addCurrentPreferences","()V"),"()Z",6,1));
        flags.add(r.flag(r.member("Pe/b","N","()Z"),"()Z",1,0));
        var privacy=new ArrayList<Method>();
        for(var c:dex.classes.values()) if(c.name.startsWith("LRn/")) for(var m:c.methods) if(m.descriptor.equals("()Ljava/util/List;")) {
            int[] code=m.code();
            for(int pc=0;pc<code.length;pc+=Dex250.width(code,pc)){
                var f=m.fieldAt(pc); if(f!=null && f.name.equals("popup_tip_privacy_watermark_edit")) {privacy.add(m);break;}
            }
        }
        if(privacy.size()!=1)throw new IOException("Privacy watermark mode UI");
        flags.add(r.flag(privacy.get(0),"()Z",1,0));
        System.out.println("MADRID_ENABLED\t"+String.join(",",flags));
        var pixel=dex.clazz("L"+mode+"pixel/PixelModuleEntry;").methods.stream().filter(m->m.name.equals("getModeItem")).findFirst().orElseThrow();
        System.out.println("MADRID_PIXEL_TITLE\t"+r.flag(pixel,"()Z",1,0));
        var reminder=r.member("com/android/camera/fragment/watermark/wmSettingV2/preference/WmReminderPreference","k0","()V");
        var configs=r.calls(reminder,"()I",false);
        if(configs.size()!=1)throw new IOException("Watermark reminder configuration");
        System.out.println("MADRID_WM_FAMILY\t"+r.flag(r.member("Pe/b",configs.get(0).name,"()I"),"()I",1,0));
        System.out.println("MADRID_FUN\t"+r.flag(r.member(mode+"fun/FunModuleEntry","support","()Z"),"()I",1,0));
        var vlog=r.member("com/xiaomi/microfilm/vlog/mode/VlogModuleEntry","support","()Z");
        System.out.println("MADRID_VLOG_FAMILY\t"+r.flag(vlog,"()I",1,0));
        System.out.println("MADRID_VLOG_ENABLED\t"+r.flag(vlog,"()Z",1,0));
    }
}
