package com.aurora.camera.compat;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;

/** Reflection helper for uniquely typed host fields. */
public final class FilterContract {
    private FilterContract() {}

    public static Field fieldOfType(Class<?> owner, Class<?> type) throws NoSuchFieldException {
        Field found = null;
        for (Field f : owner.getDeclaredFields()) {
            if (f.getType() != type || Modifier.isStatic(f.getModifiers())) continue;
            if (found != null) throw new NoSuchFieldException("Multiple fields of " + type + " in " + owner);
            found = f;
        }
        if (found == null) throw new NoSuchFieldException("No field of " + type + " in " + owner);
        found.setAccessible(true);
        return found;
    }
}
