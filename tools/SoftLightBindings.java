import com.aurora.camera.compat.editor.abi250.Dex250;
import com.aurora.camera.compat.editor.abi250.Dex250.Index;
import java.io.IOException;
import java.util.LinkedHashSet;

final class SoftLightBindings {
    static void emit(Index dex) throws IOException {
        String rowDescriptor="(Landroid/view/View;ZIILandroid/widget/LinearLayout$LayoutParams;I)V";
        var row=CameraRole.find(dex,"Lp5/",rowDescriptor,null);
        CameraRole.emit("SOFT_ROW",row);
        var columns=new LinkedHashSet<String>();
        int[] code=row.code();
        for(int pc=0;pc<code.length;pc+=Dex250.width(code,pc)) {
            var f=row.fieldAt(pc);
            if(f!=null && f.owner.equals(row.owner) && f.type.equals("Landroid/widget/LinearLayout;")) columns.add(f.name);
        }
        if(columns.size()!=1)throw new IOException("Ambiguous soft-light parent "+columns);
        System.out.println("SOFT_COLUMN\t"+columns.iterator().next());
        var control=dex.clazz("Lcom/android/camera/ui/TopAlertSlideSwitchButton;");
        var listener=control.methods.stream().filter(m->m.name.equals("setSlideSwitchListener")).findFirst().orElseThrow();
        String type=listener.descriptor.substring(1,listener.descriptor.indexOf(')'));
        System.out.println("SOFT_LISTENER\t"+CameraRole.binary(type));
        var effect=dex.clazz("Lcom/xiaomi/camera/effect/EffectController;");
        var attach=effect.methods.stream().filter(m->m.name.equals("s0") && m.descriptor.endsWith(";)V")).findFirst().orElseThrow();
        String renderer=attach.descriptor.substring(1,attach.descriptor.indexOf(')'));
        CameraRole.emit("SOFT_WRITE",CameraRole.find(dex,renderer,"(LKu/d;[Ljava/lang/Object;)V",null));
        CameraRole.emit("SOFT_TOGGLE",CameraRole.find(dex,renderer,"(LKu/d;Z)V",null));
        var theme=dex.clazz("Lq9/b;").methods.stream().filter(m->m.name.equals("f") && m.descriptor.startsWith("()Lr9/")).findFirst().orElseThrow();
        System.out.println("SOFT_THEME\t"+CameraRole.binary(theme.descriptor.substring(2)));
    }
}
