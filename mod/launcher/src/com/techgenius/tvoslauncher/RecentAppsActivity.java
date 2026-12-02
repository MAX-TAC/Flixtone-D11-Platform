package com.techgenius.tvoslauncher;

import android.os.Bundle;

public final class RecentAppsActivity extends BaseActivity {
    @Override public void onCreate(Bundle state){super.onCreate(state);RecentAppsOverlay.attach(this);}
    @Override protected void onNewIntent(android.content.Intent i){super.onNewIntent(i);RecentAppsOverlay.dismiss();}
    @Override public void onBackPressed(){RecentAppsOverlay.dismiss();}
    @Override protected void onDestroy(){RecentAppsOverlay.detach(this);super.onDestroy();}
}
