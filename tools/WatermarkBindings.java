import com.aurora.camera.compat.editor.abi250.Dex250.Index;
import java.io.IOException;

/** Stock classes shared by the camera watermark renderer, EXIF writer and template publisher. */
final class WatermarkBindings {
    static void emit(Index dex) throws IOException {
        CameraRole.emit("WM_PUBLISH", CameraRole.find(dex,"LGg/","(Ljava/nio/file/Path;Ljava/nio/file/Path;)V","b1fe8182cf9b9eddf658867b8fe86db3b117d450fa3e259a51427e12b02befa1"));
        CameraRole.emit("WM_EXIF", CameraRole.find(dex,"Ll7/","(Lvf/b;)V","166502367fb5f33a0a6a42c6c2d735509946a22264464068d3a9a6d2473cf9d6"));
        CameraRole.emit("WM_TEXT", CameraRole.find(dex,"Lvs/","(Ljava/lang/String;Ljava/lang/String;ZZ)V","1a605f7cb9da0c7f04431db98a25b99e523098dd770109a4b2f1580edc88f4b8"));
        CameraRole.emit("WM_NODE", CameraRole.find(dex,"Lvs/a;","()Ljava/lang/String;","287a9df6305b8c01da2234213792dc606b54b461b27126d5fb8d2492ca1ca022"));
        CameraRole.emit("WM_READ", CameraRole.find(dex,"Lrv/","(Ljava/io/File;Ljava/nio/charset/Charset;)Ljava/lang/String;","59d679867c85dcd9c1c9ab2ceccb0d2135e2f5cd48b788a4eecde6294386f679"));
        var renderer = new java.util.ArrayList<com.aurora.camera.compat.editor.abi250.Dex250.Method>();
        for(var method : dex.clazz("Lcom/xiaomi/cam/watermark/b;").methods) {
            if(method.name.equals("e") && method.fingerprint().equals("51c785953b6c43c8b4706e268698b1a5fecd961eb88d482876b069aaa2878aa2")) renderer.add(method);
        }
        if(renderer.size()!=1) throw new IOException("Watermark renderer signature");
        var args = renderer.get(0).descriptor.split(";",-1);
        System.out.println("WM_RENDER_LAYOUT\t"+CameraRole.binary(args[4]+";"));
        System.out.println("WM_RENDER_CONFIG\t"+CameraRole.binary(args[8]+";"));
        var parser = dex.clazz("Lps/a;").methods.stream().filter(m->m.name.equals("<init>") && m.descriptor.startsWith("(Ljava/nio/file/Path;Ljava/lang/String;L")).toList();
        if (parser.size()!=1) throw new IOException("Watermark parser signature");
        String param=parser.get(0).descriptor.split(";")[2]+";";
        System.out.println("WM_PARSER_CONFIG\t"+CameraRole.binary(param));
    }
}
