import com.aurora.camera.compat.editor.abi250.Dex250;
import com.aurora.camera.compat.editor.abi250.Dex250.Index;
import com.aurora.camera.compat.editor.abi250.Dex250.Method;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

final class DirectorCaptureBindings {
    static void emit(Index dex) throws IOException {
        var key = DirectorBindings.find(dex,"Lr2/","(I)Ljava/lang/String;","pref_camera_cinemaster_lens",false);
        var models = dex.clazz(key.owner).methods.stream().filter(m -> m.descriptor.startsWith("(I)"+key.owner.substring(0,key.owner.length()-1)+"$")).toList();
        List<Method> menus=new ArrayList<>();
        for(Method m:models) if(m.strings().containsAll(List.of("ultra","wide","tele"))) menus.add(m);
        if(menus.size()!=1)throw new IOException("Director native lens model: "+menus.size());
        DirectorBindings.emit("LENS_MODEL", menus.get(0));
        var switchMethods=dex.clazz("LR6/C0;").methods.stream().filter(m->m.descriptor.equals("("+key.owner+"IZ)V")).toList();
        if(switchMethods.size()!=1)throw new IOException("Director lens switch: "+switchMethods.size());
        DirectorBindings.emit("SWITCH_LENS",switchMethods.get(0));
        DirectorBindings.emit("CAMERAS",DirectorBindings.find(dex,"Lv6/",null,"713cbe9a17066c22a56256b83efec5c29c3539cb1e44e2869930fb4d6b8feb44",true));
        DirectorBindings.emit("LENS_CLICK",DirectorBindings.find(dex,"LH4/","(II)V","onClick(): current zoom ratio index = ",false));
        DirectorBindings.emit("CAN_CLICK",DirectorBindings.find(dex,"LH4/","()Z","isInteractive: is smart composition completed state",false));
        DirectorBindings.emit("REFRESH_ZOOM",DirectorBindings.find(dex,"LH4/","(IZ)V","Illegal zoom ratio: ",false));
        String zoom=dex.clazz("Lj9/e;").superType;
        System.out.println("DIRECTOR_ZOOM_BASE\t"+DirectorBindings.binary(dex.clazz(zoom).superType));
        Method initialize=paired(dex,zoom,"(I)F","687840de03257c18950236c13bba7d54fe5497afe4bf7531a343726617dc60c9","eab0c3ca834e7b841d18fd822ffcc909813a0563b2e6f9a8ff2c1737e68704a0");
        DirectorBindings.emit("INITIAL_ZOOM",initialize);
        DirectorBindings.emit("LENS_RATIOS",paired(dex,"Lcom/android/camera/data/data/","(I)[F","2fa2ff65b29ed7b5b6e8f06d427c5b92f8d99f0474d511b8a461a3772ee3b601","a849192e2de8ad511432b11d6e31597a31eaa55118b6d10955b476b29aec7198"));
        String camera="Lcom/android/camera/features/mode/cinemaster/CinemasterModule;";
        while (dex.clazz(camera)!=null && dex.clazz(camera).methods.stream().noneMatch(m->m.name.equals("getActualCameraId")&&m.descriptor.equals("()I")))camera=dex.clazz(camera).superType;
        if (dex.clazz(camera)==null)throw new IOException("Director actual physical ID");
        System.out.println("DIRECTOR_CAMERA_MODULE\t"+DirectorBindings.binary(camera));
    }
    static Method paired(Index dex,String prefix,String signature,String oldBody,String newBody)throws IOException {
        List<Method> hits=new ArrayList<>();
        for(var cl:dex.classes.values())if(cl.name.startsWith(prefix))for(Method m:cl.methods)if(m.descriptor.equals(signature)){
            String hash=m.fingerprint();if(hash.equals(oldBody)||hash.equals(newBody))hits.add(m);
        }
        if(hits.size()!=1)throw new IOException("Director method "+prefix+signature+": "+hits.size());
        return hits.get(0);
    }
}
