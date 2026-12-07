import com.aurora.camera.compat.editor.abi250.Dex250;
import com.aurora.camera.compat.editor.abi250.Dex250.Index;
import com.aurora.camera.compat.editor.abi250.Dex250.Method;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class NightImagingBindings {
    private final Index dex;
    private final Map<String,String> names = new LinkedHashMap<>();
    private NightImagingBindings(Index dex) { this.dex=dex; }

    private Method find(String prefix,String name,String signature,String literal) throws IOException {
        List<Method> out=new ArrayList<>();
        for(var c:dex.classes.values()) if(c.name.startsWith(prefix)) for(Method m:c.methods) {
            if ((name==null||m.name.equals(name)) && (signature==null||signature.equals(m.descriptor))
                    && m.strings().contains(literal)) out.add(m);
        }
        if(out.size()!=1)throw new IOException("Night "+literal+": "+out.size()+" methods");
        return out.get(0);
    }
    private static String binary(String desc){return desc.substring(1,desc.length()-1).replace('/','.');}
    private void type(String old,String desc){ names.put(old,binary(desc)); }
    private void role(String oldType,String oldMethod,Method target){
        type(oldType,target.owner);
        names.put(binary(target.owner)+"#"+oldMethod+target.descriptor.substring(0,target.descriptor.indexOf(')')+1),target.name);
    }
    static void emit(Index dex)throws IOException {new NightImagingBindings(dex).emit();}
    private void emit()throws IOException {
        Method shine=find("Lv2/",null,null,"reInit simple mode");
        role("v2.m0","X",shine);
        type("v2.J0$a",shine.descriptor.substring(1,shine.descriptor.indexOf(')')));
        Method cloud=find("Lv2/",null,"(ILjava/util/Map;)V","7");
        role("v2.U","d",cloud);
        Method menu=find("Lu2/",null,"(Ljava/util/ArrayList;Z)V","initData: ");
        type("u2.y",menu.owner);
        Method config=find("LX9/",null,"(I)Lb5/i;","Illegal config item: ");
        role("X9.w5","E",config);
        String modeUi=dex.clazz("Lb4/a;").superType;
        type("y3.d",modeUi);
        var factory=dex.clazz(modeUi).fields.stream().filter(f->f.name.equals("f")&&f.type.startsWith("LZ4/")).findFirst()
                .orElseThrow(()->new IOException("Night floating control factory"));
        type("Z4.m",factory.type);

        Method picture=find("Lv2/",null,"(Ljava/lang/Object;)V","isSupportCustomVibrance facing = ");
        role("v2.j0","R",picture);
        int[] code=picture.code();
        List<Method> excludes=new ArrayList<>();
        for(int pc=0;pc<code.length;pc+=Dex250.width(code,pc)){
            Method m=picture.methodAt(pc);
            if(m!=null&&m.owner.startsWith("Lcom/android/camera/data/data/")&&m.name.equals("Z")&&m.descriptor.equals("()Z"))
                excludes.add(m);
        }
        if(excludes.size()!=1)throw new IOException("Night initialization gates: "+excludes.size());
        type("com.android.camera.data.data.x",excludes.get(0).owner);
        var prefix="pref_qc_camera_style_";
        String[] keys={"pref_camera_style_workspace_used_path_key",prefix+"tone_key",prefix+"color_tone_key",
                prefix+"color_temp_key",prefix+"texture_key",prefix+"vibrance_key",prefix+"vignette_key",
                prefix+"noise_key",prefix+"soft_light_key"};
        String[] owners={"r2.Z0","r2.f1","r2.t0","r2.r0","r2.d1","r2.h1","r2.j1","r2.R0","r2.X0"};
        for(int i=0;i<keys.length;i++) {
            Method m=find("Lr2/","getGeneralKey","(I)Ljava/lang/String;",keys[i]);
            type(owners[i],m.owner);
            if(i==1)type("r2.Y0",dex.clazz(m.owner).superType);
        }
        var repo=dex.clazz("Lg2/a;").methods.stream().filter(m->m.name.equals("g")&&m.descriptor.startsWith("()Lu2/")).findFirst()
                .orElseThrow(()->new IOException("Night global settings"));
        type("u2.Y",repo.descriptor.substring(2));
        var workspace=dex.clazz("Lcom/android/camera/features/mode/capture/d;").superType;
        type("U9.a",workspace);
        type("com.xiaomi.microfilm.vlog.vv.v",dex.clazz(workspace).superType);
        Method hdr=find("Lr2/",null,null,"bokeh hdr result = NULL!!!");
        type("com.android.camera.data.data.C",hdr.descriptor.substring(1,hdr.descriptor.indexOf(')')));
        Method photo=dex.clazz("Lcom/android/camera/features/mode/capture/CaptureModule;").methods.stream()
                .filter(m->m.name.equals("onRenderEngineCreate")).findFirst().orElseThrow();
        code=photo.code();
        for(int pc=0;pc<code.length;pc+=Dex250.width(code,pc)){
            Method m=photo.methodAt(pc);
            if(m!=null&&m.owner.startsWith("Lcom/android/camera/data/data/")&&m.descriptor.equals("()Z"))
                type("com.android.camera.data.data.F",m.owner);
        }
        List<Method> external=new ArrayList<>();
        for(var c:dex.classes.values()) if(c.name.startsWith("Lcom/android/camera/data/data/"))
            for(Method m:c.methods) if(m.name.equals("x0")&&m.descriptor.equals("()Z")
                    && m.fingerprint().equals("3483467116b96e36211f7c0fc4556ed81eace1023ea0fba09963d4d07470c17b")) external.add(m);
        if(external.size()!=1)throw new IOException("Night external screen: "+external.size());
        type("com.android.camera.data.data.i",external.get(0).owner);
        System.out.println("IMAGE_NIGHT_NAMES\t"+String.join(",",names.entrySet().stream().map(e->e.getKey()+"="+e.getValue()).toList()));
    }
}
