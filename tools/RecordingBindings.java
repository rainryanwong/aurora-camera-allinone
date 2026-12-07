import com.aurora.camera.compat.editor.abi250.Dex250;
import com.aurora.camera.compat.editor.abi250.Dex250.Index;
import com.aurora.camera.compat.editor.abi250.Dex250.Method;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

final class RecordingBindings {
    static void emit(Index dex)throws IOException {
        Method fps=DirectorBindings.find(dex,"LX9/","(Ljava/lang/String;)V","onVideoFpsClick: current fps:",false);
        Method res=DirectorBindings.find(dex,"LX9/","(Ljava/lang/String;)V","onTopAnimClick: current quality:",false);
        cycle(dex,"FPS",fps);
        cycle(dex,"RES",res);
        DirectorBindings.emit("ADAPTER",DirectorBindings.find(dex,"Lba/",null,"TopBarAdapter",false));
        DirectorBindings.emit("INFLATE",DirectorBindings.find(dex,"Lba/","(Landroid/view/ViewGroup;I)Landroid/view/View;","ae1ab0cc09215977935d129d978d11d539bf3def6899b315f0baecdce4079fbc",true));
        Method tag=DirectorBindings.find(dex,"Ly3/",null,"f3c1291f62970e4b82b9c3c0542785f5cac6113427a749b1ab9a3e7eaa7af21a",true);
        DirectorBindings.emit("TAG",tag);
        System.out.println("DIRECTOR_MANAGER\t"+DirectorBindings.binary(tag.descriptor.substring(1,tag.descriptor.indexOf(')'))));
    }
    private static void cycle(Index dex,String role,Method apply)throws IOException{
        List<Method> events=new ArrayList<>(),nexts=new ArrayList<>();
        for(Method m:dex.clazz(apply.owner).methods)if(m.descriptor.equals("(Landroid/view/View;)V")){
            int[] code=m.code();List<Method> readers=new ArrayList<>();boolean uses=false;
            for(int pc=0;pc<code.length;pc+=Dex250.width(code,pc)){
                Method call=m.methodAt(pc);
                if(call!=null&&call.id().equals(apply.id()))uses=true;
                if(call!=null&&call.owner.startsWith("Lr2/")&&call.descriptor.equals("(I)Ljava/lang/String;")
                        && !call.name.equals("getComponentValue"))readers.add(call);
            }
            if(uses&&readers.size()==1){events.add(m);nexts.add(readers.get(0));}
        }
        if(events.size()!=1)throw new IOException("Director "+role+" cycle: "+events.size());
        DirectorBindings.emit(role+"_APPLY",apply);DirectorBindings.emit(role+"_CLICK",events.get(0));DirectorBindings.emit(role+"_NEXT",nexts.get(0));
    }
}
