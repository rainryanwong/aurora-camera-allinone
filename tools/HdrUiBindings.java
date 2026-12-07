import com.aurora.camera.compat.editor.abi250.Dex250;
import com.aurora.camera.compat.editor.abi250.Dex250.Index;
import com.aurora.camera.compat.editor.abi250.Dex250.Method;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** Find the HDR menu/click consumers, including the popup used for an explicit selection. */
final class HdrUiBindings {
    private static Method one(List<Method> list,String name)throws IOException{
        if(list.size()!=1)throw new IOException(name+": "+list.size());
        return list.get(0);
    }
    private static void put(String key,Method m){ System.out.println("HDR_UI_"+key+"\t"+m.owner.substring(1,m.owner.length()-1).replace('/','.')+"\t"+m.name); }
    static void emit(Index dex)throws IOException{
        List<Method> clicks=new ArrayList<>(),menus=new ArrayList<>(),tops=new ArrayList<>();
        for(var c:dex.classes.values())if(c.name.startsWith("LX9/"))for(var m:c.methods){
            if(m.descriptor.equals("(Landroid/view/View;)V") && m.strings().contains("onHdrClick")) clicks.add(m);
            if(!m.name.equals("invoke")||!m.descriptor.equals("(Ljava/lang/Object;)Ljava/lang/Object;"))continue;
            if(m.fingerprint().equals("e91ce8f1d551a02b2e5f98582ecee0680192b3faa16f10daa51477d17a90d795"))menus.add(m);
            var arrays=new java.util.HashSet<String>();int[] code=m.code();
            for(int pc=0;pc<code.length;pc+=Dex250.width(code,pc)){
                Method call=m.methodAt(pc);
                if(call!=null && call.owner.equals("Lr2/A;") && call.descriptor.equals("()[I")) arrays.add(call.name);
            }
            if(arrays.size()==3)tops.add(m);
        }
        Method click=one(clicks,"HDR click");put("CLICK",click);put("TOP",one(tops,"HDR top"));put("MENU",one(menus,"HDR menu"));
        List<Method> alerts=new ArrayList<>();int[] code=click.code();
        for(int pc=0;pc<code.length;pc+=Dex250.width(code,pc)){
            Method call=click.methodAt(pc);
            if(call!=null && call.name.equals("<init>") && call.descriptor.equals("(IZ)V") && call.owner.startsWith("LX9/")){
                for(var m:dex.clazz(call.owner).methods)if(m.name.equals("accept")&&m.descriptor.equals("(Ljava/lang/Object;)V"))alerts.add(m);
            }
        }
        put("ALERT",one(alerts.stream().distinct().toList(),"HDR popup"));
    }
}
