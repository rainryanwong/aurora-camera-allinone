import com.aurora.camera.compat.editor.abi250.Dex250;
import com.aurora.camera.compat.editor.abi250.Dex250.Index;
import com.aurora.camera.compat.editor.abi250.Dex250.Method;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

final class VideoSettingsBindings {
    static void emit(Index dex) throws IOException {
        Method state=DirectorBindings.find(dex,"Lcom/android/camera/data/data/",null,"FucName videoTag  mode: ",false);
        print("STATE",state);
        String stateType=state.descriptor.substring(state.descriptor.indexOf(')')+1);
        System.out.println("VIDEO_SETTING_STATE_TYPE\t"+DirectorBindings.binary(stateType));
        String profile=dex.clazz("LPe/b;").fields.stream().filter(f->f.name.equals("e")).findFirst().orElseThrow().type;
        int[] code=state.code();
        List<Method> messages=new ArrayList<>(), gates=new ArrayList<>();
        for(int pc=0;pc<code.length;pc+=Dex250.width(code,pc)){
            Method m=state.methodAt(pc);
            if(m!=null&&m.descriptor.equals("(ILjava/lang/String;Ljava/lang/String;Z)Ljava/lang/String;"))messages.add(m);
            if(m!=null&&m.owner.equals(profile)&&m.descriptor.equals("()Z"))gates.add(m);
        }
        if(messages.size()!=1||gates.size()!=1)throw new IOException("Video tag state log/profile gate");
        print("STATE_LOG",messages.get(0));
        System.out.println("VIDEO_SETTING_PROFILE_GATE\t"+gates.get(0).name);
        Method summary=DirectorBindings.find(dex,"Lcom/android/camera/fragment/settings/","(Ljava/lang/String;)I","getMaxSupportQuality: Invalid preferece: ",false);
        print("SUMMARY",summary);
        Method front=DirectorCaptureBindings.paired(dex,"Lr4/","()Ljava/util/ArrayList;","2722947c4b97a6aac1a35b78f82bb8f72498a6cf901e3d9f76b4ba6111d6c478","59aef7738fec7134241073d577ea3dc10798c2faf741f5b400e236800a23fe8a");
        print("FRONT",front);
        Method tagLayout=DirectorBindings.find(dex,"Lp5/",null,"1664271e4751c5847e013bbce28b5464b4eef6b46d54c2c132e853d7c5c9bc57",true);
        int[] layout=tagLayout.code();
        if((layout[52]&255)!=0x14||layout[54]!=0x7f0b)throw new IOException("Original video tag container ID");
        System.out.println("VIDEO_SETTING_TAG_LAYOUT\t"+DirectorBindings.binary(tagLayout.owner));
        System.out.println("VIDEO_SETTING_TAG_CONTAINER_ID\t"+(layout[53]|layout[54]<<16));
    }
    private static void print(String role,Method m) { System.out.println("VIDEO_SETTING_"+role+"\t"+DirectorBindings.binary(m.owner)+"\t"+m.name); }
}
