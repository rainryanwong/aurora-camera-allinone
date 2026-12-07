import com.aurora.camera.compat.editor.abi250.Dex250;
import com.aurora.camera.compat.editor.abi250.Dex250.*;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** Follow the task attached to the stock JPEG output method. */
public final class StockWriterBindings {
    private static Field field(Index dex, String owner, String name, String type) throws IOException {
        for (Field f : dex.clazz(owner).fields)
            if (f.name.equals(name) && (type == null || f.type.equals(type))) return f;
        throw new IOException("M3 JPEG metadata changed: " + owner + "->" + name);
    }

    public static void main(String[] args) throws Exception {
        Index dex = Dex250.readApk(args[0]);
        List<Method> matches = new ArrayList<>();
        for (Clazz c : dex.classes.values())
            for (Method m : c.methods)
                if (m.descriptor.equals("(Ljava/io/OutputStream;)V") && m.strings().contains("TaskDataStorageWriter"))
                    matches.add(m);
        if (matches.size() != 1) throw new IOException("Expected one TaskDataStorageWriter, found " + matches.size());
        Method writer = matches.get(0);
        int[] code = writer.code();
        for (int pc = 0; pc < code.length; pc += Dex250.width(code, pc)) {
            Field payload = writer.fieldAt(pc);
            if (payload == null || !payload.owner.equals(writer.owner) || (code[pc] & 255) != 0x54) continue;
            String task = payload.type;
            if (task.equals("Ljava/lang/Object;")) {
                int cast = pc + Dex250.width(code, pc);
                if ((code[cast] & 255) != 0x1f || (code[cast] >>> 8) != ((code[pc] >>> 8) & 15))
                    throw new IOException("No task cast following writer payload");
                task = writer.typeAt(cast);
            }
            field(dex, field(dex, task, "b", null).type, "g", "I");
            field(dex, field(dex, task, "k", null).type, "b", "Ljava/lang/String;");
            System.out.println(writer.owner.substring(1,writer.owner.length()-1).replace('/', '.') + "\t" + writer.name + "\t" + payload.name);
            return;
        }
        throw new IOException("Missing stock writer payload");
    }
}
