package com.projectorlauncher;

import android.content.Context;
import android.content.SharedPreferences;

/** Настройки лаунчера. */
final class Prefs {
    static final String NAME = "settings";

    private Prefs() {
    }

    static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(NAME, Context.MODE_PRIVATE);
    }

    static String getStr(Context c, String k, String def) {
        return sp(c).getString(k, def);
    }

    static void putStr(Context c, String k, String v) {
        sp(c).edit().putString(k, v).apply();
    }
}
