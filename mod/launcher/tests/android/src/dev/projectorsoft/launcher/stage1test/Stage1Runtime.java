package dev.projectorsoft.launcher.stage1test;

import android.app.Activity;
import android.app.Application;
import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Rect;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

/** A separate emulator-only APK. Captures real upstream/candidate screens and their original view geometry. */
public final class Stage1Runtime extends Instrumentation implements Application.ActivityLifecycleCallbacks {
    private Bundle args;
    private Activity resumed;
    private final List<String> visible=new ArrayList<>();
    private JSONObject evidence;
    private String name;
    @Override public void onCreate(Bundle b) { args=b; start(); }
    private void onMain(Runnable action) {
        Throwable[] failure={null};
        runOnMainSync(()->{try {action.run();}catch(Throwable e){failure[0]=e;}});
        if(failure[0]!=null)throw new RuntimeException(failure[0]);
    }
    private Class<?> appClass(String name) throws Exception {
        return Class.forName("com.techgenius.tvoslauncher."+name,true,getTargetContext().getClassLoader());
    }
    private Activity main() {
        try { return (Activity)appClass("MainActivity").getField("activeInstance").get(null); }
        catch(Exception e) { return null; }
    }
    private Activity await(String suffix) {
        long end=SystemClock.uptimeMillis()+30000;
        while(SystemClock.uptimeMillis()<end) {
            Activity[] found={null};
            onMain(()->{Activity a=suffix.equals("MainActivity")?main():resumed;
                if(a!=null&&!a.isFinishing()&&a.getClass().getSimpleName().equals(suffix)&&a.hasWindowFocus())found[0]=a;});
            if(found[0]!=null) { waitForIdleSync(); return found[0]; }
            SystemClock.sleep(100);
        }
        throw new AssertionError("No focused "+suffix);
    }
    @Override public void onStart() {
        Bundle result=new Bundle();
        try {
            if(!android.os.Build.HARDWARE.equals("ranchu")&&!android.os.Build.HARDWARE.equals("goldfish"))
                throw new AssertionError("Refusing a physical-device fixture");
            String fullScenario=args.getString("scenario");String flavor=args.getString("flavor");
            String language=fullScenario.endsWith("-ru")?"ru":"en";
            String scenario=fullScenario.replace("-ru","");
            name=flavor+"-"+fullScenario;evidence=new JSONObject();
            Context c=getTargetContext();
            ((Application)c.getApplicationContext()).registerActivityLifecycleCallbacks(this);
            c.getSharedPreferences("setup",0).edit().clear().putBoolean("setup_done",!scenario.equals("welcome")).commit();
            c.getSharedPreferences("settings",0).edit().clear().putString("lang",language)
                .putString("look_mode",scenario.equals("classic")?"classic":"scenes").putBoolean("clock_24h",true)
                .putString("clock_style",scenario.equals("rounded")?"rounded":scenario.equals("tall")?"tall":"duo").commit();
            c.getSharedPreferences("home",0).edit().clear().putBoolean("asked_default_home",true).putBoolean("cw_enabled",false).commit();
            c.getSharedPreferences("updates",0).edit().clear().putBoolean("auto_update",false).putLong("last_check_ms",System.currentTimeMillis()).commit();
            // Disable upstream's background permission-repair/watchdog during the visual comparison.
            c.getSharedPreferences("adb_state",0).edit().clear().putInt("adb_mode",0)
                .putBoolean("keep_alive_v207_default_on",true).putBoolean("keep_alive",false).commit();
            c.getSharedPreferences("recents",0).edit().clear().commit();
            appClass("I18n").getMethod("setLang",Context.class,String.class).invoke(null,c,language);
            c.getSharedPreferences("settings",0).edit().putBoolean("clock_24h",true).commit();
            getUiAutomation();
            Intent open=c.getPackageManager().getLaunchIntentForPackage(c.getPackageName());
            if(open==null)throw new AssertionError("No installer Open entry");
            onMain(()->c.startActivity(open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TASK)));
            Activity a=await(scenario.equals("welcome")?"SetupActivity":"MainActivity");
            if(scenario.startsWith("settings-")) {
                String page=scenario.substring(9);page=page.equals("look")?"look":page.equals("advanced")?"advanced":page.equals("permissions")?"quick":page;
                Intent settings=new Intent().setClassName(c.getPackageName(),c.getPackageName()+".SettingsActivity").putExtra("page",page).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                if(scenario.equals("settings-permissions"))settings.putExtra("submenu","check_permissions");
                onMain(()->c.startActivity(settings));a=await("SettingsActivity");
            } else if(scenario.equals("recents")) {
                // Reveal upstream card layout without pairing or invoking its ADB transport.
                c.getSharedPreferences("adb_state",0).edit().putInt("adb_mode",1).commit();
                Intent apps=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER);
                java.util.List<android.content.pm.ResolveInfo> found=c.getPackageManager().queryIntentActivities(apps,0);
                int count=0;
                for(android.content.pm.ResolveInfo item:found) {
                    String pkg=item.activityInfo.packageName;
                    if(pkg.equals(c.getPackageName()))continue;
                    appClass("RecentAppsOverlay").getMethod("recordAppUsed",Context.class,String.class,boolean.class).invoke(null,c,pkg,true);
                    if(++count==3)break;
                }
                Class<?> recents=appClass("RecentAppsOverlay");Activity host=a;
                onMain(()->{try { recents.getMethod("show",Context.class).invoke(null,host); } catch(Exception e){throw new RuntimeException(e);}});
            } else if(scenario.equals("control")) {
                Class<?> control=appClass("ControlPanelOverlay");Activity host=a;
                onMain(()->{try { control.getMethod("show",Context.class).invoke(null,host); } catch(Exception e){throw new RuntimeException(e);}});
            }
            waitForIdleSync();SystemClock.sleep(2500);
            capture(a,scenario);
            if(flavor.equals("candidate")&&(scenario.equals("settings-advanced")||scenario.equals("settings-permissions")))
                for(String label:visible)if(label.toLowerCase(java.util.Locale.ROOT).contains("adb"))throw new AssertionError("Visible ADB control: "+label);
            if(scenario.equals("classic")||scenario.equals("duo")) {
                for(int n=0;n<3;n++) {sendKeyDownUpSync(KeyEvent.KEYCODE_HOME);SystemClock.sleep(300);await("MainActivity");}
            }
            if(scenario.startsWith("settings-")&&!(scenario.equals("settings-advanced")||scenario.equals("settings-permissions"))) {
                for(int n=0;n<3;n++) {
                    sendKeyDownUpSync(KeyEvent.KEYCODE_BACK);SystemClock.sleep(300);
                    boolean[] returned={false};onMain(()->{Activity m=main();returned[0]=m!=null&&m.hasWindowFocus();});
                    if(returned[0])break;
                }
                await("MainActivity");
            }
            result.putBoolean("passed",true);result.putString("scenario",name);
            evidence.put("passed",true);writeJson();finish(Activity.RESULT_OK,result);
        } catch(Throwable e) {
            result.putBoolean("passed",false);result.putString("failure",android.util.Log.getStackTraceString(e));
            try { evidence.put("passed",false).put("failure",android.util.Log.getStackTraceString(e));writeJson();screenshot("failure-"+name); } catch(Throwable ignored){}
            finish(Activity.RESULT_CANCELED,result);
        }
    }
    private void capture(Activity a,String scenario) throws Exception {
        onMain(()->{
            try {
                View root=a.getWindow().getDecorView();if(root.getWidth()!=1920||root.getHeight()!=1080)throw new AssertionError("Unexpected screen size");
                visible.clear();collect(root);if(!(root instanceof ViewGroup)||((ViewGroup)root).getChildCount()==0)throw new AssertionError("Empty window");
                JSONObject geometry=new JSONObject();
                if(scenario.startsWith("settings-"))fields(geometry,"settings",a,new String[]{"sideTitleView","sideList","mainHeadView","scroller","hintView"});
                else if(scenario.equals("recents"))fields(geometry,"recents",appClass("RecentAppsOverlay"),new String[]{"activeRoot","activeScroll","activeRow","activeRamTrack"});
                else if(scenario.equals("control"))fields(geometry,"control",a,new String[]{"pickerLayer"});
                else if(!scenario.equals("welcome")) {
                    fields(geometry,"home",a,new String[]{"root","dockRow","shelfView","avatarView","searchButton","ccButton","clockBox"});
                    Field sf=a.getClass().getDeclaredField("sceneHome");sf.setAccessible(true);Object scene=sf.get(a);
                    if(scene!=null)fields(geometry,"scene",scene,new String[]{"sceneView","overlay","whoBar","weatherBtn","searchBtn","moonBtn","dockContainer","dockBox"});
                }
                if(!scenario.equals("welcome")&&geometry.length()==0)throw new AssertionError("Missing original view regions: "+scenario);
                evidence.put("scenario",scenario).put("flavor",args.getString("flavor")).put("geometry",geometry).put("visible_text",new JSONArray(visible));
            } catch(Exception e){throw new RuntimeException(e);}
        });
        screenshot(name);
    }
    private void fields(JSONObject result,String owner,Object instance,String[] names) throws Exception {
        Class<?> type=instance instanceof Class?(Class<?>)instance:instance.getClass();
        for(String name:names)try {
            Field f=type.getDeclaredField(name);f.setAccessible(true);Object o=f.get(instance instanceof Class?null:instance);
            if(!(o instanceof View))continue;View v=(View)o;if(!v.isShown())continue;
            int[] p=new int[2];v.getLocationOnScreen(p);
            result.put(owner+"."+name,new JSONArray(new int[]{p[0],p[1],v.getWidth(),v.getHeight()}));
        } catch(NoSuchFieldException ignored){}
    }
    private void collect(View v) {
        if(!v.isShown())return;
        if(v instanceof TextView&&((TextView)v).length()>0&&v.getGlobalVisibleRect(new Rect()))visible.add(((TextView)v).getText().toString());
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int n=0;n<g.getChildCount();n++)collect(g.getChildAt(n));}
    }
    private File directory() {File d=new File(getTargetContext().getExternalFilesDir(null),"stage1-evidence");d.mkdirs();return d;}
    private void writeJson() throws Exception {try(FileOutputStream f=new FileOutputStream(new File(directory(),name+".json"))){f.write((evidence.toString(2)+"\n").getBytes(java.nio.charset.StandardCharsets.UTF_8));}}
    private void screenshot(String name) throws Exception {
        Bitmap b=getUiAutomation().takeScreenshot();if(b==null)throw new AssertionError("No screenshot");
        HashSet<Integer> colors=new HashSet<>();for(int y=0;y<b.getHeight();y+=16)for(int x=0;x<b.getWidth();x+=16)colors.add(b.getPixel(x,y));
        if(colors.size()<8)throw new AssertionError("Blank screenshot");
        try(FileOutputStream f=new FileOutputStream(new File(directory(),name+".png"))){b.compress(Bitmap.CompressFormat.PNG,100,f);}b.recycle();
    }
    @Override public void onActivityResumed(Activity a){resumed=a;}
    @Override public void onActivityCreated(Activity a,Bundle b){}
    @Override public void onActivityPaused(Activity a){}
    @Override public void onActivityStarted(Activity a){}
    @Override public void onActivityStopped(Activity a){}
    @Override public void onActivitySaveInstanceState(Activity a,Bundle b){}
    @Override public void onActivityDestroyed(Activity a){}
}
