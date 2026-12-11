package com.aurora.camera.compat;

import android.content.res.Resources;
import android.graphics.drawable.Drawable;
import android.hardware.camera2.CaptureRequest;
import com.aurora.camera.diagnostics.HookDiagnostics;
import com.aurora.camera.diagnostics.ObservedReplacement;
import dalvik.system.PathClassLoader;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** Restores Aurora's 0xcc path folded out of the 2230 camera. */
final class MicrofilmMultiCamera implements HookPlan {
    private static final String MODE = "com.xiaomi.microfilm.dualcam.mode.";
    private static final int MULTI = 204;
    static final String LAB_OPTION = "aurora_microfilm_physical_lenses";
    private final Options229 options;
    private final Method templateClick;
    private final ThreadLocal<Boolean> choosingTemplate = new ThreadLocal<>();
    private volatile boolean openGrid, physicalLenses;
    private final Method supported, populate, enterMode, factory, dualFactory, data, cameras, cameraSources;
    private final Method modeItem;
    private final Field modeItemData, modeTitle;
    private final Method ultraWide, wide, shortTele, longTele, front, slot, channels, tiles, createTile, tileBridge;
    private final Method switchGrid, render, animating, thumbnails, reload, callback, paused, review;
    private final Method bottom, modeBottom, gridBottom, restoreGrid, requestFrame, recordActive, resetSelection;
    private final Method ratio, gridRatio, applyShutter, styledShutter, nativeShutter;
    private final Field shutterMode;
    private final Method topItems, appendReselect, saveModeSupported, saveButton, appendButton;
    private final Method displayRatio, renderRect, bitmapRect, setPreviewSize, setIconResource, processorReady;
    private final Method savedRecordType, setRecordType;
    private final Method resumeCameraPreview;
    private final Field cameraId, previewRequest, selectedSlot;
    private final Object wideSlot, shortTeleSlot, periscopeSlot, tenTimesSlot;
    private final Field recordType;
    private volatile int mainId = -1, shortTeleId = -1, periscopeId = -1;
    private final String modulePath;
    private Resources iconResources;
    private int reselectIcon;
    private final ThreadLocal<Integer> nextRatio = new ThreadLocal<>();
    private final MultiCameraSaveSelector saveSelector;
    private final Method topFrame, topMode, topRelease;
    private final Field topView, topCurrentMode;
    private final Field grid, selection, rows, configurations, slotOf, windows, mainFrame, animatingRender;
    private final Constructor<?> tileDecorator;
    private final Constructor<?> vpItem, gridModule, sourceManager, sourceRow, selectedRow;
    private final Object index1, index2, up, down, mainSource, subSource;
    private final ThreadLocal<Resources> templates = new ThreadLocal<>();
    private volatile boolean active;
    private volatile Object views;

    MicrofilmMultiCamera(Host h) throws ReflectiveOperationException {
        options = new Options229(h);
        templateClick = h.method("Ms.e", "onClick", android.view.View.class);
        supported = h.method("Pe.b", "O0");
        populate = h.method("Ms.e", "Ps");
        vpItem = h.type("com.xiaomi.microfilm.vlogpro.vp.VPItem").getConstructor(Drawable.class, String.class);
        enterMode = h.method("u2.T", "b0", int.class);
        factory = h.method(MODE + "DualCamModuleEntry", "getModule");
        modeItem = h.method(MODE + "DualCamModuleEntry", "getModeItem");
        modeItemData = h.field("Y4.a", "a");
        modeTitle = h.field("com.android.camera.data.data.d", "l");
        dualFactory = h.method("com.xiaomi.camera.dualvideo.DualVideoModuleEntry", "getModule");
        gridModule = h.type(MODE + "DualVideoGridModule").getConstructor();
        data = h.method("com.android.camera.data.data.D", "g");
        grid = h.field("v2.E", "a");
        resetSelection = h.method("v2.E", "m");
        selection = h.field("v2.E", "c");
        rows = h.field("v2.E$a", "a");
        cameras = h.method("v6.e", "R");
        ultraWide = h.method("v6.e", "j");
        wide = h.method("v6.e", "e");
        shortTele = h.method("v6.e", "q");
        longTele = h.method("v6.e", "K");
        front = h.method("v6.e", "z");
        cameraSources = h.method("f3.e", "f");
        sourceManager = h.type("f3.e").getConstructor();
        configurations = h.field("f3.e", "a");
        Class<?> layout = h.type("e3.H");
        slot = h.method("f3.e", "d", int.class);
        recordType = h.field("v2.E", "b");
        wideSlot = slot.invoke(null, 1);
        shortTeleSlot = slot.invoke(null, 2);
        periscopeSlot = slot.invoke(null, 3);
        tenTimesSlot = slot.invoke(null, 4);
        selectedSlot = h.field("f3.i", "a");
        cameraId = h.field("l9.a", "a");
        previewRequest = h.field("l9.C0", "z");
        resumeCameraPreview = h.method("l9.C0", "p0");
        sourceRow = h.type("f3.e$a").getConstructor(layout, int.class, float.class, float.class, String.class);
        slotOf = h.field("f3.e$a", "a");
        selectedRow = h.type("f3.i").getConstructor(h.type("f3.h"), layout, layout);
        index1 = h.field("f3.h", "b").get(null);
        index2 = h.field("f3.h", "c").get(null);
        up = h.field(layout, "g").get(null);
        down = h.field(layout, "h").get(null);
        mainSource = h.field("f3.g", "b").get(null);
        subSource = h.field("f3.g", "c").get(null);
        channels = h.method("v2.E", "k");
        tiles = h.method("e3.B", "e");
        windows = h.field("e3.B", "a");
        createTile = h.method("e3.B", "a", layout);
        PathClassLoader bridgeLoader = new PathClassLoader(h.requireModuleResources(), h.loader);
        Class<?> bridge = Class.forName("com.aurora.camera.features.multicam.GridWindow", false, bridgeLoader);
        tileDecorator = Class.forName("com.aurora.camera.features.multicam.GridTile", false, bridgeLoader)
                .getConstructor(h.type("e3.f"));
        tileBridge = bridge.getMethod("create", h.type("e3.B"), layout);
        topItems = h.method(MODE + "a", "e");
        displayRatio = h.method("A8.O", "d", int.class, int.class);
        renderRect = h.method("K2.f", "i", int.class);
        bitmapRect = h.method("K2.b", "o", int.class);
        setPreviewSize = h.method("k6.f", "G", android.util.Size.class);
        processorReady = h.method("e3.Z", "isProcessorReady", h.type("Nu.f"));
        setIconResource = h.method("com.airbnb.lottie.LottieAnimationView", "setImageResource", int.class);
        savedRecordType = h.method("com.android.camera.data.data.g", "s");
        setRecordType = h.method("v2.E", "q", int.class);
        modulePath = h.requireModuleResources();
        saveSelector = new MultiCameraSaveSelector(h, savedRecordType);
        topFrame = h.method("X9.c0", "notifyAfterFrameAvailable", int.class);
        topMode = h.method("X9.c0", "provideAnimateElement", int.class, List.class, int.class);
        topRelease = h.method("X9.c0", "unRegisterProtocol");
        topView = h.field("X9.c0", "n");
        topCurrentMode = h.field("X9.c0", "k");
        appendReselect = Class.forName("com.aurora.camera.features.multicam.ReselectButton", false, bridgeLoader)
                .getMethod("append", ArrayList.class);
        saveModeSupported = h.method("v2.F", "isSupportMode", int.class);
        saveButton = h.method("X9.k5", "h");
        appendButton = h.method("E1.U2", "f", saveButton.getReturnType(), ArrayList.class);
        String base = MODE + "DualVideoModuleBase";
        switchGrid = h.method(base, "switchToGridWindow", int.class);
        render = h.method(base, "getRenderManager");
        animating = h.method(base, "isRenderAnimating");
        mainFrame = h.field(base, "mMainFrameIsAvailable");
        animatingRender = h.field("e3.Z", "q");
        thumbnails = h.method(base, "switchThumbnailFunction", boolean.class);
        callback = h.method("com.android.camera.module.v", "getModuleCallback");
        paused = h.method("com.android.camera.module.Y", "isActivityPaused");
        reload = h.method("Ph.b", "e", h.type("com.android.camera.module.X"), boolean.class, int.class);
        review = h.method(MODE + "DualVideoRecordModule", "onReviewCancelClicked");
        recordActive = h.method(MODE + "DualVideoRecordModule", "onActive");
        bottom = h.method(base, "showModeSwitchLayout", boolean.class);
        modeBottom = h.method(MODE + "a", "g");
        gridBottom = bridge.getMethod("bottom");
        ratio = h.method("Cw.A", "h");
        gridRatio = bridge.getMethod("previewRatio");
        nativeShutter = h.method("A8.h", "k", h.type("v2.J0"));
        styledShutter = h.method("A9.l", "h", h.type("v2.J0"), h.type("A8.h"));
        shutterMode = h.field("v2.J0", "a");
        applyShutter = bridge.getMethod("shutter", h.type("A8.h"));
        restoreGrid = bridge.getMethod("restoreGrid", h.type("e3.Z"));
        requestFrame = bridge.getMethod("requestFrame", callback.getReturnType());
    }

    public String id() { return "stock2230.microfilm.multi-camera"; }

    @SuppressWarnings("unchecked")
    public void install() {
        HookDiagnostics.hookMethod(resumeCameraPreview, new StrictHook() {
            protected void before(MethodHookParam p) throws Throwable {
                if (!active) return;
                int id = cameraId.getInt(p.thisObject);
                if (id != mainId && id != shortTeleId && id != periscopeId) return;
                Object state = data.invoke(null);
                if (grid.getBoolean(state)) return;
                CaptureRequest.Builder builder = (CaptureRequest.Builder) previewRequest.get(p.thisObject);
                if (builder == null) return;
                Object selected = selection.get(state);
                synchronized (selected) {
                    List<?> selectedRows = (List<?>) rows.get(selected);
                    if (recordType.getInt(state) == 1 && selectedRows.size() == 2) {
                        int first = stabilizedLens(selectedRows.get(0));
                        int second = stabilizedLens(selectedRows.get(1));
                        if (first >= 0 && second >= 0 && first != second && (id == first || id == second)) {
                            // The stock 2230 request builder treats EIS and OIS as mutually exclusive.
                            builder.set(CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE, CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE_OFF);
                            builder.set(CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE, CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE_ON);
                        }
                    }
                    if (id != periscopeId) return;
                    for (Object row : selectedRows) {
                        Object lens = selectedSlot.get(row);
                        if (lens == periscopeSlot || lens == tenTimesSlot) {
                            // Both recorders consume this same periscope stream.
                            builder.set(CaptureRequest.CONTROL_ZOOM_RATIO, lens == tenTimesSlot ? 2f : 1f);
                            break;
                        }
                    }
                }
            }
        });
        HookDiagnostics.hookMethod(supported, ObservedReplacement.returnConstant(true));
        HookDiagnostics.hookMethod(modeItem, new StrictHook() {
            protected void after(MethodHookParam p) throws Throwable {
                if (!p.hasThrowable()) modeTitle.setInt(modeItemData.get(p.getResult()), 0x7f140b8e);
            }
        });
        HookDiagnostics.hookMethod(populate, new StrictHook() {
            protected void before(MethodHookParam p) throws Throwable {
                templates.set((Resources) p.thisObject.getClass().getMethod("getResources").invoke(p.thisObject));
            }
            protected void after(MethodHookParam p) { templates.remove(); }
        });
        HookDiagnostics.hookMethod(vpItem, new StrictHook() {
            protected void before(MethodHookParam p) {
                Resources res = templates.get();
                if (res != null && res.getString(0x7f14104f).equals(p.args[1]))
                    p.args[1] = res.getString(0x7f140b8e);
            }
        });
        HookDiagnostics.hookMethod(templateClick, new StrictHook() {
            protected void before(MethodHookParam p) { choosingTemplate.set(true); }
            protected void after(MethodHookParam p) { choosingTemplate.remove(); }
        });
        HookDiagnostics.hookMethod(enterMode, new StrictHook() {
            protected void before(MethodHookParam p) throws Throwable {
                if ((Integer) p.args[0] == MULTI) {
                    if (!active) startSession();
                    if (physicalLenses && Boolean.TRUE.equals(choosingTemplate.get())) openGrid = true;
                } else if (active) {
                    endSession();
                }
            }
        });
        HookDiagnostics.hookMethod(dualFactory, new StrictHook() {
            protected void before(MethodHookParam p) throws Throwable { if (active) endSession(); }
        });
        HookDiagnostics.hookMethod(factory, new StrictHook() {
            protected void before(MethodHookParam p) throws Throwable {
                if (!active) startSession();
                Object state = data.invoke(null);
                String saveType = (String) savedRecordType.invoke(null);
                setRecordType.invoke(state, "STANDALONE".equals(saveType) ? 2 : 1);
                if (openGrid) {
                    openGrid = false;
                    grid.setBoolean(state, true);
                }
                if (grid.getBoolean(state)) p.setResult(gridModule.newInstance());
            }
        });
        HookDiagnostics.hookMethod(resetSelection, new StrictHook() {
            protected void before(MethodHookParam p) throws Throwable {
                if (!active) return;
                Object selected = selection.get(p.thisObject);
                synchronized (selected) {
                    if (((List<?>) rows.get(selected)).isEmpty()) fillSelection(p.thisObject, selected);
                }
            }
        });
        HookDiagnostics.hookMethod(cameraSources, new StrictHook() {
            protected void before(MethodHookParam p) {
                if (active && views != null) p.setResult(views);
            }
        });
        HookDiagnostics.hookMethod(channels, new StrictHook() {
            protected void before(MethodHookParam p) throws Throwable {
                if (active && grid.getBoolean(p.thisObject)) {
                    Object provider = cameras.invoke(null);
                    ConcurrentHashMap<Object, Integer> routes = new ConcurrentHashMap<>();
                    routes.put(mainSource, (Integer) ultraWide.invoke(provider));
                    routes.put(subSource, (Integer) front.invoke(provider));
                    p.setResult(routes);
                }
            }
        });
        HookDiagnostics.hookMethod(tiles, new StrictHook() {
            protected void before(MethodHookParam p) throws Throwable {
                if (!active) return;
                List<Object> items = (List<Object>) windows.get(p.thisObject);
                if (items.isEmpty()) {
                    for (Object row : (List<?>) configurations.get(views))
                        items.add(tileDecorator.newInstance(tileBridge.invoke(null, p.thisObject, slotOf.get(row))));
                }
                p.setResult(null);
            }
        });
        HookDiagnostics.hookMethod(createTile, new StrictHook() {
            protected void before(MethodHookParam p) throws Throwable {
                if (active) p.setResult(tileBridge.invoke(null, p.thisObject, p.args[0]));
            }
        });
        HookDiagnostics.hookMethod(switchGrid, new StrictHook() {
            protected void before(MethodHookParam p) throws Throwable {
                if (!active) return;
                Object module = p.thisObject, state = data.invoke(null);
                Optional<?> manager = (Optional<?>) render.invoke(module);
                if (!grid.getBoolean(state) && mainFrame.getBoolean(module)
                        && !(Boolean) animating.invoke(module) && manager.isPresent()
                        && !animatingRender.getBoolean(manager.get())) {
                    thumbnails.invoke(module, true);
                    grid.setBoolean(state, true);
                    restoreGrid.invoke(null, manager.get());
                    Object activity = callback.invoke(module);
                    requestFrame.invoke(null, activity);
                    reload.invoke(null, module, paused.invoke(activity), p.args[0]);
                }
                p.setResult(null);
            }
        });
        HookDiagnostics.hookMethod(review, new StrictHook() {
            protected void before(MethodHookParam p) throws Throwable {
                if (active) {
                    switchGrid.invoke(p.thisObject, 2);
                    p.setResult(null);
                }
            }
        });
        HookDiagnostics.hookMethod(recordActive, new StrictHook() {
            protected void after(MethodHookParam p) throws Throwable {
                if (active && !p.hasThrowable()) bottom.invoke(p.thisObject, false);
            }
        });
        StrictHook updateSelector = new StrictHook() {
            protected void after(MethodHookParam p) throws Throwable {
                android.view.View bar = (android.view.View) topView.get(p.thisObject);
                if (!p.hasThrowable() && active && bar != null && topCurrentMode.getInt(p.thisObject) == MULTI
                        && grid.getBoolean(data.invoke(null))) saveSelector.show(bar);
                else saveSelector.hide();
            }
        };
        HookDiagnostics.hookMethod(saveSelector.writeType, new StrictHook() {
            protected void after(MethodHookParam p) throws Throwable {
                if (!p.hasThrowable()) saveSelector.refresh();
            }
        });
        HookDiagnostics.hookMethod(topMode, updateSelector);
        HookDiagnostics.hookMethod(topFrame, updateSelector);
        HookDiagnostics.hookMethod(topRelease, new StrictHook() {
            protected void before(MethodHookParam p) { saveSelector.hide(); }
        });
        HookDiagnostics.hookMethod(topItems, new StrictHook() {
            protected void after(MethodHookParam p) throws Throwable {
                if (!p.hasThrowable()) {
                    appendButton.invoke(null, saveButton.invoke(null), p.getResult());
                    appendReselect.invoke(null, p.getResult());
                }
            }
        });
        HookDiagnostics.hookMethod(setIconResource, new StrictHook() {
            protected void before(MethodHookParam p) {
                if (!active || (Integer) p.args[0] != 0x7f08058a) return;
                android.widget.ImageView view = (android.widget.ImageView) p.thisObject;
                if (iconResources == null) {
                    iconResources = android.content.res.XModuleResources.createInstance(modulePath, null);
                    reselectIcon = iconResources.getIdentifier("multicam_reselect", "drawable", "com.aurora.camera.compat");
                }
                view.setImageDrawable(iconResources.getDrawableForDensity(reselectIcon,
                        view.getResources().getDisplayMetrics().densityDpi, null));
                p.setResult(null);
            }
        });
        HookDiagnostics.hookMethod(saveModeSupported, new StrictHook() {
            protected void before(MethodHookParam p) {
                if ((Integer) p.args[0] == MULTI) p.setResult(true);
            }
        });
        HookDiagnostics.hookMethod(displayRatio, new StrictHook() {
            protected void before(MethodHookParam p) throws Throwable {
                if ((Integer) p.args[0] == MULTI && active && grid.getBoolean(data.invoke(null)))
                    p.setResult(gridRatio.invoke(null));
            }
        });
        // In 2230 all six callers discard h() and immediately pass a constant to
        // one of these three consumers. Restore the value at that argument.
        HookDiagnostics.hookMethod(ratio, new StrictHook() {
            protected void before(MethodHookParam p) throws Throwable {
                if (active && grid.getBoolean(data.invoke(null))) {
                    int value = (Integer) gridRatio.invoke(null);
                    nextRatio.set(value);
                    p.setResult(value);
                }
            }
        });
        StrictHook consumeRatio = new StrictHook() {
            protected void before(MethodHookParam p) {
                Integer value = nextRatio.get();
                if (value == null) return;
                nextRatio.remove();
                p.args[0] = value;
            }
        };
        HookDiagnostics.hookMethod(renderRect, consumeRatio);
        HookDiagnostics.hookMethod(bitmapRect, consumeRatio);
        HookDiagnostics.hookMethod(setPreviewSize, new StrictHook() {
            protected void before(MethodHookParam p) {
                Integer value = nextRatio.get();
                if (value == null) return;
                nextRatio.remove();
                if (value == 0) p.args[0] = new android.util.Size(1440, 1080);
            }
        });
        HookDiagnostics.hookMethod(processorReady, new StrictHook() {
            protected void before(MethodHookParam p) throws Throwable {
                // Stock 14U skips the EGL 16:9 test for its multi-camera grid.
                // A null surface argument takes that same branch in 2230 while
                // retaining its texture readiness, animation and empty-list checks.
                if (active && p.args[0] != null && grid.getBoolean(data.invoke(null)))
                    p.args[0] = null;
            }
        });
        StrictHook chooseShutter = new StrictHook() {
            protected void after(MethodHookParam p) throws Throwable {
                if (active && !p.hasThrowable() && shutterMode.getInt(p.args[0]) == MULTI
                        && grid.getBoolean(data.invoke(null)))
                    applyShutter.invoke(null, p.args.length == 1 ? p.thisObject : p.args[1]);
            }
        };
        HookDiagnostics.hookMethod(nativeShutter, chooseShutter);
        HookDiagnostics.hookMethod(styledShutter, chooseShutter);
        HookDiagnostics.hookMethod(modeBottom, new StrictHook() {
            protected void before(MethodHookParam p) throws Throwable {
                if (active && grid.getBoolean(data.invoke(null))) p.setResult(gridBottom.invoke(null));
            }
        });
    }

    private int stabilizedLens(Object row) throws IllegalAccessException {
        Object lens = selectedSlot.get(row);
        if (lens == wideSlot) return mainId;
        if (lens == shortTeleSlot) return physicalLenses ? shortTeleId : mainId;
        if (lens == periscopeSlot || lens == tenTimesSlot) return periscopeId;
        return -1;
    }

    private void startSession() throws ReflectiveOperationException {
        physicalLenses = options.enabled(LAB_OPTION);
        views = auroraViews();
        active = true;
        Object state = data.invoke(null);
        Object selected = selection.get(state);
        synchronized (selected) { fillSelection(state, selected); }
    }

    @SuppressWarnings("unchecked")
    private void fillSelection(Object state, Object selected) throws ReflectiveOperationException {
        List<Object> list = (List<Object>) rows.get(selected);
        list.clear();
        list.add(selectedRow.newInstance(index1, slot.invoke(null, 0), up));
        list.add(selectedRow.newInstance(index2, slot.invoke(null, 2), down));
        grid.setBoolean(state, true);
    }

    private void endSession() throws ReflectiveOperationException {
        openGrid = false;
        active = false;
        Object state = data.invoke(null);
        Object selected = selection.get(state);
        synchronized (selected) {
            ((List<?>) rows.get(selected)).clear();
            resetSelection.invoke(state);
        }
    }

    @SuppressWarnings("unchecked")
    private Object auroraViews() throws ReflectiveOperationException {
        Object provider = cameras.invoke(null);
        int uw = (Integer) ultraWide.invoke(provider), main = (Integer) wide.invoke(provider);
        int tele = (Integer) longTele.invoke(provider), selfie = (Integer) front.invoke(provider);
        mainId = main;
        shortTeleId = physicalLenses ? (Integer) shortTele.invoke(provider) : -1;
        periscopeId = tele;
        Object result = sourceManager.newInstance();
        List<Object> list = (List<Object>) configurations.get(result);
        list.clear();
        addView(list, uw, 0.5f, 0.5f, "0.5X");
        addView(list, main, 1f, 1f, "1X");
        if (physicalLenses) {
            addView(list, shortTeleId, 3.2f, 3.2f, "3.2X");
        } else {
            addView(list, main, 2f, 1f, "2X");
        }
        addView(list, tele, 5f, 5f, "5X");
        addView(list, tele, 10f, 5f, "10X");
        addView(list, selfie, 1f, 1f, "front");
        return result;
    }

    private void addView(List<Object> list, int camera, float zoom, float nativeZoom, String label)
            throws ReflectiveOperationException {
        list.add(sourceRow.newInstance(slot.invoke(null, list.size()), camera, zoom, nativeZoom, label));
    }
}
