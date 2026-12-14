package com.projectorlauncher;

import android.app.Activity;
import android.os.Bundle;
import android.view.Window;
import android.view.WindowManager;

/** Диспетчер запущенных приложений (открывается по долгому HOME). */
public class RecentsActivity extends OverlayActivity {

    static RecentsActivity instance;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setContentView(new RecentsView(this));
        instance = this;
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (instance == this) instance = null;
    }

    /** Плавно растворяем окно и закрываемся (для HOME). */
    void fadeAndFinish() {
        try {
            android.view.View v = getWindow().getDecorView();
            v.animate().alpha(0f).setDuration(200).withEndAction(new Runnable() {
                @Override public void run() { finish(); }
            }).start();
        } catch (Throwable t) {
            finish();
        }
    }

    @Override
    public void finish() {
        try {
            if (android.os.Build.VERSION.SDK_INT >= 34) {
                overrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE, 0, 0);
            }
        } catch (Throwable ignored) { }
        super.finish();
        try { overridePendingTransition(0, 0); } catch (Throwable ignored) { }
    }
}
