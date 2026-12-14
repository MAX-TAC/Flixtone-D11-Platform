package com.projectorlauncher;

/** Управление переворотом проекции через системное свойство + запасной вендорный API. */
final class Projector {

    private Projector() {
    }

    static int getMode() {
        try {
            Object t = Class.forName("com.trd.android.api.TrdManager").getMethod("getInstance").invoke(null);
            Object ss = t.getClass().getMethod("getSystemSetting").invoke(t);
            return (Integer) ss.getClass().getMethod("GetProjectorMode").invoke(ss);
        } catch (Throwable e) {
            return 0;
        }
    }

    /** 0=норм, 1=флип(потолок), 2=зеркало(сзади), 3=оба. */
    static void setMode(int mode) {
        // основной путь: свойство, читает hwtrd_service
        try {
            Runtime.getRuntime().exec(new String[]{"su", "0", "setprop",
                    "persist.rjpj.projector.mode", String.valueOf(mode)});
        } catch (Throwable ignored) {
        }
        // запасной: вендорный API (если классы вдруг доступны)
        try {
            Object t = Class.forName("com.trd.android.api.TrdManager").getMethod("getInstance").invoke(null);
            Object ss = t.getClass().getMethod("getSystemSetting").invoke(t);
            ss.getClass().getMethod("SetProjectorMode", int.class).invoke(ss, mode);
        } catch (Throwable ignored) {
        }
    }
}
