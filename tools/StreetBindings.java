import com.aurora.camera.compat.editor.abi250.Dex250;
import com.aurora.camera.compat.editor.abi250.Dex250.*;
import java.io.IOException;
import java.util.*;

/** Bind the equipment street fragment and the five real controls its native layout inflates. */
final class StreetBindings {
    static void emit(Index d)throws IOException{
        menuBlur(d);
        List<Method> backgrounds=new ArrayList<>(),depth=new ArrayList<>(),exposure=new ArrayList<>(),display=new ArrayList<>();
        for(Clazz c:d.classes.values()){
            if(c.name.startsWith("Lq4/")&&c.fields.stream().anyMatch(f->f.type.equals("Lr2/m;")))for(Method m:c.methods)
                if(m.name.equals("initView")&&m.descriptor.equals("(Landroid/view/View;)V"))backgrounds.add(m);
            if(c.name.startsWith("Lr2/"))for(Method m:c.methods){
                if(m.descriptor.equals("()V")&&m.strings().contains("com.xiaomi.sensor.info.depthOfField invalid ,used default value "))depth.add(m);
                if(m.name.equals("getKey")&&m.strings().contains("pref_qc_camera_street_exposure_value_key"))exposure.add(m);
            }
            if(c.name.startsWith("LK2/"))for(Method m:c.methods)if(m.descriptor.equals("(Landroid/content/Context;)V")&&m.strings().contains("initialize: default display is null"))display.add(m);
        }
        Method baseInit=FilterWorkspaceBindings.one(backgrounds,"street photo style panel");Clazz base=d.clazz(baseInit.owner);FilterPanelBindings.type("ST_BASE",base.name);
        Method depthMethod=FilterWorkspaceBindings.one(depth,"street depth-of-field read");FilterWorkspaceBindings.method("ST_DEPTH",depthMethod);
        FilterPanelBindings.type("ST_EV",FilterWorkspaceBindings.one(exposure,"street exposure preference").owner);
        FilterPanelBindings.type("ST_DISPLAY",FilterWorkspaceBindings.one(display,"native display metrics").owner);
        FilterWorkspaceBindings.method("ST_SUSPEND",FilterPanelBindings.find(base,"end of street transition",m->m.descriptor.equals("("+base.name+"ZI)V")));
        List<Clazz> panels=d.classes.values().stream().filter(c->base.name.equals(c.superType)&&c.methods.stream().anyMatch(m->m.name.equals("initView"))).toList();
        if(panels.size()!=1)throw new IOException("street control fragments "+panels.size());
        Clazz panel=panels.get(0);FilterPanelBindings.type("ST_PANEL",panel.name);
        Method init=FilterPanelBindings.find(panel,"street controls",m->m.name.equals("initView") && m.descriptor.equals("(Landroid/view/View;)V"));
        List<Field> controls=new ArrayList<>();int[] code=init.code();
        for(int pc=0;pc<code.length;pc+=Dex250.width(code,pc)){Field f=init.fieldAt(pc);
            if(f!=null&&(code[pc]&255)==0x5b&&f.owner.equals(panel.name))controls.add(f);
        }
        if(!controls.stream().map(f->f.type).toList().equals(List.of("Landroid/widget/TextView;","Landroid/widget/TextView;","Landroid/widget/TextView;","Landroid/widget/LinearLayout;","Landroid/widget/TextView;")))throw new IOException("street control view slots");
        for(int i=0;i<controls.size();i++)FilterWorkspaceBindings.text("ST_"+new String[]{"FOCUS","EXPOSURE","FILTER","CV","TITLE"}[i],controls.get(i).name);
        Method style=FilterPanelBindings.find(panel,"update street style title",m->m.descriptor.equals("()V")&&m.strings().contains("0")&&FilterWorkspaceBindings.calls(m,"setText","(I)V"));
        FilterWorkspaceBindings.method("ST_STYLE",style);List<Integer> titles=new ArrayList<>();int[] styles=style.code();
        for(int pc=0;pc<styles.length;pc+=Dex250.width(styles,pc))if((styles[pc]&255)==0x14){int value=styles[pc+1]|styles[pc+2]<<16;if(value>>>24==127)titles.add(value);}
        if(titles.size()!=2)throw new IOException("street style titles "+titles);
        FilterWorkspaceBindings.text("ST_ZERO_LABEL",String.valueOf(titles.get(0)));FilterWorkspaceBindings.text("ST_ONE_LABEL",String.valueOf(titles.get(1)));
        FilterWorkspaceBindings.method("ST_FOCUS_UPDATE",FilterWorkspaceBindings.fingerprint(panel,"2cb8cf867d7f826c87b73bd85d5b97e27503af781f9d27965324019658e3cc8c"));
        List<Method> updates=new ArrayList<>();for(Method m:panel.methods)if(m.descriptor.equals("()V")&&m.fingerprint().equals("3c479164d104f36073e179097d0a3624cf57f07e5e16b1707fd28e8f6b18bc5e"))updates.add(m);
        if(updates.size()!=2)throw new IOException("street UI update callbacks "+updates);
        FilterWorkspaceBindings.method("ST_UPDATE_A",updates.get(0));FilterWorkspaceBindings.method("ST_UPDATE_B",updates.get(1));
    }
    private static void menuBlur(Index dex) throws IOException {
        List<Method> backgrounds=new ArrayList<>();
        for(Clazz type:dex.classes.values()) {
            if(!type.name.startsWith("Lp5/"))continue;
            for(Method method:type.methods) {
                if(method.descriptor.equals("()V") && FilterWorkspaceBindings.calls(method,"setBlurRadius","(I)V")
                        && FilterWorkspaceBindings.calls(method,"setEnableBlur","(Z)V"))backgrounds.add(method);
            }
        }
        Method background=FilterWorkspaceBindings.one(backgrounds,"primary menu material");
        List<Method> exclusions=new ArrayList<>();
        int[] code=background.code();
        for(int pc=0;pc<code.length;pc+=Dex250.width(code,pc)){
            Method call=background.methodAt(pc);
            if(call==null || !call.descriptor.equals("()Z") || (code[pc]&255)!=0x71
                    || (code[pc+3]&255)!=0x0a || (code[pc+4]&255)!=0x39)continue;
            int fixed=pc+4+(short)code[pc+5];
            if(fixed<=pc+6 || fixed+3>=code.length)continue;
            Field view=background.fieldAt(fixed);
            Method enable=background.methodAt(fixed+3);
            if(view!=null && view.type.equals("Lcom/xiaomi/camera/ui/blur/BlurBackgroundView;")
                    && enable!=null && enable.owner.equals(view.type) && enable.name.equals("setEnableBlur")
                    && enable.descriptor.equals("(Z)V"))exclusions.add(call);
        }
        FilterWorkspaceBindings.method("ST_MENU_MATERIAL",background);
        FilterWorkspaceBindings.method("ST_MENU_FIXED",FilterWorkspaceBindings.one(exclusions,"menu glass exclusion before stock fixed blur"));
    }

}
