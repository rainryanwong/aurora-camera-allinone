import com.aurora.camera.compat.editor.abi250.Dex250;
import com.aurora.camera.compat.editor.abi250.Dex250.Index;
import com.aurora.camera.compat.editor.abi250.Dex250.Method;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

final class LensRouteBindings {
    static void emit(Index dex) throws IOException {
        Method outer=DirectorBindings.find(dex,"Lcom/android/camera/data/data/","(IZ)[F","getSupportedBackZoomOuterValues(): supportedZoomRatios = ",false);
        emit("ZOOM_STOPS",outer);
        emit("ZOOM_SOURCE",call(outer,outer.owner,"(I)[F"));
        emit("CROP_ON",call(outer,"Lv2/","(I)Z"));
        emit("CROP_TOKEN",call(outer,"Lcom/android/camera/data/data/","()Ljava/lang/String;"));
        emit("REAR",call(outer,"Lu2/","()Z"));
        emit("ZOOM_FEATURE",call(outer,"LPe/b;","()Z"));
        emit("RESTRICTION",call(outer,"Lv2/","()Z"));
        emit("ZOOM_ARRAY",call(outer,"LLr/","(Ljava/util/List;)[F"));
        var grips=dex.clazz("Lcom/android/camera/Camera;").fields.stream().filter(f->f.type.equals("LX5/d;")).toList();
        if(grips.size()!=1)throw new IOException("Camera zoom grip field "+grips.size());
        System.out.println("LENS_ROUTE_GRIP_FIELD\t"+grips.get(0).name);
        Method opening=DirectorBindings.find(dex,"LB2/","(IIZ)I","getActualOpenCameraId: #light tripartite. ",false);
        emit("OPEN",opening);
        Method auxiliary=call(opening,"Lcom/android/camera/module/","()Z");
        emit("MODULE_AUX",auxiliary);
        int[] openCode=opening.code();
        java.util.List<Method> calls=new java.util.ArrayList<>();
        for(int pc=0;pc<openCode.length;pc+=Dex250.width(openCode,pc)) {
            Method next=opening.methodAt(pc);
            if(next!=null)calls.add(next);
        }
        int pos=java.util.stream.IntStream.range(0,calls.size()).filter(i->calls.get(i).id().equals(auxiliary.id())).findFirst().orElseThrow();
        Method menu=calls.get(pos+2);
        if(!calls.get(pos+1).owner.startsWith("Lcom/android/camera/data/data/") || !menu.owner.startsWith("Lcom/android/camera/data/data/") || !menu.descriptor.equals("()Z"))
            throw new IOException("Camera auxiliary lens preference chain");
        emit("AUX_MODE",menu);
        emit("SELECTED",call(opening,outer.owner,"(I)F"));
        Method video=DirectorBindings.find(dex,"LB2/","(IIZ)I","Use main camera when 8KOpen",false);
        emit("VIDEO_ID",video);
        emit("EIGHT_K",call(outer,"Ll9/","(I)Z"));
        Method cameraSetup=DirectorBindings.find(dex,"Lcom/android/camera/Camera;",null,"updateZoomSegment: module = ",false);
        emit("SEGMENT_SETUP",cameraSetup);
        String helper=cameraSetup.descriptor.substring(1+"Lcom/android/camera/Camera;".length(),cameraSetup.descriptor.indexOf(')'));
        type("SETUP_ARG",Set.of(helper));
        Method base=DirectorBindings.find(dex,"Li9/",null,"switchCameraLens(): other->uw",false);
        emit("BASE_SWITCH",base);
        Method child=DirectorBindings.find(dex,"Lj9/",base.descriptor,"PortraitZoomManager",false);
        emit("PORTRAIT_SWITCH",child);
        emit("BOUNDS",call(base,base.owner,"()Ljava/util/List;"));
        emit("CAPABILITIES",call(base,"Lk6/","()Ll9/a;"));
        Method inherited=DirectorBindings.find(dex,"Lj9/r;","(IFF)Z","onInterceptZoomingEvent: unlockAEAF by toggle or slider bar button.",false);
        emit("INHERITED_ZOOM",inherited);
        Method capture=DirectorBindings.find(dex,"LH4/J;","()Z","964a414c7bfee8efbda14e1ef9b37f52ab99c4ef2eca280e8f1a12fb8ff0284a",true);
        emit("CAPTURE_BUSY",capture);
        Method intercept=DirectorBindings.find(dex,"Li9/","(IFF)Z","onInterceptZoomingEvent(): is in external flip switch zoom.",false);
        emit("VIDEO_GUARD_TYPE",call(intercept,"LV6/","()Z"));
        Method register=dex.clazz("Lcom/android/camera/Camera;").methods.stream().filter(m->m.name.equals("registerProtocol")).findFirst().orElseThrow();
        Set<String> protocols=new LinkedHashSet<>();
        int[] registration=register.code();
        for(int pc=0;pc<registration.length;pc+=Dex250.width(registration,pc)) {
            String protocol=register.typeAt(pc);
            if((registration[pc]&255)==0x1c && protocol!=null && protocol.startsWith("Lv8/"))protocols.add(protocol);
        }
        type("GRIP_PROTOCOL",protocols);
        Method init = DirectorBindings.find(dex, "Lr2/", "(IILl9/g;)V", "Unknown rearPixel index: ", false);
        emit("PIXEL_INIT", init);
        for (String token : new String[]{"REARx3","PIXEL_12_5","PIXEL_12"}) {
            emit("ROW_" + token.toUpperCase(java.util.Locale.ROOT),
                 DirectorBindings.find(dex,init.owner,"(Ljava/util/ArrayList;)V",token,false));
        }
        emit("SUPPORTS_SIZE", call(init,"Ll9/","(Ll9/g;Landroid/util/Size;)Z"));
        emit("SPECIAL_ON", call(init,"Lv2/","(I)Z"));
        emit("RUNNING_SPECIAL",call(init,"Lv2/","()Z"));
        emit("ICON",call(init,"LY6/","(Ljava/lang/String;Z)I"));
        emit("NEXT_ITEM",call(init,"LE1/","(Ljava/util/ArrayList;Lcom/android/camera/data/data/d;)Lcom/android/camera/data/data/d;"));
        emit("PLATFORM",call(init,"LSa/","()Z"));
        Set<String> special = new LinkedHashSet<>(), icons = new LinkedHashSet<>();
        int[] code = init.code();
        for(int pc=0;pc<code.length;pc+=Dex250.width(code,pc)){
            String type=init.typeAt(pc);
            if ((code[pc]&255)==0x1c && type!=null && type.startsWith("Lv2/")) special.add(type);
            var field=init.fieldAt(pc);
            if(field!=null && field.owner.startsWith("LY6/") && field.type.startsWith("LY6/")) icons.add(field.owner);
        }
        type("SPECIAL_TYPE",special);
        type("ICONS",icons);
    }

    static Method call(Method caller,String ownerPrefix,String descriptor) throws IOException {
        Map<String,Method> matches=new LinkedHashMap<>();
        int[] code=caller.code();
        for(int pc=0;pc<code.length;pc+=Dex250.width(code,pc)){
            Method m=caller.methodAt(pc);
            if(m!=null && m.owner.startsWith(ownerPrefix) && m.descriptor.equals(descriptor))matches.put(m.id(),m);
        }
        if(matches.size()!=1)throw new IOException("Lens route "+caller.id()+" -> "+ownerPrefix+descriptor+" "+matches.keySet());
        return matches.values().iterator().next();
    }
    static void emit(String role,Method method){
        System.out.println("LENS_ROUTE_"+role+"\t"+DirectorBindings.binary(method.owner)+"\t"+method.name);
    }
    static void type(String role,Set<String> types)throws IOException{
        if(types.size()!=1)throw new IOException("Lens route "+role+" "+types);
        System.out.println("LENS_ROUTE_"+role+"\t"+DirectorBindings.binary(types.iterator().next()));
    }
}
