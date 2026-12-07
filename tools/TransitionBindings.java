import com.aurora.camera.compat.editor.abi250.Dex250;
import com.aurora.camera.compat.editor.abi250.Dex250.Field;
import com.aurora.camera.compat.editor.abi250.Dex250.Index;
import com.aurora.camera.compat.editor.abi250.Dex250.Method;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

final class TransitionBindings {
    private static <T>T one(Map<String,T> values,String label)throws IOException{
        if(values.size()!=1)throw new IOException(label+" "+values.keySet());
        return values.values().iterator().next();
    }
    private static Map<String,Field> fields(Method m,int opcode,String owner,String type)throws IOException{
        Map<String,Field> fields=new LinkedHashMap<>();
        int[] code=m.code();
        for(int pc=0;pc<code.length;pc+=Dex250.width(code,pc)){
            Field f=m.fieldAt(pc);
            if(f!=null&&(code[pc]&255)==opcode&&f.owner.equals(owner)&&(type==null||f.type.equals(type)))fields.put(f.owner+"#"+f.name,f);
        }
        return fields;
    }
    private static String binary(String d){return d.substring(1,d.length()-1).replace('/','.');}
    private static void field(String name,Field f){System.out.println("NIGHT_FRAME_"+name+"\t"+binary(f.owner)+"\t"+f.name);}
    static void emit(Index dex)throws IOException{
        Map<String,Method> draws=new LinkedHashMap<>(),detaches=new LinkedHashMap<>(),enums=new LinkedHashMap<>();
        for(var c:dex.classes.values()){
            if(!c.name.startsWith("LIu/")&&!c.name.startsWith("LTu/")&&!c.name.startsWith("LKu/"))continue;
            for(Method m:c.methods){
                if(!m.descriptor.equals("()V"))continue;
                var strings=m.strings();
                if(strings.contains("onDrawAnimFrame: render engine is released, skip"))draws.put(m.id(),m);
                if(strings.contains("TiledImageRevealAnimator")&&strings.contains("onDetach")&&strings.contains("AnimationRenderer"))detaches.put(m.id(),m);
                if(m.name.equals("<clinit>")&&strings.contains("ANIMATION_MODULE_SWITCH")&&"Ljava/lang/Enum;".equals(c.superType))enums.put(m.id(),m);
            }
        }
        Method draw=one(draws,"animation draw"),detach=one(detaches,"animation detach");
        String enumType=one(enums,"animation type enum").owner;
        Map<String,Field> current=new LinkedHashMap<>();
        int[] drawCode=draw.code();
        for(int pc=0;pc<drawCode.length;pc+=Dex250.width(drawCode,pc)){
            if("RenderEngine::onDrawFrame_animation".equals(draw.stringAt(pc)))break;
            Field f=draw.fieldAt(pc);
            if((drawCode[pc]&255)==0x54&&f!=null&&f.owner.equals(draw.owner)&&f.type.equals(enumType))current.put(f.name,f);
        }
        Field kind=one(current,"animation used by draw-entry guard");
        var attached=one(fields(detach,0x5c,dex.clazz(detach.owner).superType,"Z"),"renderer attachment");
        Map<String,Field> previews=new LinkedHashMap<>(),animations=new LinkedHashMap<>();
        for(Field possible:fields(draw,0x54,draw.owner,null).values()){
            var type=dex.clazz(possible.type); if(type==null)continue;
            for(Field f:type.fields)if(f.type.equals(detach.owner)){
                previews.put(possible.name,possible);animations.put(f.name,f);
            }
        }
        System.out.println("NIGHT_FRAME_DRAW\t"+binary(draw.owner)+"\t"+draw.name);
        field("KIND",kind);field("PREVIEW",one(previews,"preview renderer"));field("ANIMATION",one(animations,"animation renderer"));field("ATTACHED",attached);
    }
}
