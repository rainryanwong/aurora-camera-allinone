package com.aurora.camera.compat;

import com.aurora.camera.diagnostics.HookDiagnostics;

import java.util.Arrays;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** F10: transform the original preference value object, retaining all other settings. */
public final class PhotoQualityHooks {
    private PhotoQualityHooks() {}

    public static HookPlan resolve(Host host) throws ReflectiveOperationException {
        final Method factory = host.method(BuildInfo.FACTORY_OWNER, BuildInfo.FACTORY_METHOD, String.class);
        final Class<?> preference = factory.getReturnType();
        final Method encodingQuality = host.method(BuildInfo.QUALITY_OWNER, BuildInfo.QUALITY_METHOD);
        final Method repository = host.method(BuildInfo.REPOSITORY_OWNER, BuildInfo.REPOSITORY_METHOD);
        final Method readString = host.method(BuildInfo.GETTER_OWNER, BuildInfo.GETTER_METHOD, String.class, String.class);
        Class<?> quality = encodingQuality.getReturnType();
        if (!quality.isEnum() || readString.getReturnType() != String.class)
            throw new NoSuchMethodException("Unexpected photo quality result");
        @SuppressWarnings({"unchecked","rawtypes"})
        final Object superQuality = Enum.valueOf((Class) quality, "SUPER");
        final Field key = host.field(preference, "a");
        final Field entries = host.field(preference, "b");
        final Field values = host.field(preference, "c");
        final Field descriptions = host.field(preference, "d");
        final Field defaultValue = host.field(preference, "e");
        final Field enabled = host.field(preference, "f");
        final Field title = host.field(preference, "g");
        final Field summary = host.field(preference, "h");
        final Field listener = host.field(preference, "i");
        final Constructor<?> copy = preference.getDeclaredConstructor(String.class,
                String[].class, String[].class, String[].class, String.class,
                boolean.class, int.class, String.class,
                listener.getType());
        copy.setAccessible(true);
        if (entries.getType() != String[].class || values.getType() != String[].class)
            throw new NoSuchMethodException("F10 preference factory/value contract");
        return new HookPlan() {
            public String id() { return "F10.photo-quality-super"; }
            public void install() {
                HookDiagnostics.hookMethod(encodingQuality, new StrictHook() {
                    @Override protected void after(MethodHookParam p) throws Throwable {
                        if (p.hasThrowable() || !(p.getResult() instanceof Enum)
                                || !"HIGH".equals(((Enum<?>) p.getResult()).name())) return;
                        Object saved = readString.invoke(repository.invoke(null), "pref_camera_jpegquality_key", "");
                        if ("super".equalsIgnoreCase((String) saved)) p.setResult(superQuality);
                    }
                });
                HookDiagnostics.hookMethod(factory, new StrictHook() {
                    @Override protected void after(MethodHookParam p) throws Throwable {
                        if (p.hasThrowable() || !"pref_camera_jpegquality_key".equals(p.args[0])) return;
                        Object original = p.getResult();
                        String[] savedValues = (String[]) values.get(original);
                        if (Arrays.asList(savedValues).contains("super")) return;
                        p.setResult(copy.newInstance(key.get(original),
                                prepend("超高", (String[]) entries.get(original)),
                                prepend("super", savedValues),
                                descriptions.get(original), defaultValue.get(original),
                                enabled.getBoolean(original), title.getInt(original),
                                summary.get(original), listener.get(original)));
                    }
                });
            }
        };
    }

    static String[] prepend(String first, String[] original) {
        String[] result = new String[original.length + 1];
        result[0] = first;
        System.arraycopy(original, 0, result, 1, original.length);
        return result;
    }
}
