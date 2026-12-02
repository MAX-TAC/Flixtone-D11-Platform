package com.techgenius.tvoslauncher;

import android.app.Activity;
import android.content.Context;
import android.os.Bundle;

abstract class BaseActivity extends Activity {
    @Override protected void attachBaseContext(Context base) { super.attachBaseContext(I18n.wrap(base)); }
    @Override protected void onCreate(Bundle state) { super.onCreate(state); Ui.fullscreen(this); }
    final String t(String ru, String en) { return I18n.t(this, ru, en); }
}
