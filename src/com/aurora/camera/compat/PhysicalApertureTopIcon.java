package com.aurora.camera.compat;

import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CaptureResult;
import android.os.SystemClock;
import com.aurora.camera.diagnostics.HookDiagnostics;
import com.aurora.camera.compat.aperture.AperturePort;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Optional;

/** Bind stock top-menu item 3392 to the active physical lens on 2230. */
final class PhysicalApertureTopIcon {
    private static final int PORTRAIT_MODE = 0xab;
    private static final int AI_MODE = 168;
    private final Method portraitSetup, aiSetup, setup, actualCamera;
    private final AutoApertureLabel autoLabel;
    private volatile Object previewOwner;
    private int previewMode;
    private volatile AutoReading autoReading;

    /** Tied to one preview setup and one enabled AUTO binding. */
    private static final class AutoReading {
        final Object owner;
        final int mainCamera;
        final String mainId;
        long nextSample;
        volatile float sampled = Float.NaN;
        float displayed = Float.NaN;

        AutoReading(Object owner, int mainCamera) {
            this.owner = owner;
            this.mainCamera = mainCamera;
            this.mainId = Integer.toString(mainCamera);
        }
    }
    private boolean watchingAi;
    private String aiFixedValue;
    private final Method masterChanged, inactive, moduleMode, bind, nativeIcon, selectedValue;
    private final Method registry, ultraWide, tele, ultraTele, characteristics, top, refresh;
    private final Field bindingMode, builder, drawable, disabled, componentRole, multiCamera, cameraCharacteristics;
    private final Method applyRole, manager, cameraDevice, latestResult, sample, consumeSample;
    private final Field sessionId, mainId, sampleOwner;
    // The stock SAT interceptor delivers changes on the main thread alongside top-bar binding.
    private Object owner, awaitingMainRole;
    private int mode, role;
    private String fixedValue;
    private volatile Object watchedOwner;
    private volatile String sampledId;
    private String displayedId;
    private int inspectedSession=-1;
    private boolean logicalSession;
    private String directValue;

    PhysicalApertureTopIcon(Host h) throws ReflectiveOperationException {
        Class<?> module=h.type("com.android.camera.module.Camera2Module")
                .getMethod("onPreviewMetaDataUpdate",android.hardware.camera2.CaptureResult.class).getDeclaringClass();
        autoLabel=new AutoApertureLabel(h);
        setup=h.method(module,"appendModuleExternalASD",h.type("com.android.camera.module.interceptor.base.a"));
        actualCamera=h.method(module,"getActualCameraId");
        portraitSetup=h.method("com.android.camera.features.mode.portrait.PortraitModule",
                "appendModuleExternalASD",h.type("com.android.camera.module.interceptor.base.a"));
        aiSetup=h.method("com.android.camera.features.mode.ai.AiModule",
                "appendModuleExternalASD",h.type("com.android.camera.module.interceptor.base.a"));
        masterChanged=h.method(module,"onSATMasterIdChanged",int.class);
        inactive=h.method(module,"onInactive");
        moduleMode=h.method(module,"getModuleIndex");
        manager=h.method(module,"getCameraManager");
        cameraDevice=h.method(manager.getReturnType(),"S");
        latestResult=h.method(cameraDevice.getReturnType(),"B");
        sample=h.method("s6.m0","parseComplexValueManually",CaptureResult.class);
        consumeSample=h.method("s6.m0","consumeResultOnMainThreadIfDataChanged");
        sampleOwner=h.field("s6.m0","e");
        bind=h.method("X9.F3","invoke",Object.class);
        bindingMode=h.field("X9.F3","b");
        builder=h.field("X9.F3","a");
        drawable=h.field("b5.j$a","a");
        disabled=h.field("b5.j$a","i");
        componentRole=h.field("v2.k","r");
        multiCamera=h.field("v2.k","s");
        sessionId=h.field("v2.k","b");
        mainId=h.field("v2.k","K");
        applyRole=h.method("v2.k","s",int.class);
        nativeIcon=h.method("v2.k","v",String.class);
        selectedValue=h.method("com.android.camera.data.data.c","getComponentValue",int.class);
        registry=h.method(BuildInfo.LENS_PROVIDER_OWNER,BuildInfo.LENS_PROVIDER_METHOD);
        ultraWide=h.method(BuildInfo.LENS_PROVIDER_OWNER,"j");
        tele=h.method(BuildInfo.LENS_PROVIDER_OWNER,"q");
        ultraTele=h.method(BuildInfo.LONG_TELE_OWNER,BuildInfo.LONG_TELE_METHOD);
        characteristics=h.method(BuildInfo.LENS_PROVIDER_OWNER,"M",int.class);
        cameraCharacteristics=h.field(characteristics.getReturnType(),"d");
        top=h.method("R6.o1","a");
        refresh=h.method("R6.o1","b1",int[].class);
    }

    private String fixedAperture(int activeRole) throws ReflectiveOperationException {
        Method lens=activeRole==1?ultraWide:activeRole==3?tele:activeRole==4?ultraTele:null;
        if(lens==null)return null;
        Object cameras=registry.invoke(null);
        int id=(Integer)lens.invoke(cameras);
        if(id<0)return null;
        return singleAperture(cameraInfo(id));
    }

    private CameraCharacteristics cameraInfo(int id) throws ReflectiveOperationException {
        Object caps=characteristics.invoke(registry.invoke(null),id);
        return caps==null?null:(CameraCharacteristics)cameraCharacteristics.get(caps);
    }

    private String singleAperture(CameraCharacteristics info) {
        if(info==null)return null;
        float[] values=info.get(CameraCharacteristics.LENS_INFO_AVAILABLE_APERTURES);
        return values!=null&&values.length==1&&values[0]>0?Float.toString(values[0]):null;
    }

    private void stopWatching(){
        if(watchingAi){
            watchingAi=false;
            aiFixedValue=null;
            AperturePort.clearAiFixedLens();
        }
        watchedOwner=null;
        sampledId=null;
        displayedId=null;
    }

    private String nonSatValue(Object component,int itemMode) throws ReflectiveOperationException {
        int id=sessionId.getInt(component);
        if(id<0)return null;
        if(id==mainId.getInt(component)){
            if(watchedOwner!=null)stopWatching();
            return null;
        }
        if(id!=inspectedSession){
            stopWatching();
            CameraCharacteristics info=cameraInfo(id);
            logicalSession=info!=null&&!info.getPhysicalCameraIds().isEmpty();
            directValue=logicalSession?null:singleAperture(info);
            inspectedSession=info==null?-1:id;
        }
        if(!logicalSession)return directValue;
        if(owner==null||mode!=itemMode)return null;
        if(watchedOwner!=owner){
            stopWatching();
            watchedOwner=owner;
            Object camera=cameraDevice.invoke(manager.invoke(owner));
            CaptureResult latest=camera==null?null:(CaptureResult)latestResult.invoke(camera);
            if(latest!=null)sampledId=latest.get(CaptureResult.LOGICAL_MULTI_CAMERA_ACTIVE_PHYSICAL_ID);
        }
        return reportedLensValue();
    }

    private String reportedLensValue() throws ReflectiveOperationException {
        displayedId=sampledId;
        if(displayedId==null)return null;
        // Registry IDs are integers. Compare with the reported ID before consulting each lens.
        Object cameras=registry.invoke(null);
        for(Method lens:new Method[]{ultraWide,tele,ultraTele}){
            int physical=(Integer)lens.invoke(cameras);
            if(physical>=0&&displayedId.equals(Integer.toString(physical)))return singleAperture(cameraInfo(physical));
        }
        return null;
    }

    private void refreshIcon() throws ReflectiveOperationException {
        Optional<?> panel=(Optional<?>)top.invoke(null);
        if(panel.isPresent())refresh.invoke(panel.get(),new int[]{3392});
    }

    private void clearAutoReading() {
        autoReading=null;
        autoLabel.setValue(Float.NaN);
    }

    private void watchAuto(Object component,Object item,int itemMode) throws ReflectiveOperationException {
        Object current=previewOwner;
        if(current==null || previewMode!=itemMode || disabled.getBoolean(item)
                || !"-1.0".equals(selectedValue.invoke(component,itemMode))
                || drawable.getInt(item)!=(Integer)nativeIcon.invoke(component,"-1.0")){
            if(autoReading!=null)clearAutoReading();
            return;
        }
        int main=mainId.getInt(component);
        AutoReading reading=autoReading;
        if(main>=0 && (reading==null || reading.owner!=current || reading.mainCamera!=main)){
            autoLabel.setValue(Float.NaN);
            autoReading=new AutoReading(current,main);
        }
    }

    private void sampleAuto(Object interceptor,CaptureResult result) throws ReflectiveOperationException {
        AutoReading reading=autoReading;
        if(reading==null)return;
        long now=SystemClock.uptimeMillis();
        if(now<reading.nextSample || sampleOwner.get(interceptor)!=reading.owner)return;
        reading.nextSample=now+500;
        String physical=result.get(CaptureResult.LOGICAL_MULTI_CAMERA_ACTIVE_PHYSICAL_ID);
        boolean main=physical!=null ? physical.equals(reading.mainId)
                : (Integer)actualCamera.invoke(reading.owner)==reading.mainCamera;
        Float value=main ? result.get(CaptureResult.LENS_APERTURE) : null;
        reading.sampled=value!=null && Float.isFinite(value) && value>0 ? value : Float.NaN;
    }

    private boolean publishAuto(Object interceptor) throws IllegalAccessException {
        AutoReading reading=autoReading;
        if(reading==null)return false;
        float value=reading.sampled;
        if(Float.compare(reading.displayed,value)==0 || sampleOwner.get(interceptor)!=reading.owner)return false;
        reading.displayed=value;
        autoLabel.setValue(value);
        return true;
    }

    void install() {
        autoLabel.install();
        HookDiagnostics.hookMethod(setup,new StrictHook(){
            @Override protected void before(MethodHookParam p)throws Throwable{
                clearAutoReading();
                previewMode=(Integer)moduleMode.invoke(p.thisObject);
                previewOwner=p.thisObject;
            }
        });
        // Portrait keeps the same vendor SAT role when its bokeh camera switches physical lenses.
        // Its module installs this sampler before delivering results, independently of SAT changes.
        HookDiagnostics.hookMethod(portraitSetup,new StrictHook(){
            @Override protected void before(MethodHookParam p){
                stopWatching();
                watchedOwner=p.thisObject;
            }
        });
        HookDiagnostics.hookMethod(aiSetup,new StrictHook(){
            @Override protected void before(MethodHookParam p){
                stopWatching();
                watchingAi=true;
                watchedOwner=p.thisObject;
            }
        });
        HookDiagnostics.hookMethod(masterChanged,new StrictHook(){
            @Override protected void before(MethodHookParam p)throws Throwable{
                int nextMode=(Integer)moduleMode.invoke(p.thisObject);
                int nextRole=(Integer)p.args[0];
                if(watchedOwner!=null&&watchedOwner!=p.thisObject)stopWatching();
                if(owner==p.thisObject&&mode==nextMode&&role==nextRole)return;
                clearAutoReading();
                awaitingMainRole=null;
                fixedValue=fixedAperture(nextRole);
                owner=p.thisObject;
                mode=nextMode;
                role=nextRole;
                p.setObjectExtra("physicalApertureChanged",Boolean.TRUE);
            }
            @Override protected void after(MethodHookParam p)throws Throwable{
                if(p.hasThrowable()||p.getObjectExtra("physicalApertureChanged")==null)return;
                refreshIcon();
            }
        });
        HookDiagnostics.hookMethod(inactive,new StrictHook(){
            @Override protected void before(MethodHookParam p){
                if(previewOwner==p.thisObject){previewOwner=null;clearAutoReading();}
                if(watchedOwner==p.thisObject)stopWatching();
                if(owner==p.thisObject){owner=null;fixedValue=null;awaitingMainRole=null;inspectedSession=-1;}
            }
        });
        HookDiagnostics.hookMethod(sample,new StrictHook(){
            @Override protected void after(MethodHookParam p)throws Throwable{
                if(p.hasThrowable())return;
                CaptureResult result=(CaptureResult)p.args[0];
                sampleAuto(p.thisObject,result);
                Object watched=watchedOwner;
                if(watched==null||sampleOwner.get(p.thisObject)!=watched)return;
                String id=result.get(CaptureResult.LOGICAL_MULTI_CAMERA_ACTIVE_PHYSICAL_ID);
                if(id!=null&&!id.equals(sampledId))sampledId=id;
            }
        });
        HookDiagnostics.hookMethod(consumeSample,new StrictHook(){
            @Override protected void after(MethodHookParam p)throws Throwable{
                if(p.hasThrowable())return;
                boolean redraw=publishAuto(p.thisObject);
                String id=sampledId;
                if(watchedOwner!=null&&id!=null&&!id.equals(displayedId)&&!p.hasThrowable()
                        &&sampleOwner.get(p.thisObject)==watchedOwner){
                    if(watchingAi){
                        aiFixedValue=reportedLensValue();
                        AperturePort.updateAiFixedLens(aiFixedValue);
                    }else displayedId=id;
                    redraw=true;
                }
                if(redraw)refreshIcon();
            }
        });
        HookDiagnostics.hookMethod(applyRole,new StrictHook(){
            @Override protected void after(MethodHookParam p)throws Throwable{
                // With the menu closed, stock can update this component one result after the lens event.
                if(p.thisObject!=awaitingMainRole||p.hasThrowable()||componentRole.getInt(p.thisObject)!=2)return;
                awaitingMainRole=null;
                refreshIcon();
            }
        });
        HookDiagnostics.hookMethod(bind,new StrictHook(){
            @Override protected void after(MethodHookParam p)throws Throwable{
                if(p.hasThrowable())return;
                Object component=p.args[0];
                int itemMode=bindingMode.getInt(p.thisObject);
                Object item=builder.get(p.thisObject);
                bindPhysicalIcon(component,itemMode,item);
                watchAuto(component,item,itemMode);
            }
        });
    }

    private void bindPhysicalIcon(Object component,int itemMode,Object item) throws ReflectiveOperationException {
        boolean sat=multiCamera.getBoolean(component);
        String value;
        if(itemMode==PORTRAIT_MODE || itemMode==AI_MODE && watchingAi){
            value=itemMode==AI_MODE?aiFixedValue:reportedLensValue();
            if(value==null)return;
            drawable.setInt(item,(Integer)nativeIcon.invoke(component,value));
            disabled.setBoolean(item,true);
            return;
        }
        if(sat){
            if(watchedOwner!=null)stopWatching();
            if(owner==null||mode!=itemMode)return;
            value=role==2?(String)selectedValue.invoke(component,mode):fixedValue;
        }else value=nonSatValue(component,itemMode);
        if(value==null)return;
        drawable.setInt(item,(Integer)nativeIcon.invoke(component,value));
        if(!sat||fixedValue!=null)disabled.setBoolean(item,true);
        else if(disabled.getBoolean(item)&&componentRole.getInt(component)!=2)awaitingMainRole=component;
    }
}
