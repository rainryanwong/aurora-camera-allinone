package com.aurora.camera.compat;

import android.content.res.Resources;
import android.view.View;

final class DirectorResources {
    private DirectorResources() {}
    static int monitorSize(View owner) {
        return owner.getResources().getDimensionPixelSize(Integer.parseInt(BuildInfo.DIRECTOR_MONITOR_SIZE));
    }
    static int id(View owner,String name) {
        int id=owner.getResources().getIdentifier(name,"id",owner.getContext().getPackageName());
        if(id==0)throw new Resources.NotFoundException("Director view "+name);
        return id;
    }
}
