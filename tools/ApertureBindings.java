import com.aurora.camera.compat.editor.abi250.Dex250;
import com.aurora.camera.compat.editor.abi250.Dex250.Index;
import com.aurora.camera.compat.editor.abi250.Dex250.Method;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

final class ApertureBindings {
    static void emit(Index dex)throws IOException{
        Method label=DirectorBindings.find(dex,"LR4/v;","(IZ)Ljava/lang/String;","b470409b50bcbc1f87b2be1f61caf66825c2e3fcb018ab9d5b163b2b3199f5e8",true);
        literal("TITLE",label.code(),25,0x7f14);
        String panel=owner(dex,"LQ4/","integerDataWrap");
        String manager=owner(dex,"LU1/","onApertureActionUpdate(): newValue = ");
        String renderer=owner(dex,"LQ4/","componentData");
        type("ROW_RENDERER",renderer);type("SELECTOR",owner(dex,"LQ4/","ManualSelector(view="));
        type("EXPOSURE_EI",owner(dex,"Lr2/","ComponentManuallyEI"));
        type("EXPOSURE_EV",owner(dex,"Lr2/","ComponentManuallyEV"));
        String asd=owner(dex,"Ls6/","ApertureAutoUpdateAsd");type("ASD",asd);
        var ctor=dex.clazz(asd).methods.stream().filter(m->m.name.equals("<init>")&&m.descriptor.startsWith("(LU1/")).findFirst().orElseThrow();
        type("ASD_MANAGER",ctor.descriptor.substring(1,ctor.descriptor.indexOf(')')));
        String workspace=owner(dex,"LU9/","ManualWorkspace");type("WORKSPACE",workspace);
        Method load=dex.clazz(workspace).methods.stream().filter(m->m.name.equals("P")&&m.descriptor.contains("Lio/reactivex/functions/d;")).findFirst().orElseThrow();
        type("WORKSPACE_FRAGMENT",load.descriptor.substring(2,load.descriptor.indexOf(';')+1));
        Method setup=dex.clazz("Lv2/k;").methods.stream().filter(m->m.name.equals("N")&&m.descriptor.startsWith("(Lcom/android/camera/data/data/")).findFirst().orElseThrow();
        type("INIT_ARGUMENT",setup.descriptor.substring(1,setup.descriptor.indexOf(')')));
        var discrete=dex.clazz("LR4/v;").methods.stream().filter(m->m.name.equals("<init>")&&m.descriptor.startsWith("(Landroid/content/Context;Lcom/android/camera/data/data/c;I")).findFirst().orElseThrow();
        type("SLIDE_CALLBACK",discrete.descriptor.substring(discrete.descriptor.indexOf(";I")+2,discrete.descriptor.indexOf(')')));
        type("SELECTED_DATA",owner(dex,"LR4/","<set-?>"));
        String dropdown = DirectorBindings.find(dex,"Lp5/","()Z","317f9809d88f6eb196cea920fa66c6d6fa44b81eb377937bde6fd79eb00063c0",true).owner;
        method(dex,"COMPONENT_APPLY","Lv2/k;","(ILjava/lang/String;)V",
                "bcca665635ee1deb98ecf3a411a96f21509299ab6d1148013b08b47b9a67db06", "bcca665635ee1deb98ecf3a411a96f21509299ab6d1148013b08b47b9a67db06");
        method(dex,"EXPAND_MENU",dropdown,"(Lcom/android/camera/data/data/c;Lb5/i;II)V",
                "8d154febfd8cfa1c1bd0955fd94da5995ab927a362292e2851ace93318a86855", "61d9681731464bee643ec746e1e85b9e91d2c5cf6809862df597a5d09b5cfa83");
        method(dex,"DISPLAY","Lv2/k;","(I)Ljava/lang/String;",
                "b6c5d69585da596565126cc31dea7478ab83ce4b42cdaff7918bc3e934d64bab", "b6c5d69585da596565126cc31dea7478ab83ce4b42cdaff7918bc3e934d64bab");
        method(dex,"PROTOCOL_APPLY","LR6/C0;","(ILjava/lang/String;Ljava/lang/String;)V",
                "0b56d3da1ecfbbc344205ce7ff08726031c21b140a2e9338dc9607096b5fd5f6", "0b56d3da1ecfbbc344205ce7ff08726031c21b140a2e9338dc9607096b5fd5f6");
        method(dex,"ACTIVE","Lcom/android/camera/data/data/","(I)Z",
                "5b76661e5d06745738d24de7406ef73575baed7fb92754a5dc63b86eeffaaf4a", "5b76661e5d06745738d24de7406ef73575baed7fb92754a5dc63b86eeffaaf4a");
        method(dex,"SLIDER_TITLE","LQ4/v;","(Z)V",
                "99497154dc37417b5934f2e3d306822f5d93818e38b7303004ceb212244b4bdc", "ff4e23a5638530a40d7a125a93620a60d96604a748bf00608465bfdac1308e77");
        method(dex,"CREATE_SLIDER","LQ4/v;","(Lcom/android/camera/data/data/c;)V",
                "ffdca217a863e1994416bb29cd21ea794be5921084cb45ebf448f15d87e41789", "ddb28cd5b0b035d3a984b88ae0c0802b0c808026bde914694e7c831a20f0333a");
        method(dex,"PANEL_CHANGE",panel,"(Lcom/android/camera/data/data/c;Ljava/lang/String;Ljava/lang/String;ZII)V",
                "95b7ebe95c3b700ec846b3e715d6e1f6a16465985faa2854279c0a60d96c88d3", "5816052b9a97ab93e50ae00f556736445afde25dd5e56f81f3278b56ed6a93a4");
        method(dex,"SLIDER_CHANGE","LQ4/v;","(Lcom/android/camera/data/data/c;Ljava/lang/String;Ljava/lang/String;ZII)V",
                "24eb6e127a18c9a4b0c42f2d96cacca514af24554d8ccc7900429935dcbb835c", "3c271f4e560727ddc2771ec6b21b0050d53d7cf548e4f40d20befc35715b0502");
        method(dex,"CLICK_GUARD",panel,"(Lcom/android/camera/data/data/c;)Z",
                "b04a5a92864da2ce69a14b5c27e81b387f462e82a75dd3a5a84f7791421ae914", "7a9f6463fa3c315548177c448d1866c8118d2cc09e4a6d53d9afa42e43c2cbe1");
        method(dex,"RESET_PARAMETERS",panel,null,
                "eab0980e42ae06822d0acbc1a34a51d4630dd67d87b7f7dbfa2364915b8d597b", "e6f15148b95b021833b1d66c3c0771cd0156b4c1167a4af4d0f5f99e2b788861");
        method(dex,"RESET_STATE",panel,"()V",
                "455251abc8338a7591a07732234539dc5bfff091c122b9d850b8c5520ccb8d42", "eaaaa9e1979ac4a059a17b3a8d0fc65707a9cc025e4c6c3226f2972617e9b136");
        method(dex,"UPDATE_RESET",panel,"(Z)V",
                "c9ce37808d343748e026e7682186df5bb657429a9a4e39e271bbbb682478d723", "c9ce37808d343748e026e7682186df5bb657429a9a4e39e271bbbb682478d723");
        method(dex,"MODIFIED",panel,"()Z",
                "8046de2078c34760ef5c35f5174ce9ed08c637aa1d5f0a3c83ade58c7c9a26f7", "e9cfa556345223f495cd1d3f933523a72c7b52b8dd25ddd47fe3a57c7f7f5b34");
        method(dex,"MANAGER_APPLY",manager,"()V",
                "cb2246ccc602cb35d1ea1b883b7b7b09bc55250b52ff75793f86f0950fde8a65", "cb2246ccc602cb35d1ea1b883b7b7b09bc55250b52ff75793f86f0950fde8a65");
        method(dex,"MANAGER_UPDATE",manager,"(F)Z",
                "abd05875fd7b56f0e52fe4bcda776e050d103c08a898930fb9246c83f005db57", "1874a90e11b8ca0d20fad3eedc085f8de9a720273647a7dfd4fb48130b20873a");
        method(dex,"FONT","Lr9/f;","()Ljava/lang/String;",
                "095679383669d45690799b6a10a4afb7f9c81b45ff39e0e6bab499ae526f9f8e", "095679383669d45690799b6a10a4afb7f9c81b45ff39e0e6bab499ae526f9f8e");
        method(dex,"RESOLVE_MANAGER",manager,"()V",
                "87db8d4b10ee2f6d8d80c8e2f9bfd953db3225b3fc40c7faf0ef4d61f6fa6974", "87db8d4b10ee2f6d8d80c8e2f9bfd953db3225b3fc40c7faf0ef4d61f6fa6974");
        method(dex,"REFRESH_ROWS",panel,"(I)V",
                "4b5b7e7a55a58de94ae6e6105470a6ef4ca5ac6974f29a5e9aad92eb769399d2", "20bcf184d58b7e457b3964354e5407059bad76955962d3be095368ef23eaa89a");
        Method reset=dex.clazz(panel).methods.stream().filter(m->m.descriptor.startsWith("(ILU9/")&&m.descriptor.endsWith(";)V")).findFirst().orElseThrow();
        type("WORKSPACE_ITEM",reset.descriptor.substring(2,reset.descriptor.indexOf(')')));
        String aperture="Lv2/k;";
        List<Method> selectors=dex.clazz(aperture).methods.stream().filter(m->m.descriptor.equals("(Lv2/k;I)Z")).toList();
        if(selectors.size()!=2)throw new IOException("Aperture mode predicates: "+selectors.size());
        role("MODE_FIRST",selectors.get(0));role("MODE_SECOND",selectors.get(1));
        field("SUPPORTED",DirectorBindings.find(dex,aperture,"()Z","aac2a26c13038de81aa4dcdc0a6fa4ba41b2ff895a97b38f222b7ea59a998f49",true),0,"Z");
        Method effective=DirectorBindings.find(dex,aperture,"(I)F","1ea3bccab25b9f46da94433cd828c940820a41bcdeb26bffec34671eafac6194",true);
        field("SAT_SUPPORT",effective,21,"Z");field("PROFILE",effective,25,"I");
        field("AUTO_DISPLAY",DirectorBindings.find(dex,"LQ4/","(Landroid/graphics/Canvas;I)V","add3d0305e30c30a5fbf33b9ff7736ec20ceb30c8c154d5d5dc197f586ec7245",true),14,"Z");
        Method validate=dex.clazz(aperture).methods.stream().filter(m->m.name.equals("checkValueValid")&&m.descriptor.equals("(ILjava/lang/String;)Z")).findFirst().orElseThrow();
        field("ADJUSTABLE",validate,0,"Z");
        Method row=method(dex,"SELECTOR_ROWS","LQ4/","(Landroid/view/ViewGroup;)Ljava/util/ArrayList;",
                "c3fc941dadede84d021065c174bb9521cb3e45b107a2223472b97ca742bbff86","10e52c568aa365afaa7f3da3cbae8e3ac78bfee99963a7649c175548ab3fcb0f");
        int[] code=row.code(); literal("ROW_WIDTH",code,102,0x7f07);literal("ROW_TALL",code,303,0x7f07);
        literal("ROW_HEIGHT",code,307,0x7f07);literal("ROW_LAYOUT",code,345,0x7f0e);
    }
    private static String owner(Index dex,String prefix,String anchor)throws IOException{
        List<String> matches=new ArrayList<>();
        for(var c:dex.classes.values())if(c.name.startsWith(prefix))for(var m:c.methods)if(m.strings().contains(anchor)){matches.add(c.name);break;}
        if(matches.size()!=1)throw new IOException("Aperture "+anchor+": "+matches);
        return matches.get(0);
    }
    private static Method method(Index dex,String role,String prefix,String desc,String oldBody,String newBody)throws IOException{
        List<Method> matches=new ArrayList<>();
        for(var c:dex.classes.values())if(c.name.startsWith(prefix))for(Method m:c.methods)if(desc==null||m.descriptor.equals(desc)){
            String body=m.fingerprint();if(body.equals(oldBody)||body.equals(newBody))matches.add(m);
        }
        if(matches.size()!=1)throw new IOException("Aperture "+role+": "+matches.size());
        Method m=matches.get(0);role(role,m);return m;
    }
    private static void field(String role,Method method,int pc,String expected)throws IOException{
        var f=method.fieldAt(pc);if(f==null||!f.owner.equals("Lv2/k;")||!f.type.equals(expected))throw new IOException("Aperture "+role+" native state");
        System.out.println("AP_"+role+"\t"+f.name);
    }
    private static void literal(String role,int[]code,int pc,int group)throws IOException{
        if((code[pc]&255)!=0x14||code[pc+2]!=group)throw new IOException("Aperture "+role+" native layout");
        System.out.println("AP_"+role+"\t"+(code[pc+1]|code[pc+2]<<16));
    }
    private static void role(String role,Method m){System.out.println("AP_"+role+"\t"+DirectorBindings.binary(m.owner)+"\t"+m.name);}
    private static void type(String role,String type){System.out.println("AP_"+role+"\t"+DirectorBindings.binary(type));}
}
