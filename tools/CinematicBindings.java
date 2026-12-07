import com.aurora.camera.compat.editor.abi250.Dex250;
import com.aurora.camera.compat.editor.abi250.Dex250.Index;
import com.aurora.camera.compat.editor.abi250.Dex250.Method;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

final class CinematicBindings {
    private static final String PACKAGE="Lcom/android/camera/features/mode/cinematic/";
    static void emit(Index dex)throws IOException{
        Method activate=DirectorBindings.find(dex,PACKAGE+"CinematicModule;","()V","MODE_CINEMATIC isDeparted",false);
        Method callback=used(activate,m->m.descriptor.startsWith("()LF8/"));
        role("MODULE_RENDER",callback);
        Method render=used(activate,m->m.owner.startsWith("LF8/") && m.descriptor.startsWith("(LKu/d;)"));
        role("RENDER",render);type("RENDER_RESULT",ret(render));
        Method consumer=used(activate,m->m.name.equals("<init>")&&(m.descriptor.equals("(F)V")||m.descriptor.equals("(FI)V")));
        type("ZOOM_INIT",consumer.owner);
        System.out.println("CINE_ZOOM_INIT_SELECTOR\t"+consumer.descriptor.equals("(FI)V"));
        Method src=used(activate,m->m.owner.equals("Lg2/a;")&&m.name.equals("j"));type("RUNNING",ret(src));
        Method previewTag=DirectorBindings.find(dex,"LE1/",null,"param is null or already exists, returning.",false);
        type("PREVIEW",previewTag.owner);type("DISPLAY",dex.clazz(previewTag.owner).superType);
        role("GET_PREVIEW",unique(dex,callback.owner,"()"+previewTag.owner));
        type("SUBJECT",DirectorBindings.find(dex,"Lc2/",null,"6b1470ad031f776922388f15896ab1a43ef63a1934bd98cca102402a84af59e9",true).owner);
        type("ASD",DirectorBindings.find(dex,"Ls6/","()Ljava/lang/String;","CinematicFocusMultipleASD",false).owner);
        type("OPTION",DirectorBindings.find(dex,"Lv2/","(I)Ljava/lang/String;","pref_cinematic_dolly_key",false).owner);
        type("RANGE",DirectorBindings.find(dex,"Lv2/","(I)Ljava/lang/String;","pref_cinematic_dolly_zoom_range",false).owner);
        type("SPEED",DirectorBindings.find(dex,"Lv2/","(I)Ljava/lang/String;","pref_cinematic_dolly_zoom_speed",false).owner);
        Method zoom=DirectorBindings.find(dex,PACKAGE,null,"startAutoZoom(): zoomSpeed = ",false);
        role("ZOOM_START",zoom);
        type("MENU",DirectorBindings.find(dex,PACKAGE,null,"25ad26dbd490d3158679defb33f69ce09796ececb76aceb879e22d573209eaba",true).owner);
        Method session=DirectorBindings.find(dex,PACKAGE,null,"2696f29e24d08ed046054e9e3e1ce00306aec1e816a819325eea40f0ec4ac1a7",true);
        type("SESSION",session.owner);type("BASE_SESSION",dex.clazz(session.owner).superType);
        Method config=dex.clazz(session.owner).methods.stream().filter(m->m.name.equals("r")&&m.descriptor.startsWith("(Lk6/")).findFirst().orElseThrow();
        String manager=config.descriptor.substring(1,config.descriptor.indexOf(')'));type("MANAGER",manager);
        Method managerData=dex.clazz(manager).methods.stream().filter(m->m.name.equals("K0")&&m.descriptor.startsWith("()Ll9/")).findFirst().orElseThrow();
        String data=ret(managerData);type("REQUEST_DATA",data);
        type("SESSION_TAGS",dex.clazz(data).fields.stream().filter(f->f.name.equals("b")).findFirst().orElseThrow().type);
        Method refresh=DirectorBindings.find(dex,PACKAGE,"()V","X - ",false);
        role("PANEL_REFRESH",refresh);
        Method click=DirectorBindings.find(dex,refresh.owner,"(Landroid/view/View;)V","ignore click due to doing action",false);
        List<Method> busy=calls(click).stream().filter(m->m.owner.startsWith("LV6/")&&m.descriptor.equals("()Z")).toList();
        if(busy.size()!=2)throw new IOException("Cinematic panel native busy gates: "+busy.size());
        role("BUSY_START",busy.get(0));role("BUSY_ACTION",busy.get(1));
        role("CURRENT_MODULE",unique(dex,DirectorBindings.find(dex,"Lr6/","(II)V","configSuperNightVideo: targetValue=",false).owner,"()Ljava/util/Optional;"));
        Method crop=DirectorBindings.find(dex,"L","(Landroid/graphics/Rect;Landroid/graphics/Rect;)F","toZoomRatio(): activeArraySize = ",false);
        role("CROP",crop);
        role("SENSOR_MATRIX",DirectorBindings.find(dex,crop.owner,"(Landroid/graphics/Matrix;Landroid/graphics/Rect;F)V","1cf9b8abaab310c1a737f7d60dbdf2a48ac5cb22e53221a5913525b635c5b161",true));
        role("SUBJECTS",unique(dex,"LR6/u0;","(Ljava/util/ArrayList;ZZ)V"));
        role("HINT",unique(dex,"LR6/m1;","(IILjava/lang/String;J)V"));
    }
    private static String ret(Method m){return m.descriptor.substring(m.descriptor.indexOf(')')+1);}
    private static List<Method> calls(Method m)throws IOException{
        List<Method> calls=new ArrayList<>();int[]code=m.code();
        for(int pc=0;pc<code.length;pc+=Dex250.width(code,pc)){Method call=m.methodAt(pc);if(call!=null)calls.add(call);}
        return calls;
    }
    private static Method used(Method m,Predicate<Method> predicate)throws IOException{
        var calls=calls(m).stream().filter(predicate).toList();
        if(calls.size()!=1)throw new IOException("Cinematic "+m.id()+" expected one native target; got "+calls.size());
        return calls.get(0);
    }
    private static Method unique(Index dex,String owner,String signature)throws IOException{
        var m=dex.clazz(owner).methods.stream().filter(v->v.descriptor.equals(signature)).toList();
        if(m.size()!=1)throw new IOException("Cinematic "+owner+signature+": "+m.size());
        return m.get(0);
    }
    private static void role(String role,Method m){System.out.println("CINE_"+role+"\t"+DirectorBindings.binary(m.owner)+"\t"+m.name);}
    private static void type(String role,String owner){System.out.println("CINE_"+role+"\t"+DirectorBindings.binary(owner));}
}


