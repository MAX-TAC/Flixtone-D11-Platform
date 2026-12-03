package dev.projectorsoft.launcher.runtime;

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
import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;

/** Separate instrumentation APK: never packaged into the launcher or run on a physical projector. */
public final class LauncherRuntimeTest extends Instrumentation implements Application.ActivityLifecycleCallbacks {
    private Bundle args;
    private String preview="";
    private volatile Activity resumed;
    private final List<String> visible = new ArrayList<>();
    private final List<String> lifecycle = new ArrayList<>();
    @Override public void onCreate(Bundle arguments) { args=arguments; start(); }
    @Override public void onStart() {
        Bundle result=new Bundle();
        try {
            // The host script also checks ro.kernel.qemu before installing anything.
            if (!android.os.Build.FINGERPRINT.contains("generic") && !android.os.Build.MODEL.toLowerCase(java.util.Locale.ROOT).contains("sdk") && !android.os.Build.HARDWARE.equals("ranchu"))
                throw new AssertionError("Runtime fixture is emulator-only");
            String scenario=args.getString("scenario","setup");
            String language=args.getString("locale","en");
            Context target=getTargetContext();
            android.content.SharedPreferences.Editor prefs=target.getSharedPreferences("launcher",Context.MODE_PRIVATE).edit().clear()
                    .putBoolean("setup_complete",!scenario.equals("setup"));
            if(!language.equals("system"))prefs.putString("locale",language);
            prefs.commit();
            Application app=(Application)target.getApplicationContext();
            android.util.Log.i("LauncherRuntimeTest","systemLocales="+android.content.res.Resources.getSystem().getConfiguration().getLocales()+"; appLocales="+target.getResources().getConfiguration().getLocales());
            app.registerActivityLifecycleCallbacks(this);
            // Connect before launching: screenshots and global remote keys use the same automation session.
            getUiAutomation();
            // am instrument force-stops its target. Open once inside the new process before
            // testing implicit HOME, otherwise Android TV can exclude that stopped package.
            if(!scenario.equals("open"))runOnMainSync(()->target.startActivity(new Intent().setClassName(target.getPackageName(),target.getPackageName()+".MainActivity").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)));
            Intent entry=scenario.equals("open")?target.getPackageManager().getLaunchIntentForPackage(target.getPackageName()):new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
            if(entry==null)throw new AssertionError("Installer has no standard launch intent");
            runOnMainSync(()->target.startActivity(entry.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)));
            String expected=scenario.equals("setup")?".SetupActivity":".MainActivity";
            awaitActivity(expected);
            waitForIdleSync(); SystemClock.sleep(1200);
            assertScreen(scenario.equals("setup")?"1 / 4":language.equals("ru")?"Все приложения":"All apps");
            saveScreenshot(scenario+"-"+language);
            if(scenario.equals("home")) {
                for(int n=0;n<5;n++) {
                    sendKeyDownUpSync(KeyEvent.KEYCODE_HOME);
                    SystemClock.sleep(250); awaitActivity(".MainActivity");
                    assertScreen(language.equals("ru")?"Все приложения":"All apps");
                }
                sendKeyDownUpSync(KeyEvent.KEYCODE_DPAD_RIGHT);
                sendKeyDownUpSync(KeyEvent.KEYCODE_DPAD_LEFT);
                runOnMainSync(()->target.startActivity(new Intent().setClassName(target.getPackageName(),target.getPackageName()+".SettingsActivity").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)));
                awaitActivity(".SettingsActivity"); assertScreen(language.equals("ru")?"Настройки лаунчера":"Launcher settings");
                sendKeyDownUpSync(KeyEvent.KEYCODE_BACK);
                awaitActivity(".MainActivity"); assertScreen(language.equals("ru")?"Все приложения":"All apps");
            }
            result.putBoolean("passed",true);
            result.putString("scenario",scenario+"-"+language);
            result.putString("preview_png",preview);
            result.putString("visible_text",visible.toString());
            result.putString("lifecycle",lifecycle.toString());
            finish(Activity.RESULT_OK,result);
        } catch(Throwable failure) {
            try { saveScreenshot("failure-"+args.getString("scenario","unknown")+"-"+args.getString("locale","system")); } catch(Throwable ignored) {}
            result.putBoolean("passed",false);
            result.putString("failure",android.util.Log.getStackTraceString(failure));
            result.putString("preview_png",preview);
            result.putString("visible_text",visible.toString());
            result.putString("lifecycle",lifecycle.toString());
            finish(Activity.RESULT_CANCELED,result);
        }
    }
    private void awaitActivity(String suffix) {
        long deadline=SystemClock.uptimeMillis()+12000;
        while(SystemClock.uptimeMillis()<deadline) {
            boolean[] ready={false};
            // View/window focus belongs to the UI thread; reading it from the test thread races dispatch.
            runOnMainSync(()->{Activity a=resumed;ready[0]=a!=null&&!a.isFinishing()&&a.getClass().getName().endsWith(suffix)&&a.hasWindowFocus();});
            if(ready[0]){waitForIdleSync();return;}
            SystemClock.sleep(100);
        }
        throw new AssertionError("No resumed "+suffix+"; lifecycle="+lifecycle);
    }
    private void assertScreen(String expected) {
        runOnMainSync(()->{
            visible.clear();
            View root=resumed.getWindow().getDecorView();
            android.util.Log.i("LauncherRuntimeTest","window="+root.getWidth()+"x"+root.getHeight()+" density="+resumed.getResources().getDisplayMetrics().densityDpi);
            if(root.getWidth()<1||root.getHeight()<1)return;
            collect(root);
        });
        boolean found=false;for(String s:visible)if(s.contains(expected))found=true;
        if(!found)throw new AssertionError("Missing visible text: "+expected+"; found="+visible);
    }
    private void collect(View v) {
        if(!v.isShown())return;
        if(v instanceof TextView && ((TextView)v).length()>0 && v.getGlobalVisibleRect(new Rect()))visible.add(((TextView)v).getText().toString());
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int n=0;n<g.getChildCount();n++)collect(g.getChildAt(n));}
    }
    private void saveScreenshot(String name) throws Exception {
        Bitmap screenshot=getUiAutomation().takeScreenshot();
        if(screenshot==null)throw new AssertionError("No screenshot");
        java.util.HashSet<Integer> colors=new java.util.HashSet<>();
        for(int y=0;y<screenshot.getHeight();y+=16)for(int x=0;x<screenshot.getWidth();x+=16)colors.add(screenshot.getPixel(x,y));
        if(colors.size()<8)throw new AssertionError("Blank or solid screenshot: "+colors.size()+" colors");
        Bitmap thumbnail=Bitmap.createScaledBitmap(screenshot,480,270,true);
        java.io.ByteArrayOutputStream bytes=new java.io.ByteArrayOutputStream();
        thumbnail.compress(Bitmap.CompressFormat.PNG,100,bytes);
        preview=android.util.Base64.encodeToString(bytes.toByteArray(),android.util.Base64.NO_WRAP);
        thumbnail.recycle();
        File parent=getTargetContext().getExternalFilesDir(null);
        if(parent!=null){File dir=new File(parent,"screenshots");dir.mkdirs();try(FileOutputStream out=new FileOutputStream(new File(dir,name+".png"))){screenshot.compress(Bitmap.CompressFormat.PNG,100,out);}}
        screenshot.recycle();
    }
    @Override public void onActivityResumed(Activity a){resumed=a;lifecycle.add("resumed:"+a.getClass().getSimpleName());}
    @Override public void onActivityCreated(Activity a,Bundle b){lifecycle.add("created:"+a.getClass().getSimpleName());}
    @Override public void onActivityPaused(Activity a){if(resumed==a)resumed=null;}
    @Override public void onActivityStarted(Activity a){}
    @Override public void onActivityStopped(Activity a){}
    @Override public void onActivitySaveInstanceState(Activity a,Bundle b){}
    @Override public void onActivityDestroyed(Activity a){}
}
