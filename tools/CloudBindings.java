import com.aurora.camera.compat.editor.abi250.Dex250.Index;
import java.io.IOException;
final class CloudBindings {
    static void emit(Index dex) throws IOException {
        CameraRole.emit("CLOUD_FETCH", CameraRole.find(dex,"LXe/","(Ljava/lang/String;Z)Ljava/util/List;",null,
                "CloudConfig::DataRequester","request network, module: "));
        CameraRole.emit("CLOUD_RESPONSE",CameraRole.find(dex,"Lef/","(Ljava/lang/Object;)Ljava/lang/Object;",
                "77cf85720c5b74dcd36793a7d0daf52d0481a72fc24df9eda3a1ef4f884f5f81","CloudConfig::HttpRequestHandler"));
        CameraRole.emit("CLOUD_RESULT",CameraRole.find(dex,"LUe/","(Ljava/lang/Object;)V",
                "b8cf6016c7cda77e0eb8c0eec92f5f0528ba419a5a37825e4f0f557495863b94"));
        CameraRole.emit("CLOUD_ERROR",CameraRole.find(dex,"LUe/","(Ljava/lang/Throwable;)V",
                "3fcb97ab9c162c85b3dcb1559e7705e2419026000c8e4af9c2c14c7489f9c3df"));
        CameraRole.emit("CLOUD_WATERMARK",CameraRole.find(dex,"LGg/","(Z)V",null,"filterData: E ","filterData: delete "));
        CameraRole.emit("CLOUD_VIDEO_WM",CameraRole.find(dex,"LGg/","()V",null,"VideoWmManager"));
        var hal = CameraRole.find(dex, "L", "()V", null, "camera_hal", "pref_last_request_time_hal_clouddata");
        var field = hal.fieldAt(0);
        int[] code = hal.code();
        // R8 merged the HAL refresh (default arm) and a master-live task (case 0).
        // Resolve the discriminator and verify the split before using it at runtime.
        if (field == null || !field.owner.equals(hal.owner) || !field.type.equals("I") ||
                (code[0] & 255) != 0x52 || (code[2] & 255) != 0x2b)
            throw new IOException("Unknown HAL refresh dispatch: " + hal.id());
        int table = 2 + (code[3] | code[4] << 16);
        if (code[table] != 0x0100 || code[table+1] != 1 || code[table+2] != 0 || code[table+3] != 0)
            throw new IOException("Unknown HAL refresh cases: " + hal.id());
        int other = 2 + (code[table+4] | code[table+5] << 16);
        boolean halDefault = false;
        for (int pc = 5; pc < other; pc += com.aurora.camera.compat.editor.abi250.Dex250.width(code, pc))
            if ("camera_hal".equals(hal.stringAt(pc))) halDefault = true;
        if (!halDefault) throw new IOException("HAL refresh not in default arm: " + hal.id());
        CameraRole.emit("CLOUD_HAL_REFRESH", hal);
        FilterPanelBindings.text("CLOUD_HAL_TASK_FIELD", field.name);
        CameraRole.emit("CLOUD_PUSH_REFRESH", CameraRole.find(dex, "L",
                "(Landroid/content/Context;Lcom/miui/camerainfra/push/core/PushMessage;)V",
                null, "CloudConfigRequestDelayTime", "CloudConfigModule"));
    }
}
