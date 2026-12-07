import com.aurora.camera.compat.editor.abi250.Dex250;
import com.aurora.camera.compat.editor.abi250.Dex250.Clazz;
import com.aurora.camera.compat.editor.abi250.Dex250.Index;
import com.aurora.camera.compat.editor.abi250.Dex250.Method;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** Build-time resolver. The phone never scans DEX to install the JPEG hooks. */
public final class ResolveCameraBindings {
    private static final String STRING = "Ljava/lang/String;";
    private static final String KEY = "pref_camera_jpegquality_key";

    private static Method unique(List<Method> methods, String role) throws IOException {
        if (methods.size() != 1) throw new IOException(role + ": expected one method, found " + methods.size());
        return methods.get(0);
    }

    private static String result(Method method) {
        return method.descriptor.substring(method.descriptor.indexOf(')') + 1);
    }

    private static String binaryName(String descriptor) {
        return descriptor.substring(1, descriptor.length() - 1).replace('/', '.');
    }

    private static void emit(String role, Method method) {
        System.out.println(role + "\t" + binaryName(method.owner) + "\t" + method.name);
    }

    private static boolean sameImplementation(Index dex, String owner, String name,
                                               String descriptor, String fingerprint) throws IOException {
        Clazz type = dex.clazz(owner);
        if (type == null) return false;
        for (Method m : type.methods) {
            if (m.name.equals(name) && m.descriptor.equals(descriptor)) return m.fingerprint().equals(fingerprint);
        }
        return false;
    }

    private static boolean hasField(Index dex, String owner, String name, String type) {
        Clazz clazz = dex.clazz(owner);
        return clazz != null && clazz.fields.stream().anyMatch(f -> f.name.equals(name) && f.type.equals(type));
    }

    private static boolean hasLiteral(Index dex, String owner, String value) throws IOException {
        Clazz type = dex.clazz(owner);
        if (type != null) for (Method m : type.methods) if (m.strings().contains(value)) return true;
        return false;
    }

    private static String watermarkOwner(Index dex, String literal, boolean deviceAllowList) throws IOException {
        List<Clazz> found = new ArrayList<>();
        for (Clazz c : dex.classes.values()) {
            if (!c.name.startsWith("LGg/")) continue;
            for (Method m : c.methods) {
                if (!m.strings().contains(literal)) continue;
                if (deviceAllowList) {
                    boolean readsAllowList = false;
                    int[] code = m.code();
                    for (int pc = 0; pc < code.length; pc += Dex250.width(code, pc)) {
                        Dex250.Field field = m.fieldAt(pc);
                        if (field != null && field.name.equals("b") && field.type.equals("Ljava/util/ArrayList;"))
                            readsAllowList = true;
                    }
                    if (!readsAllowList) continue;
                }
                found.add(c);
                break;
            }
        }
        if (found.size() != 1) throw new IOException("ambiguous watermark role " + literal + ": " + found.size());
        return binaryName(found.get(0).name);
    }

    private static void emitProfessionalLens(Index dex) throws IOException {
        List<Method> builders = new ArrayList<>();
        for (Clazz owner : dex.classes.values()) {
            if (!"Lcom/android/camera/data/data/c;".equals(owner.superType)
                    || !hasLiteral(dex, owner.name, "pref_camera_manually_lens")) continue;
            for (Method check : owner.methods) {
                if (!check.name.equals("checkValueValid") || !check.descriptor.equals("(I" + STRING + ")Z")) continue;
                int[] code = check.code();
                for (int pc = 0; pc < code.length; pc += Dex250.width(code, pc)) {
                    Method call = check.methodAt(pc);
                    if (call != null && call.owner.equals(owner.name) && call.descriptor.startsWith("(I)L")
                            && hasField(dex, result(call), "a", "Ljava/util/LinkedHashMap;")) {
                        builders.add(call);
                    }
                }
            }
        }
        Method builder = unique(builders, "professional lens entry builder");
        emit("PRO_LENS", builder);
        List<Method> stopReaders = new ArrayList<>();
        for (Clazz c : dex.classes.values()) {
            if (!c.name.startsWith("Lcom/android/camera/data/data/")) continue;
            for (Method method : c.methods) {
                if (method.descriptor.equals("(IZ)[F") && method.strings().contains(
                        "getSupportedBackZoomOuterValues(): supportedZoomRatios = ")) stopReaders.add(method);
            }
        }
        emit("ZOOM_STOPS", unique(stopReaders, "supported rear zoom stops"));
        List<Method> switches = new ArrayList<>();
        for (Clazz c : dex.classes.values()) {
            if (!c.name.startsWith("Li9/")) continue;
            for (Method m : c.methods) {
                if (m.descriptor.startsWith("(FFIIL") && m.descriptor.endsWith(";)Z")
                        && m.strings().contains("switchLensInPro: prevRatio=")) switches.add(m);
            }
        }
        Method switchLens = unique(switches, "professional zoom switch");
        emit("PRO_SWITCH", switchLens);
        String module = switchLens.descriptor.substring(5, switchLens.descriptor.indexOf(')'));
        System.out.println("PRO_MODULE\t" + binaryName(module));
        List<Method> reopens = new ArrayList<>();
        List<Method> crops = new ArrayList<>();
        List<Method> resets = new ArrayList<>();
        int[] instructions = switchLens.code();
        for (int pc = 0; pc < instructions.length; pc += Dex250.width(instructions, pc)) {
            Method callee = switchLens.methodAt(pc);
            if (callee == null || (instructions[pc] & 255) != 0x71) continue;
            if (callee.owner.equals(switchLens.owner) && callee.descriptor.equals("(" + module + "Z)V"))
                reopens.add(callee);
            if (callee.descriptor.equals("(IZ)Z")) crops.add(callee);
            if (callee.descriptor.equals("(I)V")) resets.add(callee);
        }
        emit("PRO_REOPEN", unique(reopens, "reopen selected professional lens"));
        emit("PRO_CROP", unique(crops, "professional crop state"));
        emit("PRO_RESET_CROP", unique(resets, "professional crop reset"));
        // Follow the physical 5x zoom lookup to the same live camera-role provider used for capture.
        Clazz zoom = dex.clazz("LKr/i;");
        List<Method> providers = new ArrayList<>();
        List<Method> roles = new ArrayList<>();
        for (Method lookup : zoom.methods) {
            if (!lookup.name.equals("i") || !lookup.descriptor.equals("()F")) continue;
            int[] code = lookup.code();
            Method provider = null;
            for (int pc = 0; pc < code.length; pc += Dex250.width(code, pc)) {
                Method call = lookup.methodAt(pc);
                if (call == null) continue;
                if (provider == null && (code[pc] & 255) == 0x71 && call.descriptor.startsWith("()L")) {
                    provider = call;
                } else if (provider != null && call.owner.equals(result(provider)) && call.descriptor.equals("()I")) {
                    providers.add(provider);
                    roles.add(call);
                    break;
                }
            }
        }
        emit("LENS_PROVIDER", unique(providers, "standalone lens provider"));
        emit("LONG_TELE", unique(roles, "standalone lens ID"));
    }

    public static void main(String[] args) throws Exception {
        Index dex = Dex250.readApk(args[0]);
        List<Method> factories = new ArrayList<>();
        List<Method> readers = new ArrayList<>();
        for (Clazz clazz : dex.classes.values()) {
            boolean settings = clazz.name.startsWith("Lcom/android/camera/fragment/settings/");
            boolean data = clazz.name.startsWith("Lcom/android/camera/data/data/");
            if (!settings && !data) continue;
            for (Method method : clazz.methods) {
                if ((method.flags & 8) == 0 || !method.strings().contains(KEY)) continue;
                Clazz returned = dex.clazz(result(method));
                if (returned == null) continue;
                if (settings && method.descriptor.startsWith("(" + STRING + ")")
                        && returned.name.startsWith("Lcom/android/camera/fragment/settings/")) {
                    factories.add(method);
                }
                if (data && method.descriptor.startsWith("()") && "Ljava/lang/Enum;".equals(returned.superType)) {
                    readers.add(method);
                }
            }
        }
        Method factory = unique(factories, "quality settings factory");
        Method quality = unique(readers, "capture quality reader");
        List<Method> repositories = new ArrayList<>();
        List<Method> getters = new ArrayList<>();
        int[] code = quality.code();
        for (int pc = 0; pc < code.length; pc += Dex250.width(code, pc)) {
            Method call = quality.methodAt(pc);
            if (call == null) continue;
            if ((code[pc] & 255) == 0x71 && call.descriptor.startsWith("()L") && dex.clazz(result(call)) != null) {
                repositories.add(call);
            }
            if (call.descriptor.equals("(" + STRING + STRING + ")" + STRING)) getters.add(call);
        }
        Method getter = unique(getters, "saved preference getter");
        List<Method> compatible = new ArrayList<>();
        for (Method repository : repositories) {
            for (Clazz c = dex.clazz(result(repository)); c != null; c = dex.clazz(c.superType)) {
                if (c.name.equals(getter.owner)) { compatible.add(repository); break; }
            }
        }
        emit("FACTORY", factory);
        emit("QUALITY", quality);
        emit("REPOSITORY", unique(compatible, "preference repository"));
        emit("GETTER", getter);
        String streams = "(Ljava/io/InputStream;Ljava/io/OutputStream;)";
        boolean frame = sameImplementation(dex, "LTa/a;", "h", streams + "Z",
                "253d90520b501a5617489d4b64fde17ac5d450ba3c0c8322a418cb37be65861f")
                && hasField(dex, "LTa/a;", "b", "LXa/d;")
                && hasField(dex, "LXa/d;", "b", "Ljava/util/TreeMap;")
                && hasLiteral(dex, "Leb/d;", "madrid_image")
                && hasLiteral(dex, "Leb/e;", "original_image");
        boolean save = sameImplementation(dex, "Lvf/b;", "S", streams + "[B",
                "e6a2a1656b54c7eaa73ccc8534acb1774fbedf1529990aecab1b86b64f679538")
                && dex.clazz("LVh/i;") != null;
        System.out.println("CLASSIC_FRAME\t" + frame);
        System.out.println("CLASSIC_SAVE\t" + save);
        System.out.println("WM_PARSER\t" + watermarkOwner(dex, "copyDefaultDataToCurrentDir->IOException: ", false));
        System.out.println("WM_PHOTO\t" + watermarkOwner(dex, "PhotoWmManager", false));
        System.out.println("WM_GROUP\t" + watermarkOwner(dex, "init config: ", false));
        System.out.println("WM_THEME\t" + watermarkOwner(dex, "filterByTheme: ", false));
        System.out.println("WM_DEVICE\t" + watermarkOwner(dex, "filterByDevice: ", true));
        emitProfessionalLens(dex);
        SlowMotionBatteryBindings.emit(dex);
        LatestPhotoBindings.emit(dex);
        BrightnessBindings.emit(dex);
        SettingsTabBindings.emit(dex);
        SessionBindings.emit(dex);
        FilterBindings.emit(dex);
        ImagingBindings.emit(dex);
        M3Bindings.emit(dex);
        CaptureUiBindings.emit(dex);
        PaletteThumbnailBindings.emit(dex);
        ShutterBindings.emit(dex);
        MirrorBindings.emit(dex);
        ModeEditBindings.emit(dex);
        CloudBindings.emit(dex);
        WatermarkBindings.emit(dex);
        AiResultBindings.emit(dex);
        AiResetBindings.emit(dex);
        AiStartupBindings.emit(dex);
        EvBindings.emit(dex);
        MadridSupportBindings.emit(dex);
        MeteringBindings.emit(dex);
        SoftLightBindings.emit(dex);
        NearRangeBindings.emit(dex);
        GalleryBindings.emit(dex);
        DirectorBindings.emit(dex, args[0]);
        HdrUiBindings.emit(dex);
    }
}

