package com.aurora.camera.compat;

import com.aurora.camera.diagnostics.HookDiagnostics;

import android.util.SparseArray;
import com.aurora.camera.diagnostics.ObservedReplacement;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Exact configuration changes present in the accepted 2.0.1 classes3 DEX. */
public final class MadridConfigHooks {

    private MadridConfigHooks() {}

    /** Select the donor configuration only for the two target device lookups. */
    static HookPlan deviceRoute(Host host) throws ReflectiveOperationException {
        Method selector = host.method("Yf.c", "a", String.class);
        requireReturn(selector, Class.class);
        Class<?> madrid = (Class<?>) selector.invoke(null, "com.mi.device.Madrid");
        return new HookPlan() {
            public String id() { return "madrid-device-route"; }
            public void install() {
                HookDiagnostics.hookMethod(selector, new StrictHook() {
                    @Override protected void before(MethodHookParam param) {
                        Object name = param.args[0];
                        if ("com.mi.device.Aurora".equals(name) || "com.mi.device.Aurorapro".equals(name)) {
                            param.setResult(madrid);
                        }
                    }
                });
            }
        };
    }

    /** Keep the new stock mode order while applying the remaining Aurora device features. */
    static HookPlan capabilities(Host host) throws ReflectiveOperationException {
        Method selector=host.method("Yf.c","a",String.class);
        Class<?> madrid=(Class<?>)selector.invoke(null,"com.mi.device.Madrid");
        java.util.LinkedHashMap<Method,Object> values=new java.util.LinkedHashMap<>();
        for(String name:BuildInfo.MADRID_ENABLED.split(",")) values.put(madrid.getMethod(name),true);
        values.put(madrid.getMethod(BuildInfo.MADRID_PIXEL_TITLE),false);
        values.put(madrid.getMethod(BuildInfo.MADRID_WM_FAMILY),4);
        values.put(madrid.getMethod(BuildInfo.MADRID_FUN),3);
        values.put(madrid.getMethod("Z"),-1);
        values.put(madrid.getMethod(BuildInfo.MADRID_VLOG_FAMILY),2);
        values.put(madrid.getMethod(BuildInfo.MADRID_VLOG_ENABLED),true);
        for(Map.Entry<Method,Object> e:values.entrySet()) {
            requireReturn(e.getKey(), e.getValue() instanceof Boolean ? boolean.class : int.class);
        }
        Method watermark=madrid.getMethod("d"), motion=madrid.getMethod("c0");
        requireReturn(watermark,SparseArray.class); requireReturn(motion,Map.class);
        Field name=host.field("Pe.c","h"), ratios=host.field("Re.a","c");
        return new HookPlan() {
            public String id() { return "aurora-device-features"; }
            public void install() {
                for(Map.Entry<Method,Object> entry:values.entrySet()) {
                    HookDiagnostics.hookMethod(entry.getKey(),new StrictHook() {
                        protected void before(MethodHookParam p) {
                            if(madrid.isInstance(p.thisObject))p.setResult(entry.getValue());
                        }
                    });
                }
                HookDiagnostics.hookMethod(watermark,new StrictHook() {
                    @SuppressWarnings("unchecked") protected void after(MethodHookParam p)throws Throwable {
                        if(p.hasThrowable() || !madrid.isInstance(p.thisObject))return;
                        SparseArray<String[]> rows=(SparseArray<String[]>)p.getResult();
                        String[] current=rows.get(0);
                        if(current!=null && current.length>=2)rows.put(0,new String[]{current[0],((String)name.get(null)).replaceFirst("(?i)^Xiaomi\\s+", "")});
                    }
                });
                HookDiagnostics.hookMethod(motion,new StrictHook() {
                    @SuppressWarnings("unchecked") protected void after(MethodHookParam p)throws Throwable {
                        if(!p.hasThrowable() && madrid.isInstance(p.thisObject))applyMotionProfile((Map<String,Object>)p.getResult(),ratios);
                    }
                });
            }
        };
    }

    public static HookPlan resolve(Host host) throws ReflectiveOperationException {
        final Method selector = host.method("Yf.c", "a", String.class);
        requireReturn(selector, Class.class);
        if (!Modifier.isStatic(selector.getModifiers())) {
            throw new NoSuchMethodException("Yf.c.a(String) must remain static");
        }
        // Resolve the OEM configuration names before installing our selector hook.
        final Class<?> madrid = (Class<?>) selector.invoke(null, "com.mi.device.Madrid");
        final Class<?> flagship = (Class<?>) selector.invoke(null, "com.mi.device.xiaomi.CommonFlagship");
        if (!flagship.isAssignableFrom(madrid)) {
            throw new NoSuchMethodException("Madrid configuration does not inherit CommonFlagship");
        }
        final String[] enabledNames = {
            "M2", "R3", "S3", "T4", "W3", "e4", "p2", "w1", "z3"
        };
        final Method[] enabled = new Method[enabledNames.length];
        for (int i = 0; i < enabledNames.length; i++) {
            enabled[i] = host.method(madrid, enabledNames[i]);
            requireReturn(enabled[i], boolean.class);
        }
        final Method highResolutionName = host.method(madrid, "o3");
        final Method mimojiFamily = host.method(madrid, "A5");
        final Method shortVideoFamily = host.method(madrid, "U0");
        final Method countdown = host.method(madrid, "Z");
        requireReturn(highResolutionName, boolean.class);
        requireReturn(mimojiFamily, int.class);
        requireReturn(shortVideoFamily, int.class);
        requireReturn(countdown, int.class);
        final Method modes = host.method(madrid, "G");
        final Method legendaryModes = host.method(madrid, "i0");
        requireReturn(modes, int[].class);
        requireReturn(legendaryModes, int[].class);
        final Method focalTable = host.method(madrid, "J0");
        final Method rearStops = host.method(madrid, "X0");
        final Method frontStops = host.method(madrid, "Y0");
        final Method zoomRange = host.method(madrid, "d1");
        final Method watermark = host.method(madrid, "d");
        for (Method method : new Method[] {
                focalTable, rearStops, frontStops, zoomRange, watermark }) {
            requireReturn(method, SparseArray.class);
        }
        final Method motionProfile = host.method(madrid, "c0");
        final Method focalCycles = host.method(madrid, "c1");
        requireReturn(motionProfile, Map.class);
        requireReturn(focalCycles, Map.class);
        final Field beanRatios = host.field("Re.a", "c");
        if (beanRatios.getType() != List.class) {
            throw new NoSuchFieldException("Re.a.c must be a List");
        }
        final Constructor<?> portraitBean = host.type("Re.b")
                .getDeclaredConstructor(int.class, float.class, float.class);
        portraitBean.setAccessible(true);
        final Field modelName = host.field("Pe.c", "h");
        if (modelName.getType() != String.class || !Modifier.isStatic(modelName.getModifiers())) {
            throw new NoSuchFieldException("Pe.c.h must be the static model name String");
        }
        final Method microfilmFamily = host.method(flagship, "k1");
        final Method microfilmEnabled = host.method(flagship, "m3");
        requireReturn(microfilmFamily, int.class);
        requireReturn(microfilmEnabled, boolean.class);

        return new HookPlan() {
            @Override public String id() { return "madrid-config-1770"; }

            @Override public void install() {
                // Accepted DEX tests Aurorapro, then Aurora with an impossible AND.
                // Thus every non-null name returns Madrid; null keeps the original NPE.
                HookDiagnostics.hookMethod(selector, new StrictHook() {
                    @Override protected void before(MethodHookParam param) {
                        if (param.args[0] != null) param.setResult(madrid);
                    }
                });
                for (Method method : enabled) {
                    HookDiagnostics.hookMethod(method, ObservedReplacement.returnConstant(true));
                }
                HookDiagnostics.hookMethod(highResolutionName, ObservedReplacement.returnConstant(false));
                HookDiagnostics.hookMethod(mimojiFamily, ObservedReplacement.returnConstant(4));
                HookDiagnostics.hookMethod(shortVideoFamily, ObservedReplacement.returnConstant(3));
                HookDiagnostics.hookMethod(countdown, ObservedReplacement.returnConstant(-1));
                HookDiagnostics.hookMethod(modes, new ObservedReplacement() {
                    @Override protected Object replaceHookedMethod(MethodHookParam param) {
                        return new int[] { 167, 256, 175, 162, 163, 171, 173, 168, 186,
                                254, 225, 231, 232, 172, 169, 206, 191, 166 };
                    }
                });
                HookDiagnostics.hookMethod(legendaryModes, new ObservedReplacement() {
                    @Override protected Object replaceHookedMethod(MethodHookParam param) {
                        return new int[] { 163, 186, 162, 225, 256 };
                    }
                });
                installFocalTable(focalTable, portraitBean);
                HookDiagnostics.hookMethod(rearStops, new ObservedReplacement() {
                    @Override protected Object replaceHookedMethod(MethodHookParam param) {
                        return rearStops();
                    }
                });
                HookDiagnostics.hookMethod(frontStops, new ObservedReplacement() {
                    @Override protected Object replaceHookedMethod(MethodHookParam param) {
                        return frontStops();
                    }
                });
                HookDiagnostics.hookMethod(zoomRange, new ObservedReplacement() {
                    @Override protected Object replaceHookedMethod(MethodHookParam param) {
                        return zoomRanges();
                    }
                });
                HookDiagnostics.hookMethod(motionProfile, new StrictHook() {
                    @SuppressWarnings("unchecked")
                    @Override protected void after(MethodHookParam param) throws Throwable {
                        if (param.hasThrowable()) return;
                        Map<String, Object> result = (Map<String, Object>) param.getResult();
                        applyMotionProfile(result, beanRatios);
                    }
                });
                installCycles(focalCycles);
                HookDiagnostics.hookMethod(watermark, new StrictHook() {
                    @SuppressWarnings("unchecked")
                    @Override protected void after(MethodHookParam param) throws Throwable {
                        if (param.hasThrowable()) return;
                        SparseArray<String[]> result = (SparseArray<String[]>) param.getResult();
                        String prefix = result.get(0)[0];
                        String deviceName = ((String) modelName.get(null))
                                .replaceFirst("(?i)^Xiaomi\\s+", "");
                        result.put(0, new String[] { prefix, deviceName });
                    }
                });
                HookDiagnostics.hookMethod(microfilmFamily, new StrictHook() {
                    @Override protected void before(MethodHookParam param) {
                        if (madrid.isInstance(param.thisObject)) param.setResult(2);
                    }
                });
                HookDiagnostics.hookMethod(microfilmEnabled, new StrictHook() {
                    @Override protected void before(MethodHookParam param) {
                        if (madrid.isInstance(param.thisObject)) param.setResult(true);
                    }
                });
            }
        };
    }

    private static void installFocalTable(Method focalTable, Constructor<?> portraitBean) {
        HookDiagnostics.hookMethod(focalTable, new StrictHook() {
            @SuppressWarnings("unchecked")
            @Override protected void after(MethodHookParam param) throws Throwable {
                if (param.hasThrowable()) return;
                SparseArray<Object> result = (SparseArray<Object>) param.getResult();
                // J0 also feeds street viewfinder cropping and zoom conversion.
                // Keep 1770's 28/35/50 contracts; use Aurora's tele references.
                result.put(75, portraitBean.newInstance(2, 75.0f, 75.0f));
                result.put(90, portraitBean.newInstance(3, 90.0f, 75.0f));
                result.put(135, portraitBean.newInstance(3, 135.0f, 120.0f));
            }
        });
    }

    private static void installCycles(Method focalCycles) {
        HookDiagnostics.hookMethod(focalCycles, new StrictHook() {
            @SuppressWarnings("unchecked")
            @Override protected void after(MethodHookParam param) {
                if (param.hasThrowable()) return;
                applyCycles((Map<Integer, SparseArray<String[]>>) param.getResult());
            }
        });
    }

    static HookPlan modeTables(Host host) throws ReflectiveOperationException {
        Method select = host.method("Yf.c", "a", String.class);
        Class<?> madrid = (Class<?>) select.invoke(null, "com.mi.device.Madrid");
        Method modes = host.method(madrid, "G");
        Method legendary = host.method(madrid, "i0");
        requireReturn(modes, int[].class);
        requireReturn(legendary, int[].class);
        return new HookPlan() {
            public String id() { return "aurora-mode-tables"; }
            public void install() {
                addModeAfter(modes, 171, 173);
                addModeAfter(legendary, 225, 256);
            }
        };
    }

    private static void addModeAfter(Method table, int anchor, int extra) {
        HookDiagnostics.hookMethod(table, new StrictHook() {
            @Override protected void after(MethodHookParam p) {
                if (p.hasThrowable()) return;
                int[] rows = (int[]) p.getResult();
                int at = rows.length;
                for (int i = 0; i < rows.length; i++) {
                    if (rows[i] == extra) return;
                    if (rows[i] == anchor) at = i + 1;
                }
                int[] next = new int[rows.length + 1];
                System.arraycopy(rows, 0, next, 0, at);
                next[at] = extra;
                System.arraycopy(rows, at, next, at + 1, rows.length - at);
                p.setResult(next);
            }
        });
    }

    static HookPlan zoomTables(Host h) throws ReflectiveOperationException {
        Method selector = h.method("Yf.c", "a", String.class);
        Class<?> madrid = (Class<?>) selector.invoke(null, "com.mi.device.Madrid");
        Method focal = h.method(madrid, "J0");
        Method rear = h.method(madrid, "X0");
        Method front = h.method(madrid, "Y0");
        Method ranges = h.method(madrid, "d1");
        Method cycles = h.method(madrid, "c1");
        for (Method table : new Method[] { focal, rear, front, ranges }) requireReturn(table, SparseArray.class);
        requireReturn(cycles, Map.class);
        Constructor<?> bean = h.type("Re.b").getDeclaredConstructor(int.class, float.class, float.class);
        bean.setAccessible(true);
        return new HookPlan() {
            public String id() { return "aurora-zoom-tables"; }
            public void install() {
                installFocalTable(focal, bean);
                mergeStops(rear, rearStops());
                mergeStops(front, frontStops());
                HookDiagnostics.hookMethod(ranges, new StrictHook() {
                    @SuppressWarnings("unchecked")
                    protected void after(MethodHookParam p) {
                        if (p.hasThrowable()) return;
                        SparseArray<SparseArray<Float[]>> original = (SparseArray<SparseArray<Float[]>>) p.getResult();
                        SparseArray<SparseArray<Float[]>> targets = zoomRanges();
                        for (int i = 0; i < targets.size(); i++) {
                            int mode = targets.keyAt(i);
                            SparseArray<Float[]> row = original.get(mode);
                            row = row == null ? new SparseArray<>() : row.clone();
                            row.put(0, targets.valueAt(i).get(0));
                            original.put(mode, row);
                        }
                    }
                });
                installCycles(cycles);
            }
        };
    }

    private static void mergeStops(Method method, SparseArray<Float[]> targets) {
        HookDiagnostics.hookMethod(method, new StrictHook() {
            @SuppressWarnings("unchecked")
            protected void after(MethodHookParam p) {
                if (p.hasThrowable()) return;
                SparseArray<Float[]> original = (SparseArray<Float[]>) p.getResult();
                for (int i = 0; i < targets.size(); i++) original.put(targets.keyAt(i), targets.valueAt(i).clone());
            }
        });
    }

    static SparseArray<Float[]> rearStops() {
        SparseArray<Float[]> result = new SparseArray<>();
        for (int mode : new int[] { 163, 168, 256, 231 }) {
            result.put(mode, new Float[] { 0.5f, 1.0f, 2.0f, 3.2f, 5.0f });
        }
        for (int mode : new int[] { 175, 173, 172, 167, 180 }) {
            result.put(mode, new Float[] { 0.5f, 1.0f, 3.2f, 5.0f });
        }
        result.put(171, new Float[] { 1.0f, 2.2f, 3.2f, 5.0f });
        return result;
    }

    static SparseArray<Float[]> frontStops() {
        SparseArray<Float[]> result = new SparseArray<>();
        for (int mode : new int[] { 163, 168, 230, 162 }) {
            result.put(mode, new Float[] { 0.5f, 1.0f });
        }
        result.put(175, new Float[] { 0.5f, 1.0f, 3.2f });
        result.put(171, new Float[] { 0.5f, 1.0f, 1.2f, 1.5f, 2.0f });
        return result;
    }

    static SparseArray<SparseArray<Float[]>> zoomRanges() {
        SparseArray<SparseArray<Float[]>> result = new SparseArray<>();
        SparseArray<Float[]> capture = new SparseArray<>();
        capture.put(0, new Float[] { 0.5f, 1.0f, 2.0f, 3.2f, 5.0f, 10.0f, 30.0f, 60.0f, 120.0f });
        SparseArray<Float[]> video = new SparseArray<>();
        video.put(0, new Float[] { 0.5f, 1.0f, 2.0f, 3.2f, 5.0f, 10.0f, 15.0f });
        SparseArray<Float[]> professional = new SparseArray<>();
        professional.put(0, new Float[] { 0.5f, 1.0f, 2.0f, 3.2f, 5.0f, 10.0f, 32.0f });
        result.put(163, capture);
        result.put(168, capture);
        result.put(162, video);
        result.put(167, professional);
        return result;
    }

    static void applyCycles(Map<Integer, SparseArray<String[]>> result) {
        SparseArray<String[]> capture = result.get(163).clone();
        capture.put(4, new String[] { "5.0", "10", "30" });
        result.put(163, capture);
        result.put(168, capture.clone());
        SparseArray<String[]> legendary = result.get(256).clone();
        legendary.put(4, new String[] { "5.0", "10", "30" });
        result.put(256, legendary);
    }

    @SuppressWarnings("unchecked")
    static void applyMotionProfile(Map<String, Object> result, Field beanRatios)
            throws IllegalAccessException {
        // c0 only changes the ultra-wide lower bound in profile 2/3.
        // A LiveMotion-owned profile already has different intervals.
        for (String type : new String[] { "2", "3" }) {
            Object bean = result.get(type);
            List<Float> ratios = (List<Float>) beanRatios.get(bean);
            if (Float.compare(ratios.get(0), 0.7f) == 0) {
                List<Float> replacement = new ArrayList<>(ratios);
                replacement.set(0, 0.5f);
                beanRatios.set(bean, replacement);
            }
        }
    }

    private static void requireReturn(Method method, Class<?> expected)
            throws NoSuchMethodException {
        if (method.getReturnType() != expected) {
            throw new NoSuchMethodException(method.toString() + " return type must be " + expected);
        }
    }
}
