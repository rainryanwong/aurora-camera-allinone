import com.aurora.camera.compat.editor.abi250.Dex250;
import com.aurora.camera.compat.editor.abi250.Dex250.Index;
import com.aurora.camera.compat.editor.abi250.Dex250.Method;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

final class DirectorDisplayBindings {
    static void emit(Index dex) throws IOException {
        Method dispatch = named(dex, "DISPLAY_DISPATCH", "Lr6/", "(II)V", "configSuperNightVideo: targetValue=");
        body(dex, "DISPLAY_MODE", dispatch.owner, "()I", "cf2ec13d8b9d2b2dbed6b15647c94277d58d112c0c7a9f4e937c0d806a8b27d7");
        Method title = named(dex, "FILTER_TEXT", "Lcom/android/camera/fragment/", "(I)V", "setCloudItemText fail, pos is ");
        String filterParent = dex.clazz(title.owner).superType;
        body(dex, "FILTER_REMOVE_TITLE", filterParent, "(LR6/j0;I)V", "ffa13be55dd115f9a2893a6b74b8d96e53ad389f9da0660a3b93ed3cd3352bfa");
        Method audio = named(dex, "AUDIO_PANEL", "LF4/", "()Ljava/lang/String;", "FragmentAudioGain");
        List<String> audioPanels = new ArrayList<>();
        for (var type : dex.classes.values()) if (type.superType != null && type.superType.equals(audio.owner)) audioPanels.add(type.name);
        if (audioPanels.size() != 1) throw new IOException("Director audio type panel: " + audioPanels);
        type("AUDIO_TYPE", audioPanels.get(0));
        Method zoom = named(dex, "SHOW_ZOOM", "LH4/", "()V", "showZoomButton()");
        body(dex, "ZOOM_LAYOUT", zoom.owner, "(I)V", "def075d93b6484a6e42ca6d94664133ad14501b56670e7f1734390a426536483");
        calls(dex, "ZOOM_ANIMATE", zoom.owner, "(Z)V", "getItemBackgroundPadding", "setTranslationY");
        calls(dex, "ZOOM_RESET", zoom.owner, "()V", "requestLayout", "setRotation", "getChildAt");
        named(dex, "HIDE_WHEEL", "LH4/", "(IZZ)V", "toHideZoomPanel(): callingFrom = ");
        named(dex, "SIMPLE_DISPLAY", "Lcom/android/camera/data/data/", "()Z", "pref_pro_video_recording_simple");
        body(dex, "ALERT_FRAGMENT", "LX9/", null, "fb692c13f6956f262a6c30b3f909c318676736051afc7cb02ae8dad7b7477634");
        body(dex, "MENU_SHOWING", "Lp5/", "()Z", "317f9809d88f6eb196cea920fa66c6d6fa44b81eb377937bde6fd79eb00063c0");
        List<String> adapters=new ArrayList<>();
        for(var field:dex.clazz(title.owner).fields) if(field.type.startsWith("LP9/")) {
            var adapter=dex.clazz(field.type);
            if(adapter!=null && adapter.superType.startsWith("Lcom/android/camera/fragment/")) adapters.add(adapter.name);
        }
        if(adapters.size()!=1)throw new IOException("Director native filter strip adapter: "+adapters);
        String layout=dex.clazz(adapters.get(0)).superType;
        type("FILTER_ADAPTER",adapters.get(0)); type("FILTER_ADAPTER_LAYOUT",layout); type("FILTER_ADAPTER_DATA",dex.clazz(layout).superType);
        Method cards=DirectorBindings.find(dex,"Lcom/android/camera2/compat/theme/custom/mm/filter/MasterFilterSelectView;",null,
                "3aabfa00c3bfd464777b7dd29552cb456cf93c476b01e4ac9d74ce0a2f6f15d2",true);
        int[] code=cards.code();
        if((code[11]&255)!=0x14||code[13]!=0x7f07)throw new IOException("Director native filter card width");
        System.out.println("DIRECTOR_FILTER_CARD_SIZE\t"+(code[12]|code[13]<<16));
    }
    private static Method named(Index dex,String role,String owner,String signature,String text)throws IOException {
        Method m=DirectorBindings.find(dex,owner,signature,text,false);DirectorBindings.emit(role,m);return m;
    }
    private static void body(Index dex,String role,String owner,String signature,String hash)throws IOException {
        DirectorBindings.emit(role,DirectorBindings.find(dex,owner,signature,hash,true));
    }
    private static void calls(Index dex,String role,String owner,String signature,String... names)throws IOException {
        List<Method> hits=new ArrayList<>();
        for(Method m:dex.clazz(owner).methods)if(m.descriptor.equals(signature)){
            int[] code=m.code();List<String> called=new ArrayList<>();
            for(int pc=0;pc<code.length;pc+=Dex250.width(code,pc)){Method call=m.methodAt(pc);if(call!=null)called.add(call.name);}
            if(called.containsAll(List.of(names)))hits.add(m);
        }
        if(hits.size()!=1)throw new IOException("Director "+role+": "+hits.size());
        DirectorBindings.emit(role,hits.get(0));
    }
    private static void type(String role,String type) {System.out.println("DIRECTOR_"+role+"\t"+DirectorBindings.binary(type));}
}

