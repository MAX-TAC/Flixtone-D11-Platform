package com.techgenius.tvoslauncher;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.usage.UsageStats;
import android.app.usage.UsageStatsManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.PixelFormat;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

/** Adapted from tvOS 14973fc: saved Accessibility history + UsageStats. Flat UI, no ADB/blur. */
public final class RecentAppsOverlay {
    private static FrameLayout activeRoot;
    private static WindowManager activeWindow;
    private static Activity activeActivity;
    private static final class Item {String pkg,label;int task=-1;android.graphics.drawable.Drawable icon;}
    private static SharedPreferences prefs(Context c){return c.getSharedPreferences("recents",Context.MODE_PRIVATE);}
    static boolean launchable(Context c,String pkg){return pkg!=null&&!pkg.equals(c.getPackageName())&&Model.launchIntent(c,pkg)!=null;}
    static void recordAppUsed(Context c,String pkg,boolean explicit) {
        if(!launchable(c,pkg)||pkg.equals("com.android.systemui"))return;
        SharedPreferences sp=prefs(c);if(!explicit&&System.currentTimeMillis()-sp.getLong("closed_"+pkg,0)<5000)return;
        List<String> order=new ArrayList<>();order.add(pkg);for(String p:sp.getString("order","").split(","))if(!p.isEmpty()&&!p.equals(pkg)&&order.size()<24)order.add(p);
        sp.edit().putString("order",String.join(",",order)).remove("closed_"+pkg).apply();
    }
    @SuppressWarnings("deprecation") private static List<Item> items(Context c) {
        LinkedHashSet<String> order=new LinkedHashSet<>();Map<String,Integer> tasks=new HashMap<>();SharedPreferences sp=prefs(c);
        // getAppTasks() only exposes our own tasks. REAL_GET_TASKS is required for this cross-app list.
        if(c.checkSelfPermission("android.permission.REAL_GET_TASKS")==PackageManager.PERMISSION_GRANTED)try{
            ActivityManager am=(ActivityManager)c.getSystemService(Context.ACTIVITY_SERVICE);
            for(ActivityManager.RecentTaskInfo task:am.getRecentTasks(32,ActivityManager.RECENT_IGNORE_UNAVAILABLE)){
                ComponentName component=task.baseIntent.getComponent();if(component==null)continue;String pkg=component.getPackageName();
                if(sp.getLong("closed_"+pkg,0)==0&&launchable(c,pkg)){order.add(pkg);tasks.put(pkg,task.persistentId);}
            }
        }catch(RuntimeException e){android.util.Log.w("FlixToneHome","Task list unavailable");}
        for(String pkg:sp.getString("order","").split(","))if(!pkg.isEmpty()&&sp.getLong("closed_"+pkg,0)==0)order.add(pkg);
        try{
            UsageStatsManager usm=(UsageStatsManager)c.getSystemService(Context.USAGE_STATS_SERVICE);long now=System.currentTimeMillis();List<UsageStats> stats=usm.queryUsageStats(UsageStatsManager.INTERVAL_BEST,now-7*86400000L,now);
            if(stats!=null){stats.sort((a,b)->Long.compare(b.getLastTimeUsed(),a.getLastTimeUsed()));for(UsageStats s:stats)if(s.getLastTimeUsed()>sp.getLong("closed_"+s.getPackageName(),0))order.add(s.getPackageName());}
        }catch(RuntimeException e){android.util.Log.d("FlixToneHome","Usage access unavailable");}
        List<Item> result=new ArrayList<>();for(String pkg:order){if(!launchable(c,pkg))continue;try{Item i=new Item();i.pkg=pkg;i.task=tasks.getOrDefault(pkg,-1);android.content.pm.ApplicationInfo ai=c.getPackageManager().getApplicationInfo(pkg,0);i.label=c.getPackageManager().getApplicationLabel(ai).toString();i.icon=c.getPackageManager().getApplicationIcon(ai);result.add(i);if(result.size()==24)break;}catch(PackageManager.NameNotFoundException ignored){}}
        return result;
    }
    public static boolean isShowing(){return activeRoot!=null;}
    public static void show(Context c){
        if(isShowing()){dismiss();return;}
        if(PowerService.instance!=null){try{
            PowerService svc=PowerService.instance;WindowManager wm=(WindowManager)svc.getSystemService(Context.WINDOW_SERVICE);FrameLayout layer=layer(svc);
            WindowManager.LayoutParams p=new WindowManager.LayoutParams(-1,-1,WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,PixelFormat.TRANSLUCENT);p.gravity=Gravity.CENTER;wm.addView(layer,p);activeRoot=layer;activeWindow=wm;populate(svc,layer);return;
        }catch(RuntimeException e){dismiss();}}
        Ui.start(c,new Intent(c,RecentAppsActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_NO_ANIMATION));
    }
    static void attach(Activity a){dismiss();FrameLayout layer=layer(a);a.setContentView(layer);activeRoot=layer;activeActivity=a;populate(a,layer);}
    private static FrameLayout layer(Context c){FrameLayout root=new FrameLayout(c){@Override public boolean dispatchKeyEvent(KeyEvent e){if(e.getKeyCode()==KeyEvent.KEYCODE_BACK){if(e.getAction()==KeyEvent.ACTION_UP)dismiss();return true;}return super.dispatchKeyEvent(e);}};root.setBackgroundColor(0xee1a1a1a);root.setFocusableInTouchMode(true);return root;}
    private static void populate(Context c,FrameLayout root){
        LinearLayout content=Ui.column(c);Ui.pad(content,28);root.addView(content,new FrameLayout.LayoutParams(-1,-1));Ui.add(content,Ui.text(c,I18n.t(c,"Недавние приложения","Recent apps"),28));
        Ui.add(content,Ui.text(c,I18n.t(c,"OK — переключиться · Вниз — закрыть · Назад — вернуться","OK — switch · Down — close · Back — return"),16));
        Ui.add(content,Ui.text(c,I18n.t(c,"Список основан на истории запуска; процессы могут быть выгружены Android","Based on launch history; Android may have already reclaimed a process"),14));
        HorizontalScrollView scroll=new HorizontalScrollView(c);LinearLayout row=Ui.row(c);scroll.addView(row);content.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        Ui.work(()->{List<Item> found=items(c);Ui.MAIN.post(()->{if(activeRoot!=root)return;
            if(found.isEmpty())row.addView(Ui.text(c,I18n.t(c,"Пока нет приложений","No recent apps"),20));
            for(Item item:found){LinearLayout card=Ui.column(c);card.setGravity(Gravity.CENTER);Ui.pad(card,8);Ui.focusable(card);ImageView icon=new ImageView(c);icon.setImageDrawable(item.icon);card.addView(icon,new LinearLayout.LayoutParams(Ui.dp(c,60),Ui.dp(c,60)));android.widget.TextView label=Ui.text(c,item.label,17);label.setMaxLines(2);card.addView(label);
                android.widget.Button open=Ui.button(c,I18n.t(c,"Открыть","Open"),()->switchTo(c,item));Ui.add(card,open);
                android.widget.Button close=Ui.button(c,I18n.t(c,"Закрыть","Close"),()->close(c,item,card,row));close.setEnabled(canStop(c,item.pkg));Ui.add(card,close);
                card.setOnClickListener(v->switchTo(c,item));card.setNextFocusDownId(close.getId());LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(Ui.dp(c,180),-2);p.setMargins(8,12,8,12);row.addView(card,p);
            }if(row.getChildCount()>0)row.getChildAt(0).requestFocus();root.setOnKeyListener((v,k,e)->{if(k==KeyEvent.KEYCODE_BACK){if(e.getAction()==KeyEvent.ACTION_UP)dismiss();return true;}return false;});
        });});
    }
    private static void switchTo(Context c,Item item){
        if(item.task>=0)try{((ActivityManager)c.getSystemService(Context.ACTIVITY_SERVICE)).moveTaskToFront(item.task,0);recordAppUsed(c,item.pkg,true);dismiss();return;}catch(RuntimeException ignored){}
        if(Model.launch(c,item.pkg))dismiss();
    }
    static boolean canStop(Context c,String pkg){
        if(!launchable(c,pkg)||c.checkSelfPermission("android.permission.FORCE_STOP_PACKAGES")!=PackageManager.PERMISSION_GRANTED)return false;
        // Never stop core system UI, the IME, or any HOME provider from a recents card.
        if(pkg.equals("android")||pkg.equals("com.android.systemui")||pkg.contains("inputmethod")||pkg.contains("permissioncontroller"))return false;
        for(android.content.pm.ResolveInfo ri:c.getPackageManager().queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),0))if(pkg.equals(ri.activityInfo.packageName))return false;return true;
    }
    private static void close(Context c,Item item,View card,LinearLayout row){
        if(!canStop(c,item.pkg))return;card.setEnabled(false);Ui.work(()->{
            boolean ok=false;try{ActivityManager.class.getMethod("forceStopPackage",String.class).invoke(c.getSystemService(Context.ACTIVITY_SERVICE),item.pkg);ok=true;}catch(Exception e){android.util.Log.w("FlixToneHome","Cannot stop package",e);}
            boolean stopped=ok;Ui.MAIN.post(()->{if(stopped){prefs(c).edit().putLong("closed_"+item.pkg,System.currentTimeMillis()).apply();int index=row.indexOfChild(card);row.removeView(card);if(row.getChildCount()>0)row.getChildAt(Math.max(0,Math.min(index,row.getChildCount()-1))).requestFocus();else dismiss();}else{card.setEnabled(true);Ui.message(c,I18n.t(c,"Не удалось закрыть приложение","Cannot close app"));}});
        });
    }
    public static void dismiss(){FrameLayout root=activeRoot;WindowManager wm=activeWindow;Activity a=activeActivity;activeRoot=null;activeWindow=null;activeActivity=null;if(root!=null&&wm!=null)try{wm.removeViewImmediate(root);}catch(RuntimeException ignored){}if(a!=null&&!a.isFinishing())a.finish();}
    static void detach(Activity a){if(activeActivity==a){activeActivity=null;activeRoot=null;activeWindow=null;}}
}
