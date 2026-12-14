package com.projectorlauncher;
import android.app.Activity;
import android.os.Bundle;
public class OverlayActivity extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setWindowAnimations(0);
        getWindow().getDecorView().setSystemUiVisibility(5894);
        overridePendingTransition(0,0);
    }
    @Override public void finish() {
        getWindow().setWindowAnimations(0);
        super.finish();
        overridePendingTransition(0,0);
    }
}
