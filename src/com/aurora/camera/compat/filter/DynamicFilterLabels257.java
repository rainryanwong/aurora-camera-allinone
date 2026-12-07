package com.aurora.camera.compat.filter;

import com.aurora.camera.diagnostics.HookDiagnostics;

import android.view.View;
import com.aurora.camera.compat.BuildInfo;
import com.aurora.camera.compat.Host;
import com.aurora.camera.compat.StrictHook;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;

/** Apply the component row's native string-name contract to filter text and accessibility. */
final class DynamicFilterLabels257 {
    private final Method bind,label,accessibility,describe,selection,findHolder;
    private final Field resourceName,labelName,adapterRows,adapterOwner,panelRows,panelView,view;
    DynamicFilterLabels257(Host host,LutRuntime229 runtime)throws ReflectiveOperationException{
        bind=host.method(BuildInfo.FP_LABEL_OWNER,BuildInfo.FP_LABEL_METHOD,host.type("com.android.camera.data.data.d"));
        label=host.method(BuildInfo.FP_LABEL_OWNER,"h",String.class);
        accessibility=host.method(BuildInfo.FP_ADAPTER,"x",View.class,int.class,boolean.class,boolean.class);
        describe=host.method(BuildInfo.FP_ADAPTER,"y",View.class,String.class,host.type(BuildInfo.FP_ADAPTER+"$e"),boolean.class);
        selection=host.method(BuildInfo.FP_PANEL,BuildInfo.FP_NOTIFY_METHOD,int.class,int.class);
        findHolder=host.method("androidx.recyclerview.widget.RecyclerView","findViewHolderForAdapterPosition",int.class);
        resourceName=host.field("com.android.camera.data.data.d","l");labelName=host.field("com.android.camera.data.data.d","o");
        adapterRows=host.field(BuildInfo.FP_ADAPTER,"f");adapterOwner=host.field(BuildInfo.FP_ADAPTER,"e");
        panelRows=host.field(BuildInfo.FP_PANEL,BuildInfo.FP_ROWS);panelView=host.field(BuildInfo.FP_PANEL,BuildInfo.FP_LIST);
        view=host.field("androidx.recyclerview.widget.RecyclerView$C","itemView");
    }
    private String name(Object row)throws IllegalAccessException{
        return resourceName.getInt(row)==-1?(String)labelName.get(row):null;
    }
    void install(){
        // I.m otherwise clears l == -1 rows, even though d.u reads their o name.
        HookDiagnostics.hookMethod(bind,new StrictHook(){@Override protected void before(MethodHookParam p)throws Throwable{
            String name=name(p.args[0]);if(name==null)return;
            label.invoke(p.thisObject,name);p.setResult(null);
        }});
        // Both normal binding and selecting a row call x. Use its native
        // string-name counterpart, including the selected announcement.
        HookDiagnostics.hookMethod(accessibility,new StrictHook(){@Override protected void before(MethodHookParam p)throws Throwable{
            View item=(View)p.args[0];if(item==null||!(item.getTag() instanceof Integer))return;
            Object row=((List<?>)adapterRows.get(p.thisObject)).get((Integer)item.getTag());
            String name=name(row);if(name==null)return;
            describe.invoke(null,item,name,adapterOwner.get(p.thisObject),(Boolean)p.args[2]);p.setResult(null);
        }});
        // Zs resets the previous row directly, without going through x.
        HookDiagnostics.hookMethod(selection,new StrictHook(){@Override protected void after(MethodHookParam p)throws Throwable{
            if(p.hasThrowable())return;
            List<?> rows=(List<?>)panelRows.get(p.thisObject);int previous=(Integer)p.args[0];
            Object list=panelView.get(p.thisObject);if(rows==null||list==null||previous<0||previous>=rows.size()||previous==(Integer)p.args[1])return;
            String name=name(rows.get(previous));if(name==null)return;
            Object holder=findHolder.invoke(list,previous);if(holder!=null)((View)view.get(holder)).setContentDescription(name);
        }});
    }
}
