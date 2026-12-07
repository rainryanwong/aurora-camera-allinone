import com.aurora.camera.compat.editor.abi250.Dex250;
import com.aurora.camera.compat.editor.abi250.Dex250.Index;
import java.io.IOException;
import java.util.List;

final class DirectorWheelBindings {
    static void emit(Index dex) throws IOException {
        String video = dex.clazz("Lj9/e;").superType;
        String base = dex.clazz(video).superType;
        DirectorBindings.emit("WHEEL_START", DirectorCaptureBindings.paired(dex, "LH4/J;", "()V",
                "5260daf433289d7f6813bcece830e3d36380ad9ab064bbfce103004e44e672a4", "4246fbd9d521370a7c468db5369c855ad95bf14f98dd3f58dd6420915b8a73d5"));
        DirectorBindings.emit("WHEEL_ADAPTER", DirectorCaptureBindings.paired(dex, "LH4/J;", "()V",
                "e7db3f478abde81ef164120aa54cd3ab23bc263b67e169eec8de9436ac99850d", "33ddb19ea39ea5489039bce2322584e47fe7ad02fc2b96e66862909c2e41e425"));
        DirectorBindings.emit("WHEEL_COVER", DirectorCaptureBindings.paired(dex, "Lcom/android/camera/fragment/", "(IZZ)V",
                "76930cc3028cb88d26f8a5a1fcd485da6be5ac3dc476481317966787a21f8d2c", "1f8313869578389f00cbb5cd47257ba90adb842d8984247db243726db549f8f3"));
        DirectorBindings.emit("CONFIGURE_RANGE", DirectorCaptureBindings.paired(dex, base, "(II)Landroid/util/Range;",
                "656bc278a5d01cf1c890d01e421e12e15fbe310cdb32eae9ea9259fc21c69211", "e99528fc6c22772748dd146864cded2595cd5f97c8b2efa2ee7e6cbdd3703106"));
        DirectorBindings.emit("LENS_RANGE", DirectorCaptureBindings.paired(dex, base, "(II)Landroid/util/Range;",
                "593631f75684615ba93dbb397d1686e9755f36628c99c4ae7865cbd15cc4148e", "e8520a69f962fa0093914c25c05d55d277ecbda98790d32c82b2da63a9667cab"));
        DirectorBindings.emit("PHYSICAL_RANGE", DirectorCaptureBindings.paired(dex, base, "(I)Landroid/util/Range;",
                "a7811566fdd8ca36abc4ed1aa275b160f8f2124319f44ae01ffaea82fe165dd3", "647c26a3111fc3669025170e0660a130622bda52b8ea9b46f4294bee19184b79"));
        DirectorBindings.emit("PHYSICAL_PROFILE", DirectorCaptureBindings.paired(dex, base, "(IILl9/g;Z)Landroid/util/Range;",
                "8906a66e0329078a524e749c6e745d940b39a1487c5363006f3c177660e6b8f3", "89aac0dd3e89bcf01089566b1885644b958e80a1eea0e8985aff801269c83bfb"));
        DirectorBindings.emit("RECORDING_RANGE", DirectorCaptureBindings.paired(dex, base, "()Landroid/util/Range;",
                "2530af67e6614dbcf6bf64800a52e563cdbf7acee746657a21860f41eb7a313e", "d96196daaaf7415b7417ab02e91dc13ecaf1f765ad015de65481d33b84733567"));
        DirectorBindings.emit("RECORDING_MAX", DirectorCaptureBindings.paired(dex, base, "(Ll9/g;)F",
                "434460a1f2587b24bdebf0eb550cb3f2f8f4dad4f279313ba07daa5484583921", "434460a1f2587b24bdebf0eb550cb3f2f8f4dad4f279313ba07daa5484583921"));
        DirectorBindings.emit("RESTORED_RANGE", DirectorCaptureBindings.paired(dex, "Lj9/A;", "()Landroid/util/Range;",
                "0d085a25d8ff836060f41029be0e390b610aa7a18a0445a3f78180f38eb39db5", "26c2dd7825a924688da42b07fa7e9a83ca2e97e93156dafc5b5e881664dc9efa"));
        var background=dex.clazz("LH4/J;").methods.stream().filter(m->m.descriptor.startsWith("(LH4/J;Lv2/") && m.descriptor.endsWith(";LR6/O0;)V")).toList();
        if(background.size()!=1)throw new IOException("Director wheel background callback: "+background.size());
        DirectorBindings.emit("WHEEL_BACKGROUND",background.get(0));
        String type=background.get(0).descriptor.split(";")[1]+";";
        System.out.println("DIRECTOR_WHEEL_STATE\t"+DirectorBindings.binary(type));
        DirectorBindings.emit("ACTIVE_RANGE", DirectorBindings.find(dex,"LW6/d;","()Landroid/util/Range;","42c8aa9ecdc9686011fdfd007fa38ce974404eeaf58104361f66b86f2de7eb23",true));
        String lens=DirectorBindings.find(dex,"Lr2/","(I)Ljava/lang/String;","pref_camera_cinemaster_lens",false).owner;
        var readers=new java.util.ArrayList<Dex250.Method>();
        for(var c:dex.classes.values())if(c.name.startsWith("Lcom/android/camera/data/data/"))for(var m:c.methods)
            if(m.descriptor.equals("(I)Ljava/lang/String;") && m.fingerprint().equals("7def8a3e4afd236f97fc5460a633b9de28807d661b1804e2eae0df2df609be73")){
                int[] code=m.code();for(int pc=0;pc<code.length;pc+=Dex250.width(code,pc))if((code[pc]&255)==0x1c && lens.equals(m.typeAt(pc)))readers.add(m);
            }
        if(readers.size()!=1)throw new IOException("Director saved lens: "+readers.size());
        DirectorBindings.emit("SAVED_LENS",readers.get(0));
        DirectorBindings.emit("FOCAL_MAP",DirectorBindings.find(dex,"Lv2/",null,"initEquivalentFocalLength: mEquivalentFocalLengthValues=",false));
        var module=dex.clazz("Lcom/android/camera/module/VideoBase;").superType;
        while(dex.clazz(module)!=null) {
            var contracts=dex.clazz(module).interfaces.stream().filter(i->i.startsWith("Lcom/android/camera/module/") && i.lastIndexOf('/' )=="Lcom/android/camera/module".length() && dex.clazz(i)!=null &&
                    dex.clazz(i).methods.stream().anyMatch(m->m.name.equals("getCameraManager"))).toList();
            if(contracts.size()==1){System.out.println("DIRECTOR_MODULE_API\t"+DirectorBindings.binary(contracts.get(0)));return;}
            module=dex.clazz(module).superType;
        }
        throw new IOException("Director module camera manager");
    }
}

