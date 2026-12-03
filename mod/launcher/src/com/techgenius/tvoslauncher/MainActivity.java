package com.techgenius.tvoslauncher;

import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import java.util.List;

public final class MainActivity extends BaseActivity {
    private HomeDashboard dashboard;private WeatherView weather;private LinearLayout dock;private ImageView wallpaper;private boolean active;private long lastMenu;private String renderedLocale;
    private final Runnable tick=new Runnable(){public void run(){if(!active)return;dashboard.update();weather.update();Weather.refresh(MainActivity.this,()->{if(active)weather.update();});Ui.MAIN.postDelayed(this,60000-System.currentTimeMillis()%60000);}};
    private final Runnable setupLaunch=()->{if(active&&!Model.setup(this))openSetup();};
    @Override public void onCreate(Bundle state) {super.onCreate(state);build();}
    // Keep a real, rendered HOME underneath setup instead of finishing an empty HOME window.
    private void openSetup(){Ui.start(this,new Intent(this,SetupActivity.class));}
    private void build() {
        renderedLocale=I18n.locale(this).toLanguageTag();
        FrameLayout root=new FrameLayout(this);root.setBackgroundColor(Ui.BG);wallpaper=new ImageView(this);wallpaper.setScaleType(ImageView.ScaleType.CENTER_CROP);root.addView(wallpaper,new FrameLayout.LayoutParams(-1,-1));
        LinearLayout content=Ui.column(this);Ui.pad(content,24);root.addView(content,new FrameLayout.LayoutParams(-1,-1));
        LinearLayout top=Ui.row(this);weather=new WeatherView(this);weather.setOnClickListener(v->startActivity(new Intent(this,SettingsActivity.class).putExtra("page","weather")));top.addView(weather);
        top.addView(new View(this),new LinearLayout.LayoutParams(0,1,1));top.addView(Ui.button(this,t("Источники","Inputs"),()->Inputs.show(this)));top.addView(Ui.button(this,t("Настройки","Settings"),()->startActivity(new Intent(this,SettingsActivity.class))));content.addView(top);
        dashboard=new HomeDashboard(this);content.addView(dashboard,new LinearLayout.LayoutParams(-1,0,1));
        HorizontalScrollView scroll=new HorizontalScrollView(this);scroll.setHorizontalScrollBarEnabled(false);scroll.setClipToPadding(false);Ui.pad(scroll,4);dock=Ui.row(this);scroll.addView(dock);content.addView(scroll,new LinearLayout.LayoutParams(-1,Ui.dp(this,116)));
        View all=Ui.button(this,t("Все приложения","All apps"),()->startActivity(new Intent(this,AllAppsActivity.class)));LinearLayout.LayoutParams ap=new LinearLayout.LayoutParams(Ui.dp(this,240),Ui.dp(this,48));ap.gravity=Gravity.CENTER;content.addView(all,ap);
        setContentView(root);
    }
    @Override protected void onResume(){super.onResume();if(dashboard==null)return;if(!I18n.locale(this).toLanguageTag().equals(renderedLocale)){recreate();return;}active=true;Ui.MAIN.removeCallbacks(tick);tick.run();loadDock();WallpaperManager2.load(this,wallpaper);if(getIntent().getBooleanExtra("inputs",false)){getIntent().removeExtra("inputs");Inputs.show(this);}Ui.MAIN.removeCallbacks(setupLaunch);if(!Model.setup(this))Ui.MAIN.postDelayed(setupLaunch,200);}
    @Override protected void onNewIntent(Intent i){super.onNewIntent(i);setIntent(i);if(i.getBooleanExtra("inputs",false)){i.removeExtra("inputs");Inputs.show(this);}}
    @Override protected void onPause(){active=false;Ui.MAIN.removeCallbacks(tick);Ui.MAIN.removeCallbacks(setupLaunch);super.onPause();}
    private void loadDock(){Ui.work(()->{List<Model.App> apps=Model.apps(this);List<String> ids=Model.dock(this,apps);Ui.MAIN.post(()->{if(!active||isDestroyed())return;dock.removeAllViews();for(String id:ids)for(Model.App a:apps)if(a.pkg.equals(id))dock.addView(appCard(a));if(dock.getChildCount()>0)dock.getChildAt(0).requestFocus();});});}
    private View appCard(Model.App app) {
        LinearLayout card=Ui.column(this);Ui.pad(card,8);card.setGravity(Gravity.CENTER);Ui.focusable(card);ImageView icon=new ImageView(this);icon.setImageDrawable(app.icon);card.addView(icon,new LinearLayout.LayoutParams(Ui.dp(this,58),Ui.dp(this,58)));
        android.widget.TextView label=Ui.text(this,app.label,14);label.setSingleLine();label.setEllipsize(android.text.TextUtils.TruncateAt.END);card.addView(label);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(Ui.dp(this,126),-1);p.setMargins(4,2,4,2);card.setLayoutParams(p);card.setOnClickListener(v->Model.launch(this,app.pkg));card.setOnLongClickListener(v->{startActivity(new Intent(this,AllAppsActivity.class).putExtra("edit_dock",true));return true;});return card;
    }
    @Override public boolean onKeyUp(int keyCode,KeyEvent e){if(keyCode==KeyEvent.KEYCODE_MENU&&PowerService.instance==null){long now=android.os.SystemClock.uptimeMillis();if(now-lastMenu<500){lastMenu=0;RecentAppsOverlay.show(this);}else lastMenu=now;return true;}return super.onKeyUp(keyCode,e);}
    @Override public void onBackPressed(){if(dock!=null&&dock.getChildCount()>0)dock.getChildAt(0).requestFocus();}
}
