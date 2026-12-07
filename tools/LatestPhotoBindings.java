import com.aurora.camera.compat.editor.abi250.Dex250;
import com.aurora.camera.compat.editor.abi250.Dex250.Clazz;
import com.aurora.camera.compat.editor.abi250.Dex250.Index;
import com.aurora.camera.compat.editor.abi250.Dex250.Method;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Resolve the stock thumbnail publisher, save writers and capture dispatch from the input APK. */
public final class LatestPhotoBindings {
    private static Method unique(List<Method> methods, String role) throws IOException {
        if (methods.size() != 1)
            throw new IOException("latest photo " + role + ": expected one method, found " + methods.size());
        return methods.get(0);
    }

    private static Method anchored(Index dex, String prefix, String descriptor, String... literals) throws IOException {
        List<Method> matches = new ArrayList<>();
        for (Clazz clazz : dex.classes.values()) {
            if (!clazz.name.startsWith(prefix)) continue;
            for (Method m : clazz.methods) {
                if ((descriptor == null || m.descriptor.equals(descriptor)) &&
                        m.strings().containsAll(Arrays.asList(literals))) matches.add(m);
            }
        }
        return unique(matches, literals[0]);
    }

    private static Method declared(Index dex, String owner, String name, String descriptor) throws IOException {
        List<Method> matches = new ArrayList<>();
        Clazz type = dex.clazz(owner);
        if (type != null) for (Method m : type.methods) {
            if ((name == null || m.name.equals(name)) && m.descriptor.equals(descriptor)) matches.add(m);
        }
        return unique(matches, owner + " " + descriptor);
    }

    private static void role(String name, Method m) {
        System.out.println("LP_" + name + "\t" + m.owner.substring(1,m.owner.length()-1).replace('/','.') + "\t" + m.name);
    }

    static void emit(Index dex) throws IOException {
        Method normal = anchored(dex,"Lt7/",null,"ImageSaveRequest: image save finished","Storage.addImage(writer)");
        role("NORMAL",normal);
        role("PARALLEL",anchored(dex,"Lt7/",normal.descriptor,"parallel save finish, isQuickSnapshot: ","Storage.addImage(writer)"));
        role("PREVIEW",anchored(dex,"Lt7/",normal.descriptor,"insert preview picture:uri is null","image save try to create thumbnail S"));
        String writer = "()Ljava/lang/Object;";
        role("INSERT",anchored(dex,"Ll7/",writer,"addImage(writer): set is_pending = 0","Failed to write image (writer)"));
        role("UPDATE",anchored(dex,"Ll7/",writer,"updateImage(writer) failed for image not existed","updateImage(writer) uri-> "));
        role("OPEN",anchored(dex,"Lv6/","(IILio/reactivex/u;[Ljava/lang/String;)V","openCamera: cid: ",", exclusions: "));

        Method set = anchored(dex,"LE1/",null,"setThumbnail mLastUri=");
        role("UPDATER",declared(dex,"Lcom/android/camera/a;",null,"()" + set.owner));
        String thumbnail = set.descriptor.substring(1,set.descriptor.indexOf(';') + 1);
        String publishDescriptor = "(" + thumbnail + "Z)V";
        role("PUBLISH",declared(dex,"Ll7/C;",null,publishDescriptor));
        role("POST",anchored(dex,"Lb7/",publishDescriptor,"postUpdateThumbnail ","ImageSaverCallbackImpl"));

        Method start = declared(dex,"Lcom/android/camera/module/Camera2Module;","startNormalCapture","(I)Z");
        List<Method> savers = new ArrayList<>();
        Method previous = null;
        int[] code = start.code();
        for (int pc = 0; pc < code.length; pc += Dex250.width(code,pc)) {
            Method call = start.methodAt(pc);
            if (call == null) continue;
            if (previous != null && previous.descriptor.startsWith("()L") && call.owner.equals("Ll9/a;")
                    && call.name.equals("q1") && call.descriptor.equals("(Ll9/a$j;" + previous.descriptor.substring(2) + "Lrh/a;)V")) {
                savers.add(previous);
            }
            previous = call;
        }
        role("SAVER",unique(savers,"capture saver accessor"));
    }
}
