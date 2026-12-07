import com.aurora.camera.compat.editor.abi250.Dex250;
import com.aurora.camera.compat.editor.abi250.Dex250.*;
import java.io.IOException;
import java.util.*;

/** Follow the natural style component, style editor and its own dropdown callback. */
final class NaturalStyleBindings {
    static void emit(Index d)throws IOException{
        Clazz style=d.clazz("Lr2/m;");
        Method init=FilterPanelBindings.find(style,"native style input",m->m.descriptor.startsWith("(Lcom/android/camera/data/data/")&&m.descriptor.endsWith(";)V"));
        FilterWorkspaceBindings.method("NS_INIT",init);
        FilterPanelBindings.type("NS_INPUT",init.descriptor.substring(1,init.descriptor.indexOf(')')));
        FilterWorkspaceBindings.method("NS_ICON",FilterWorkspaceBindings.fingerprint(style,"2af5b7145ef6dd0ed4eea4ba8bb5f49cb8cc0b96282824c9be1120b06e0a7897"));
        Method repo=FilterPanelBindings.find(d.clazz("Lg2/a;"),"camera config repository",m->m.name.equals("a")&&m.descriptor.startsWith("()Lr2/"));
        FilterPanelBindings.type("NS_REPOSITORY",repo.descriptor.substring(2));
        List<Method> raw=new ArrayList<>(),ultra=new ArrayList<>(),editor=new ArrayList<>();
        for(Clazz c:d.classes.values()){
            if(c.name.startsWith("Lcom/android/camera/data/data/"))for(Method m:c.methods){
                if(m.descriptor.equals("(I)Z")&&m.fingerprint().equals("8da97de3ebf63d63adb083660804d3ae1fa1f783291cc5b9cbbf4b5b12d72b8e") && FilterWorkspaceBindings.called(m).stream().anyMatch(n->n.owner.equals("Lr2/U;")&&n.name.equals("isSwitchOn")))raw.add(m);
                if(m.descriptor.equals("(ILl9/g;)Z")&&m.fingerprint().equals("c6ef6131a2d580e1e7971c5e7b9a28979742d0fb5479c6a583621e821e62db7f") && FilterWorkspaceBindings.called(m).stream().anyMatch(n->n.owner.equals("Lr2/U;")&&n.descriptor.equals("(I)Z")))ultra.add(m);
            }
            if(c.name.startsWith("Lu2/"))for(Method m:c.methods)
                if(m.descriptor.startsWith("("+c.name+"Ljava/util/List;"+style.name+")Lgv/"))editor.add(m);
        }
        FilterWorkspaceBindings.method("NS_RAW",FilterWorkspaceBindings.one(raw,"professional RAW"));
        FilterWorkspaceBindings.method("NS_ULTRA",FilterWorkspaceBindings.one(ultra,"professional UltraRAW"));
        Method item=FilterWorkspaceBindings.one(editor,"style editor item");FilterWorkspaceBindings.method("NS_EDITOR",item);
        FilterPanelBindings.type("NS_UNIT",item.descriptor.substring(item.descriptor.indexOf(')')+1));
        Clazz menu=d.clazz("Lcom/android/camera/fragment/top/secondmenu/CvTypeSecondMenu;");
        List<Method> observers=new ArrayList<>();
        for(Method m:menu.methods)for(Method callee:FilterWorkspaceBindings.called(m)){
            if(!callee.name.equals("<init>")||!callee.descriptor.equals("(Ljava/lang/Object;I)V"))continue;
            for(Method callback:d.clazz(callee.owner).methods)
                if(callback.name.equals("invoke")&&callback.descriptor.equals("(Ljava/lang/Object;)Ljava/lang/Object;")
                  && FilterWorkspaceBindings.called(callback).stream().anyMatch(n->n.owner.equals(style.name)&&n.name.equals("getComponentValue")))observers.add(callback);
        }
        FilterWorkspaceBindings.method("NS_DROPDOWN",FilterWorkspaceBindings.one(observers,"observe style dropdown"));
    }
}
