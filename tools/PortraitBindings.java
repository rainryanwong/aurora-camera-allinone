import com.aurora.camera.compat.editor.abi250.Dex250;
import com.aurora.camera.compat.editor.abi250.Dex250.Index;
import com.aurora.camera.compat.editor.abi250.Dex250.Method;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

final class PortraitBindings {
    private static Method body(Index dex,String owner,String...signatures)throws IOException{
        List<Method> matches=new ArrayList<>();
        for(Method m:dex.clazz(owner).methods)if(Arrays.asList(signatures).contains(m.fingerprint()))matches.add(m);
        if(matches.size()!=1)throw new IOException("Director portrait contract in "+owner+": "+matches.size());
        return matches.get(0);
    }
    static void emit(Index dex,Method landscape)throws IOException{
        String controls=landscape.descriptor.substring(landscape.descriptor.indexOf(')')+1);
        Method ctor=dex.clazz(controls).methods.stream().filter(m->m.name.equals("<init>")&&m.descriptor.startsWith("(Landroid/view/ViewGroup;ZL")).findFirst().orElseThrow();
        String config=ctor.descriptor.substring(ctor.descriptor.indexOf(";Z")+2,ctor.descriptor.indexOf(")"));
        System.out.println("DIRECTOR_CONTROL_PARAM\t"+DirectorBindings.binary(config));
        List<Integer> dims=new ArrayList<>();int[]code=ctor.code();
        for(int pc=0;pc<code.length;pc+=Dex250.width(code,pc))
            if((code[pc]&255)==0x14&&code[pc+2]==0x7f07)dims.add(code[pc+1]|code[pc+2]<<16);
        if(dims.size()!=3)throw new IOException("Native director control layout no longer uses the same three dimensions");
        System.out.println("DIRECTOR_CONTROL_GAP\t"+dims.get(0));System.out.println("DIRECTOR_SHUTTER_GAP\t"+dims.get(2));

        Method a=DirectorBindings.find(dex,"LX9/","(Landroid/view/View;)V","00:00:00",false);
        Method alerts=body(dex,a.owner,"c263cb2fe186ec1b5c462dd055794100e37f6cfa79f128a47258c8443d0551c8","2df47f3ae422660b6b918259459dce2b3d34392116fb891e74e84b051d53ac57");
        DirectorBindings.emit("PORTRAIT_ALERT",alerts);
        var field=dex.clazz(a.owner).fields.stream().filter(f->f.type.equals(controls)).toList();
        if(field.size()!=1)throw new IOException("Director control row field");
        System.out.println("DIRECTOR_ALERT_CONTROLS\t"+field.get(0).name);
        DirectorBindings.emit("THUMB_LAYOUT",DirectorBindings.find(dex,"Lz4/",null,"bcbbd68903edbaee3c1452e8376f199814eee99da3c83b2e10b49c38e4c54aad",true));
        var manual=DirectorBindings.find(dex,"LM9/","()Ljava/lang/String;","FragmentCineManually",false);
        DirectorBindings.emit("MANUAL_ROWS",body(dex,manual.owner,"1f15e138047ca898d9776b4e29e037178191762fd374bdfcdc855c4f8d118b52","eaf1ed935665a3965b9bec69b61dd8aa0add0156b94cfcf30a3120dfaa171ecc"));
        Method binding=body(dex,"LN9/c;","61e807e0a25a7a051933b028c72d7c19575f7765d5cbe1e3a0e6f38fd150864f","4893e39c085ff4fc97ce58a7376b77983e9772e2291e829da838047383cc8472");
        DirectorBindings.emit("BIND_MANUAL",binding);
        System.out.println("DIRECTOR_MANUAL_HOLDER\t"+DirectorBindings.binary(binding.descriptor.substring(1,binding.descriptor.indexOf(';')+1)));
        String[] roles={"WB","SHUTTER","ISO"},keys={"pref_camera_whitebalance_key_new","pref_qc_camera_exposuretime_key","pref_qc_camera_iso_key"};
        for(int i=0;i<keys.length;i++) {
            Method m=DirectorBindings.find(dex,"Lr2/","(I)Ljava/lang/String;",keys[i],false);
            DirectorBindings.emit(roles[i],m);
        }
        String fragment=dex.clazz(manual.owner).superType;
        while(dex.clazz(fragment)!=null && !dex.clazz(fragment).fields.stream().anyMatch(f->f.name.equals("mCurrentMode")&&f.type.equals("I")))
            fragment=dex.clazz(fragment).superType;
        if(dex.clazz(fragment)==null)throw new IOException("Missing camera fragment's active mode");
        System.out.println("DIRECTOR_FRAGMENT\t"+DirectorBindings.binary(fragment));
    }
}
