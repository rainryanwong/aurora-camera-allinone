package com.aurora.camera.compat.gripmenu;

import com.aurora.camera.compat.BuildInfo;
import com.aurora.camera.compat.Host;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import static com.aurora.camera.compat.gripmenu.GripMenuRuntime.*;

/** Apply the existing menu upgrade to saved camera layouts for this stock. */
public final class SavedCameraMenus implements MenuMigration.Runtime {
    public final Method available;
    public final MenuMigration migration = new MenuMigration(this);
    private final Field menuCamera,parent;
    private final Method menuKey,savedMenu,saveMenu,parentContains,parentEdit,parentPut,parentCommit;
    public SavedCameraMenus(Host host) throws ReflectiveOperationException {
        String menu=BuildInfo.LEGACY_CAMERA ? "u2.y" : "u2.u";
        Class<?> base=host.type("com.android.camera.data.data.c"),parentType=host.type("Xh.a");
        available=m(host,menu,"T",void.class,false,int.class,ArrayList.class);
        savedMenu=m(host,menu,"U",List.class,false,int.class);menuKey=m(host,menu,"getKey",String.class,false,int.class);
        saveMenu=m(host,menu,"Y",void.class,false,ArrayList.class,boolean.class);
        menuCamera=f(host,menu,"a",int.class);parent=f(host,base.getName(),"mParentDataItem",parentType);
        parentContains=m(host,parentType.getName(),"f",boolean.class,false,String.class);
        parentEdit=m(host,parentType.getName(),"g",parentType,false);
        parentPut=m(host,parentType.getName(),"r",parentType,false,String.class,String.class);
        parentCommit=m(host,parentType.getName(),"c",void.class,false);
    }
    @Override public int camera(Object component){return(Integer)read(menuCamera,component);}
    @Override public String key(Object component,int mode){return(String)call(menuKey,component,mode);}
    @Override public boolean marked(Object component,String key){return(Boolean)call(parentContains,read(parent,component),key);}
    @SuppressWarnings("unchecked") @Override public List<Integer> saved(Object component,int mode){return(List<Integer>)call(savedMenu,component,mode);}
    @Override public void save(Object component,ArrayList<Integer> values){call(saveMenu,component,values,false);}
    @Override public void mark(Object component,String key){Object data=read(parent,component);call(parentEdit,data);call(parentPut,data,key,"done");call(parentCommit,data);}
}
