package com.aurora.camera.compat;

import java.util.HashMap;
import java.util.Map;

/** Resolve only the Night settings symbols selected from the bundled camera at build time. */
final class ImageNightSymbols implements Host.Symbols {
    private final Map<String,String> names = new HashMap<>();
    private ImageNightSymbols() {
        for (String entry : BuildInfo.IMAGE_NIGHT_NAMES.split(",")) {
            String[] pair = entry.split("=",2);
            names.put(pair[0],pair[1]);
        }
    }
    static Host bind(Host original) {
        return new Host(original.loader,original.moduleApkPath,new ImageNightSymbols());
    }
    public String typeName(String name) { return names.getOrDefault(name,name); }
    public String methodName(String owner,String name,String params) {
        return names.getOrDefault(owner+"#"+name+params,name);
    }
    public String fieldName(String owner,String name) { return name; }
    public int[] resourceConstants(String id) { return null; }
}
