import com.aurora.camera.compat.editor.abi250.Dex250.Clazz;
import com.aurora.camera.compat.editor.abi250.Dex250.Field;
import com.aurora.camera.compat.editor.abi250.Dex250.Index;
import com.aurora.camera.compat.editor.abi250.Dex250.Method;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** Follow native video filter initialization and strength lookup through their camera repositories. */
final class FilterVideoBindings {
    static Method invoked(Method caller, String owner, String signature) throws IOException {
        return FilterWorkspaceBindings.one(FilterWorkspaceBindings.called(caller).stream()
                .filter(m -> m.owner.equals(owner) && m.descriptor.equals(signature)).toList(), signature);
    }
    static void emit(Index dex) throws IOException {
        String video = dex.clazz("Lr2/F;").superType;
        String strength = dex.clazz("Lr2/u;").superType;
        Method init = FilterPanelBindings.find(dex.clazz(video),"initialize video filter",m ->
                m.descriptor.equals("(I)V") && FilterWorkspaceBindings.calls(m,"isSupportMode","(I)Z")
                && FilterWorkspaceBindings.calls(m,null,"(ILjava/util/Map;)V"));
        FilterWorkspaceBindings.method("FV_INIT",init);
        FilterWorkspaceBindings.method("FV_CLOUD",invoked(init,video,"(ILjava/util/Map;)V"));
        FilterWorkspaceBindings.method("FV_CATALOG",invoked(init,video,"(I)Ljava/util/ArrayList;"));
        List<Method> ids=new ArrayList<>(), degrees=new ArrayList<>(), logs=new ArrayList<>(), modes=new ArrayList<>();
        for (Clazz c:dex.classes.values()) {
            if (c.name.startsWith("Lcom/android/camera/data/data/")) {
                for (Method m:c.methods) {
                    if (m.descriptor.equals("()I") && FilterWorkspaceBindings.called(m).stream().filter(
                        n->n.owner.equals("Lr2/F;") && n.descriptor.equals("(I)Z")).count()==2) ids.add(m);
                    if (m.descriptor.equals("(II)I") && FilterWorkspaceBindings.called(m).stream().anyMatch(
                        n->n.owner.equals(strength)&&n.descriptor.equals("(II)Ljava/lang/String;"))) degrees.add(m);
                    if (m.descriptor.equals("(I)Z") && m.strings().containsAll(List.of(
                        "pref_camera_pro_video_log_format","pref_camera_pro_video_log_format_cinemaster"))) logs.add(m);
                }
            } else if(c.name.startsWith("Lcom/android/camera/module/") && c.fields.size()==1) {
                for(Method m:c.methods) if(m.descriptor.equals("(I)Z") && m.fingerprint().equals(
                    "764385bc899216762336a046987de4907c3b74d3bbb5cef9c06ddd23331fa76c")) modes.add(m);
            }
        }
        Method degree=FilterWorkspaceBindings.one(degrees,"native video filter strength");
        FilterWorkspaceBindings.method("FV_ID",FilterWorkspaceBindings.one(ids,"native video filter id"));
        FilterWorkspaceBindings.method("FV_DEGREE",degree);
        FilterWorkspaceBindings.method("FV_STRENGTH",invoked(degree,strength,"(II)Ljava/lang/String;"));
        FilterWorkspaceBindings.method("FV_LOG",FilterWorkspaceBindings.one(logs,"log video filter exclusion"));
        Method mode=FilterWorkspaceBindings.one(modes,"camera module selection");
        Field current=dex.clazz(mode.owner).fields.get(0);
        if(!current.type.equals("I") || (current.flags & 8)==0)throw new IOException("module selection field "+current.id());
        FilterPanelBindings.type("FV_MODE_OWNER",current.owner);
        FilterWorkspaceBindings.text("FV_MODE_FIELD",current.name);
    }
}
