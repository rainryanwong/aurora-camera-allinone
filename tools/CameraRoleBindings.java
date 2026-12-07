import com.aurora.camera.compat.editor.abi250.Dex250.Index;
import com.aurora.camera.compat.editor.abi250.Dex250.Method;
import java.io.IOException;
import java.util.*;

/** Identify stock host methods by their call signature and diagnostic literals, or by an unchanged method body. */
final class CameraRole {
    static Method find(Index dex,String prefix,String descriptor,String fingerprint,String... strings) throws IOException {
        Method result=null;
        for(var c:dex.classes.values()) if(c.name.startsWith(prefix)) for(var m:c.methods) {
            if(!m.descriptor.equals(descriptor) || !m.strings().containsAll(List.of(strings)))continue;
            if(fingerprint!=null && !fingerprint.equals(m.fingerprint()))continue;
            if(result!=null)throw new IOException("Ambiguous camera role "+result.id()+" / "+m.id());
            result=m;
        }
        if(result==null)throw new IOException("Missing camera role "+prefix+" "+descriptor+" "+List.of(strings));
        return result;
    }
    static int switchCaseForString(Method method, String literal) throws IOException {
        int[] code = method.code();
        for (int pc = 0; pc < code.length; pc += com.aurora.camera.compat.editor.abi250.Dex250.width(code, pc)) {
            if ((code[pc] & 255) != 0x2b) continue;
            int table = pc + intAt(code, pc + 1);
            for (int i = 0; i < code[table + 1]; i++) {
                int target = pc + intAt(code, table + 4 + 2 * i);
                for (int at = target; at < code.length; at += com.aurora.camera.compat.editor.abi250.Dex250.width(code, at)) {
                    if (literal.equals(method.stringAt(at))) return intAt(code, table + 2) + i;
                    int op = code[at] & 255;
                    if ((op >= 0x0e && op <= 0x11) || (op >= 0x28 && op <= 0x2a)) break;
                }
            }
        }
        throw new IOException("No stock switch branch for " + literal);
    }

    private static int intAt(int[] data, int offset) {
        return data[offset] | (data[offset + 1] << 16);
    }

    static void emit(String id,Method m) {System.out.println(id+"\t"+binary(m.owner)+"\t"+m.name);}
    static String binary(String d){return d.substring(1,d.length()-1).replace('/','.');}
}
