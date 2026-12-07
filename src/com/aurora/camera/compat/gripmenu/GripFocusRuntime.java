package com.aurora.camera.compat.gripmenu;

import android.graphics.Point;
import android.graphics.Rect;
import android.view.KeyEvent;
import com.aurora.camera.compat.Host;
import com.aurora.camera.compat.BuildInfo;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import static com.aurora.camera.compat.gripmenu.GripMenuRuntime.*;

/** Grip half-press uses the focus manager attached to the current camera module. */
public class GripFocusRuntime implements GripPolicy.Runtime {
    private static final String ACTIVE="aurora.compat.grip.active";
    public final GripPolicy grip=new GripPolicy(this);
    public final Method keyDown,keyUp,lock,cancel,cancelVideo,cancelStreet,cancelPhoto,cancelDual;
    private final Field managerField,moduleIndex,focusRect,focusPoint;
    private final Class<?> nativeFocusType;
    private final Method focusSupported,getFocus,getFocusMode,focusProtocol,focusVm,center,notify,focusLock,focusStart,focusCancel,logger;

    public GripFocusRuntime(Host host) throws ReflectiveOperationException {
        boolean legacy=BuildInfo.LEGACY_CAMERA;
        Class<?> module=host.type("com.android.camera.module.Camera2Module")
                .getMethod("onPreviewMetaDataUpdate",android.hardware.camera2.CaptureResult.class).getDeclaringClass();
        Class<?> manager=host.field(module,"mCameraManager").getType();
        Class<?> focus=host.method(manager,"p0").getReturnType();
        nativeFocusType=host.type(legacy ? "v6.q" : "v6.p");
        keyDown=m(host,module.getName(),"onKeyDown",boolean.class,false,int.class,KeyEvent.class);
        keyUp=m(host,module.getName(),"onKeyUp",boolean.class,false,int.class,KeyEvent.class);
        lock=m(host,module.getName(),"handleLockFocus",void.class,false);
        cancel=m(host,module.getName(),"cancelFocus",void.class,false,boolean.class);
        cancelVideo=m(host,"com.android.camera.module.VideoBase","cancelFocus",void.class,false,boolean.class);
        cancelStreet=m(host,"com.android.camera.features.mode.street.StreetModule","cancelFocus",void.class,false,boolean.class);
        cancelPhoto=m(host,"com.xiaomi.camera.module.PhotoBase","cancelFocus",void.class,false,boolean.class);
        cancelDual=m(host,"com.xiaomi.microfilm.dualcam.mode.DualVideoModuleBase","cancelFocus",void.class,false,boolean.class);
        managerField=f(host,module.getName(),"mCameraManager",manager);moduleIndex=f(host,module.getName(),"mModuleIndex",int.class);
        focusSupported=m(host,manager.getName(),"a1",boolean.class,false);getFocus=m(host,manager.getName(),"p0",focus,false);
        getFocusMode=m(host,nativeFocusType.getName(),"getFocusMode",int.class,false);
        focusRect=f(host,nativeFocusType.getName(),"N",Rect.class);focusPoint=f(host,nativeFocusType.getName(),"P",Point.class);
        focusProtocol=m(host,"R6.u0","b",host.type("R6.u0"),true);
        focusVm=m(host,"R6.u0",legacy ? "Vm" : "fn",void.class,false,int.class,int.class,int.class);
        center=m(host,nativeFocusType.getName(),"j0",void.class,false);
        notify=m(host,module.getName(),"notifyFocusAreaUpdate",void.class,false,boolean.class);
        focusLock=m(host,manager.getName(),"Y0",void.class,false,boolean.class);
        focusStart=m(host,nativeFocusType.getName(),"l0",void.class,false,int.class);
        focusCancel=m(host,focus.getName(),"cancelFocus",void.class,false,boolean.class);
        logger=m(host,"com.android.camera.log.Log","v",void.class,true,String.class,String.class);
    }

    @Override public boolean active(Object owner){return Boolean.TRUE.equals(XposedHelpers.getAdditionalInstanceField(owner,ACTIVE));}
    @Override public void active(Object owner,boolean value){XposedHelpers.setAdditionalInstanceField(owner,ACTIVE,value);}
    @Override public Object manager(Object owner){return read(managerField,owner);}
    @Override public boolean canFocus(Object manager){return(Boolean)call(focusSupported,manager);}
    @Override public Object focus(Object manager){return call(getFocus,manager);}
    @Override public boolean nativeFocus(Object focus){return nativeFocusType.isInstance(focus);}
    @Override public int focusMode(Object focus){return(Integer)call(getFocusMode,focus);}
    @Override public Rect focusRect(Object focus){return(Rect)read(focusRect,focus);}
    @Override public Point focusPoint(Object focus){return(Point)read(focusPoint,focus);}
    @Override public Object focusUi(){return call(focusProtocol,null);}
    @Override public void focusUi(Object ui,int type,int x,int y){call(focusVm,ui,type,x,y);}
    @Override public void centerFocus(Object focus){call(center,focus);}
    @Override public void notifyFocus(Object owner,boolean value){call(notify,owner,value);}
    @Override public int mode(Object owner){return(Integer)read(moduleIndex,owner);}
    @Override public void focusLock(Object manager,boolean value){call(focusLock,manager,value);}
    @Override public void originalLock(Object owner)throws Throwable{XposedBridge.invokeOriginalMethod(lock,owner,new Object[0]);}
    @Override public void startFocus(Object focus,int type){call(focusStart,focus,type);}
    @Override public void cancelNative(Object focus,boolean value){call(focusCancel,focus,value);}
    @Override public void log(String message){call(logger,null,"AuroraN1G",message);}
}
