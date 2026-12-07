import com.aurora.camera.compat.editor.abi250.Dex250.Index;
import java.io.IOException;

final class GripControlBindings {
    static void emit(Index dex) throws IOException {
        var slider=DirectorBindings.find(dex,"LX5/","(IIZ)V","initZoomIndexForNonSATVideoSlider: ",false);
        var stops=LensRouteBindings.call(slider,"LX5/","(I)V");
        var sanitize=LensRouteBindings.call(stops,"Lcom/android/camera/data/data/","(Ljava/util/ArrayList;)V");
        var range=DirectorBindings.find(dex,"LW6/d;","()Landroid/util/Range;","42c8aa9ecdc9686011fdfd007fa38ce974404eeaf58104361f66b86f2de7eb23",true);
        DirectorBindings.emit("GRIP_SLIDER",slider);DirectorBindings.emit("GRIP_STOPS",stops);
        DirectorBindings.emit("GRIP_SANITIZE",sanitize);DirectorBindings.emit("GRIP_RANGE",range);
        java.util.List<com.aurora.camera.compat.editor.abi250.Dex250.Method> ringMethods=new java.util.ArrayList<>();
        for(var c:dex.classes.values())if(c.name.startsWith("Lr6/"))for(var m:c.methods)
            if(m.descriptor.matches("\\(ILcom/android/camera/module/[^;]+;ZZ\\)V") && m.strings().contains("camera_ring"))ringMethods.add(m);
        if(ringMethods.size()!=1)throw new IOException("Grip lens ring source "+ringMethods.size());
        var ring=ringMethods.get(0);
        var key=LensRouteBindings.call(ring,ring.owner,ring.descriptor);
        var constructors=new java.util.LinkedHashSet<String>();
        int[] code=key.code();
        for(int pc=0;pc<code.length;pc+=com.aurora.camera.compat.editor.abi250.Dex250.width(code,pc)){
            var m=key.methodAt(pc);if(m!=null && m.name.equals("<init>") && m.descriptor.startsWith("(FZZILr6/"))constructors.add(m.owner);
        }
        if(constructors.size()!=1)throw new IOException("Grip zoom ratio consumer "+constructors);
        var accept=dex.clazz(constructors.iterator().next()).methods.stream().filter(m->m.name.equals("accept")&&m.descriptor.equals("(Ljava/lang/Object;)V")).findFirst().orElseThrow();
        DirectorBindings.emit("GRIP_KEY_ZOOM",key);DirectorBindings.emit("GRIP_ACCEPT",accept);
        var ratioContract=LensRouteBindings.call(accept,"LR6/","(I)F");
        // The stock caller dispatches through an interface. Hook the actual grip slider.
        var ratio=dex.clazz(slider.owner).methods.stream()
                .filter(m->m.name.equals(ratioContract.name) && m.descriptor.equals(ratioContract.descriptor)
                        && m.codeOffset!=0)
                .findFirst().orElseThrow(()->new IOException("Grip slider has no concrete ratio reader"));
        DirectorBindings.emit("GRIP_RATIO",ratio);
        DirectorBindings.emit("GRIP_FEATURE",LensRouteBindings.call(accept,"LPe/","(I)Z"));
        var beauty=DirectorBindings.find(dex,"Lv2/",null,"reInit simple mode",false);
        DirectorBindings.emit("GRIP_BEAUTY_INIT",beauty);
        System.out.println("GRIP_BEAUTY_ARGUMENT\t"+DirectorBindings.binary(beauty.descriptor.substring(1,beauty.descriptor.indexOf(')'))));
        if(beauty.fieldAt(114)==null || !beauty.fieldAt(114).owner.equals("LPe/b;"))throw new IOException("Grip running beauty state");
        for(int pc:new int[]{112,128}){
            var field=beauty.fieldAt(pc);
            if(field==null||!field.owner.equals(beauty.owner)||!field.type.equals("Z"))throw new IOException("Grip running beauty flag");
            System.out.println((pc==112?"GRIP_BEAUTY_ENABLED":"GRIP_BEAUTY_WIDE")+'\t'+field.name);
        }
        var rows=DirectorBindings.find(dex,beauty.owner,"()Ljava/util/ArrayList;","actualAllItems is null",false);
        DirectorBindings.emit("GRIP_BEAUTY_ROWS",rows);
        java.util.List<com.aurora.camera.compat.editor.abi250.Dex250.Method> ready=new java.util.ArrayList<>();
        for(var m:dex.clazz(beauty.owner).methods)if(m.descriptor.equals("()Z") && m.fingerprint().equals("fc0b62db8bfec1800ed3688c94de05809b3894d646ecc3dd2b1506fac207f948")){
            int[] body=m.code();for(int pc=0;pc<body.length;pc+=com.aurora.camera.compat.editor.abi250.Dex250.width(body,pc)){
                var call=m.methodAt(pc);if(call!=null && call.id().equals(rows.id())){ready.add(m);break;}
            }
        }
        if(ready.size()!=1)throw new IOException("Grip current beauty rows "+ready.size());
        DirectorBindings.emit("GRIP_BEAUTY_READY",ready.get(0));
        DirectorBindings.emit("GRIP_BEAUTY_APPLY",DirectorMenuBindings.unique(dex,beauty.owner,"(ILjava/util/List;Ljava/lang/String;)V"));
        var streetInit=DirectorCaptureBindings.paired(dex,"Lr6/","()V","1c6be1054dfc396bffd768a603196ecba6fd07dbcf0cbb6a33b414efdb2870a1","ef507474ef0edfd30e25d78318da00a95ef41222cad5ca34e1f35f9c4f8adc18");
        DirectorBindings.emit("GRIP_STREET_INIT",streetInit);
        DirectorBindings.emit("GRIP_STREET_MODE",LensRouteBindings.call(streetInit,streetInit.owner,"()I"));
        var support=LensRouteBindings.call(streetInit,"Lr9/","()Z");
        var implementations=dex.classes.values().stream().filter(c->c.interfaces.contains(support.owner)).map(c->DirectorBindings.binary(c.name)).sorted().toList();
        if(implementations.size()!=2)throw new IOException("Grip street support "+implementations);
        System.out.println("GRIP_STREET_SUPPORT_A\t"+implementations.get(0));
        System.out.println("GRIP_STREET_SUPPORT_B\t"+implementations.get(1));
        var night=dex.clazz("Lb4/a;").methods.stream().filter(m->m.name.equals("l")&&m.descriptor.equals("()Ljava/util/ArrayList;")).findFirst().orElseThrow();
        DirectorBindings.emit("GRIP_NIGHT_APERTURE",LensRouteBindings.call(night,"LPe/b;","()V"));
        GripApertureBindings.emit(dex);
        String builder="Landroid/hardware/camera2/CaptureRequest$Builder;";
        var focus=DirectorBindings.find(dex,"Ll9/","(I)"+builder,"initFocusRequestBuilder: error caller for ",false);
        var request=LensRouteBindings.call(focus,focus.owner,"(I)"+builder);
        var role=DirectorBindings.find(dex,"Ll9/",null,"applyBokehRole ",false);
        var mode=DirectorBindings.find(dex,role.owner,role.descriptor,"applyBokehMode ",false);
        DirectorBindings.emit("GRIP_FOCUS_REQUEST",focus);
        DirectorBindings.emit("GRIP_REQUEST",request);
        DirectorBindings.emit("GRIP_BOKEH_ROLE",role);
        DirectorBindings.emit("GRIP_BOKEH_MODE",mode);
    }
}
