package com.projectorlauncher;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Toast;

public class MainActivity extends Activity {

    static MainActivity instance;
    HomeView home;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        instance = this;
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().getDecorView().setSystemUiVisibility(5894);
        if (!"1".equals(Prefs.getStr(this, "setup_done", ""))) {
            setContentView(new SetupView(this));
        } else {
            showHome();
        }
    }

    void showHome() {
        home = new HomeView(this);
        setContentView(home);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (home != null) {
            home.resumeHome();
            home.collapse();
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (home != null) home.collapse();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (instance == this) instance = null;
    }

    @Override protected void onPause() {
        if (home!=null) home.pauseHome();
        super.onPause();
    }
}
