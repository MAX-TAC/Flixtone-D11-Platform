package com.techgenius.tvoslauncher;

import android.content.Context;
import android.content.pm.PackageManager;

/** Checks existing Android permissions; never opens a debug port or grants permissions. */
final class AndroidPermissions {
    private static boolean has(Context c, String permission) {
        return c != null && c.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED;
    }
    static boolean hasWriteSecureSettings(Context c) { return has(c, "android.permission.WRITE_SECURE_SETTINGS"); }
    static boolean hasDumpPermission(Context c) { return has(c, "android.permission.DUMP"); }
    static boolean hasVolumeLongPressPermission(Context c) { return has(c, "android.permission.SET_VOLUME_KEY_LONG_PRESS_LISTENER"); }
}
