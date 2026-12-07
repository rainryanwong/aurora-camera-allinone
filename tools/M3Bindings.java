import com.aurora.camera.compat.editor.abi250.Dex250;
import com.aurora.camera.compat.editor.abi250.Dex250.Clazz;
import com.aurora.camera.compat.editor.abi250.Dex250.Field;
import com.aurora.camera.compat.editor.abi250.Dex250.Index;
import com.aurora.camera.compat.editor.abi250.Dex250.Method;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Trace the original M3 card and main live preview pipeline in the stock camera. */
final class M3Bindings {
    private interface Match { boolean accepts(Method m) throws IOException; }

    private static Method one(List<Method> matches, String role) throws IOException {
        if (matches.size()!=1) throw new IOException("M3 "+role+" expected one match: "+matches.size());
        return matches.get(0);
    }

    private static Method find(Index dex, String prefix, Match filter, String role) throws IOException {
        List<Method> matches=new ArrayList<>();
        for (Clazz c:dex.classes.values()) if (c.name.startsWith(prefix))
            for (Method m:c.methods) if (filter.accepts(m)) matches.add(m);
        return one(matches,role);
    }

    private static List<Method> calls(Method m) throws IOException {
        List<Method> result=new ArrayList<>();
        int[] code=m.code();
        for(int pc=0;pc<code.length;pc+=Dex250.width(code,pc)){
            Method target=m.methodAt(pc);
            if(target!=null)result.add(target);
        }
        return result;
    }

    private static String binary(String owner){return owner.substring(1,owner.length()-1).replace('/','.');}
    private static void emit(String role, Method m){System.out.println("M3_"+role+"\t"+binary(m.owner)+"\t"+m.name);}
    private static void value(String role,String symbol){System.out.println("M3_"+role+"\t"+symbol);}

    static void emit(Index dex) throws IOException {
        Method legend=find(dex,"Lr2/",m->m.name.equals("getKey")&&m.strings().contains("pref_legendary_mode_key"),"legend setting");
        value("LEGEND",binary(legend.owner));
        Method click=find(dex,"Lc6/",m->m.name.equals("onClick")&&calls(m).stream().anyMatch(
                c->c.name.equals("getBindingAdapterPosition"))&&calls(m).stream().anyMatch(
                c->c.name.equals("notifyItemChanged")&&c.descriptor.equals("(ILjava/lang/Object;)V")),"legend card");
        emit("CARD",click);
        emit("BUSY",one(calls(click).stream().filter(c->c.descriptor.equals("()Z")&&c.owner.startsWith("LV6/")).toList(),"card busy query"));

        Method render=find(dex,"LIu/",m->m.descriptor.equals("(Z)V")&&m.strings().contains("PreviewRenderEngine")&&
                m.strings().stream().anyMatch(s->s.startsWith("Window Surface")&&s.endsWith("not yet available.")),"preview render");
        emit("RENDER",render);
        emit("ENGINE",find(dex,"LF8/",m->m.descriptor.equals("()"+render.owner)&&m.codeOffset!=0&&
                (m.flags&0x8)==0,"main preview getter"));
        Method swap=one(calls(render).stream().filter(c->c.owner.startsWith("LJu/")&&c.descriptor.equals("()V")).toList(),"swap preview buffers");
        emit("SWAP",swap);
        Method swapImpl=one(dex.clazz(swap.owner).methods.stream().filter(m->m.id().equals(swap.id())).toList(),"swap body");
        Map<String,Field> pair=new LinkedHashMap<>();
        int[] code=swapImpl.code();
        for(int pc=0;pc<code.length;pc+=Dex250.width(code,pc)){
            Field f=swapImpl.fieldAt(pc);
            if(f!=null&&f.owner.equals(swap.owner)&&(code[pc]&255)==0x54)pair.putIfAbsent(f.name,f);
        }
        if(pair.size()!=2)throw new IOException("M3 buffer swap expected two input/output reference reads");
        List<String> names=new ArrayList<>(pair.keySet());
        value("INPUT",names.get(0));value("OUTPUT",names.get(1));
        emit("RELEASE",find(dex,"LTu/",m->m.descriptor.equals("()V")&&m.strings().contains("PreviewRenderer")&&m.strings().contains("skip onDetach, this renderer already be detached"),"preview detach"));
        emit("METADATA",find(dex,"Ll9/",m->m.name.equals("onCaptureCompleted")&&m.strings().contains("preview for camera ")&&m.strings().contains("MiCamera2"),"preview result"));
    }
}
