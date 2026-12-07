import com.aurora.camera.compat.editor.abi250.Dex250;
import com.aurora.camera.compat.editor.abi250.Dex250.Index;
import com.aurora.camera.compat.editor.abi250.Dex250.Method;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** Discover the native director controls and their common alert layout. */
final class DirectorBindings {
    static Method find(Index dex,String prefix,String signature,String value,boolean hash) throws IOException {
        List<Method> matches=new ArrayList<>();
        for(var c:dex.classes.values())if(c.name.startsWith(prefix)) for(var m:c.methods) {
            if((signature==null||m.descriptor.equals(signature)) && (hash?m.fingerprint().equals(value):m.strings().contains(value)))matches.add(m);
        }
        if(matches.size()!=1)throw new IOException("Director role "+value+": "+matches.size());
        return matches.get(0);
    }
    static String binary(String descriptor) {return descriptor.substring(1,descriptor.length()-1).replace('/','.');}
    static void emit(String name,Method m){System.out.println("DIRECTOR_"+name+"\t"+binary(m.owner)+"\t"+m.name);}
    static void emit(Index dex,String apk)throws IOException,InterruptedException{
        VideoWatermarkBindings.emit(dex);
        VideoSettingsBindings.emit(dex);
        CinematicBindings.emit(dex);
        ApertureBindings.emit(dex);
        LensRouteBindings.emit(dex);
        GripControlBindings.emit(dex);
        RecordingBindings.emit(dex);
        DirectorMenuBindings.emit(dex);
        DirectorDisplayBindings.emit(dex);
        DirectorCaptureBindings.emit(dex);
        DirectorWheelBindings.emit(dex);
        Method layout=find(dex,"Lz4/",null,"d11f6e374439e905ac0333d2c65dd378885324d23ededcfed4718d4404fac08d",true);
        emit("LANDSCAPE",layout);
        PortraitBindings.emit(dex,layout);
        System.out.println("DIRECTOR_CONTROL_CLASS\t"+binary(layout.descriptor.substring(layout.descriptor.indexOf(')')+1)));
        Method mode=find(dex,"Lcom/android/camera/module/","(I)Z","764385bc899216762336a046987de4907c3b74d3bbb5cef9c06ddd23331fa76c",true);
        System.out.println("DIRECTOR_MODE_CLASS\t"+binary(mode.owner));
        emit("SELECTED",find(dex,"Lu2/","(I)I","pref_camera_mode_key_intent_",false));
        emit("MENU",find(dex,"Lu2/","(I)Ljava/util/List;","getTopBarData: ",false));
        emit("FLASH",find(dex,"Lr9/","(Lb5/j$a;Lr2/w;I)Lb5/j$a;","componentFlash",false));
        emit("ALERT",find(dex,"LX9/","(Landroid/view/View;)V","00:00:00",false));
        layout(dex,"FragmentTopAlert","ALERT_LAYOUT");
        LayoutResourceBindings.emit(apk,layout(dex,"FragmentCinemasterClient","MONITOR_LAYOUT"));
    }
    private static int layout(Index dex,String fragment,String role)throws IOException{
        Method common=find(dex,"L","()Ljava/lang/String;",fragment,false);
        Method id=dex.clazz(common.owner).methods.stream().filter(m->m.name.equals("getLayoutResourceId")&&m.descriptor.equals("()I")).findFirst().orElseThrow();
        int[] code=id.code();
        if(code.length!=4||(code[0]&255)!=0x14||(code[3]&255)!=0x0f||(code[2]&0xff00)!=0x7f00)
            throw new IOException("Director common top-alert layout contract");
        int value=code[1]|(code[2]<<16);
        System.out.println("DIRECTOR_"+role+"\t"+value);
        return value;
    }
}
