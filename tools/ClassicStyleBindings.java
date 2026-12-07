import com.aurora.camera.compat.editor.abi250.Dex250;
import com.aurora.camera.compat.editor.abi250.Dex250.*;
import java.io.IOException;
import java.util.*;

final class ClassicStyleBindings {
    static Method find(Clazz c,String role,FilterPanelBindings.Test check)throws IOException{return FilterPanelBindings.find(c,role,check);}
    static void emit(Index d)throws IOException{
        Clazz pref=d.clazz("Lmiuix/preference/BasePreference;");
        String styleRole=null;
        for(Method m:pref.methods)if(m.descriptor.equals("(Landroid/util/AttributeSet;)V")){
            int[] body=m.code();
            for(int pc=0;pc<body.length;pc+=Dex250.width(body,pc)){
                Field f=m.fieldAt(pc);if(f==null)continue;
                if(f.name.equals("BasePreference_clickable"))styleRole="CS_NOTE_CLICK";
                if(f.name.equals("BasePreference_touchAnimationEnable"))styleRole="CS_NOTE_ANIMATION";
                if(styleRole!=null && f.owner.equals(pref.name)&&f.type.equals("Z")&&(body[pc]&255)==0x5c){
                    FilterWorkspaceBindings.text(styleRole,f.name);styleRole=null;
                }
            }
        }
        FilterWorkspaceBindings.method("CS_NOTE_BIND",find(d.clazz("Lmiuix/preference/TextPreference;"),"bind preference note",m->m.descriptor.equals("(Landroidx/preference/l;)V")));
        Clazz cv=d.clazz("LTu/c;"),renderer=d.clazz(cv.superType);
        Method draw=find(renderer,"classic LUT draw",m->m.descriptor.startsWith("(LIu/")&&m.descriptor.endsWith(";)I") &&
                FilterWorkspaceBindings.called(m).stream().anyMatch(n->n.owner.equals("Lcom/xiaomi/milab/filtersdk/CandySDK;")));
        FilterWorkspaceBindings.method("CS_DRAW",draw);
        FilterPanelBindings.type("CS_DRAW_INPUT",draw.descriptor.substring(1,draw.descriptor.indexOf(')')));
        Method attach=find(cv,"attach classic GL engine",m->m.name.equals("d")&&m.descriptor.startsWith("(LIu/")&&m.descriptor.endsWith(";)V"));
        String engine=attach.descriptor.substring(1,attach.descriptor.indexOf(')'));
        FilterWorkspaceBindings.method("CS_ATTACH",attach);FilterPanelBindings.type("CS_ENGINE",engine);
        Method post=find(d.clazz(engine),"enqueue preview GL task",m->m.strings().contains("postToGL: GL thread released!"));
        FilterWorkspaceBindings.method("CS_POST",post);
        FilterWorkspaceBindings.text("CS_POST_REASON_FIRST",String.valueOf(post.descriptor.startsWith("(Ljava/lang/String;")));
        List<Method> viewEngines=new ArrayList<>(), asd=new ArrayList<>(),setMode=new ArrayList<>();
        for(Clazz c:d.classes.values()){
            if(c.name.startsWith("LIu/")&&(c.flags&512)!=0)for(Method m:c.methods)if(m.descriptor.equals("()"+engine))viewEngines.add(m);
            if(c.name.startsWith("Ll9/"))for(Method m:c.methods){
                if(m.descriptor.startsWith("(Landroid/hardware/camera2/CaptureRequest$Builder;ILl9/")&&m.descriptor.endsWith(";)V")
                      && FilterWorkspaceBindings.called(m).stream().anyMatch(n->n.owner.equals("Lp9/b;")&&n.name.equals("b")&&n.descriptor.endsWith("Builder;Z)V")))asd.add(m);
                if(m.descriptor.equals("(II)V")&&m.strings().contains("setModuleParameter: "))setMode.add(m);
            }
        }
        FilterWorkspaceBindings.method("CS_VIEW_ENGINE",FilterWorkspaceBindings.one(viewEngines,"preview view engine"));
        Field pool=FilterPanelBindings.fieldRead(find(d.clazz(engine),"find renderer by type",m->m.descriptor.startsWith("(LKu/d;)LTu/") &&
            FilterWorkspaceBindings.called(m).stream().anyMatch(n->n.owner.startsWith("LTu/")&&n.descriptor.startsWith("(LKu/d;)LTu/"))),f->f.owner.equals(engine)&&f.type.startsWith("LTu/"));
        FilterPanelBindings.type("CS_POOL",pool.type);FilterWorkspaceBindings.text("CS_POOL_FIELD",pool.name);
        Method request=FilterWorkspaceBindings.one(asd,"native ASD request");FilterWorkspaceBindings.method("CS_ASD",request);
        String config=request.descriptor.substring(request.descriptor.indexOf(";I")+2,request.descriptor.indexOf(')'));
        FilterPanelBindings.type("CS_ASD_CONFIG",config);
        Method mode=FilterWorkspaceBindings.one(setMode,"capture request module index");
        int[] code=mode.code();List<String> modes=new ArrayList<>();
        for(int pc=0;pc<code.length;pc+=Dex250.width(code,pc)){
            Field f=mode.fieldAt(pc);
            if(f!=null && (code[pc]&255)==0x59 && f.owner.equals(config) && f.type.equals("I"))modes.add(f.name);
        }
        if(modes.isEmpty())throw new IOException("capture request mode missing");
        FilterWorkspaceBindings.text("CS_REQUEST_MODE",modes.get(0));
        Method onMode=find(d.clazz("Lcom/android/camera/Camera;"),"switch camera mode",m->m.descriptor.equals("(Lcom/android/camera/module/loader/base/StartControl;)V"));
        FilterWorkspaceBindings.method("CS_ON_MODE",onMode);
        Clazz effects=d.clazz("Lcom/xiaomi/camera/effect/EffectController;");
        Method current=find(effects,"CV effect reader",m->m.name.equals("j")&&m.descriptor.equals("()I"));
        Field cvId=FilterPanelBindings.fieldRead(current,f->f.owner.equals(effects.name)&&f.type.equals("I"));
        Method construct=find(effects,"create effect controller",m->m.name.equals("<init>")&&m.descriptor.equals("()V"));
        int[] initCode=construct.code();Field previous=null;List<String> none=new ArrayList<>();
        for(int pc=0;pc<initCode.length;pc+=Dex250.width(initCode,pc)){
            Field f=construct.fieldAt(pc);
            if(f!=null && f.id().equals(cvId.id()) && previous!=null && previous.owner.equals("Li3/b;"))none.add(previous.name);
            previous=f;
        }
        if(none.size()!=1)throw new IOException("stock CV original "+none);
        FilterWorkspaceBindings.text("CS_NONE",none.get(0));
    }
}
