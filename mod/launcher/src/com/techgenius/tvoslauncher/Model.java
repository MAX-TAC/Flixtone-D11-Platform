package com.techgenius.tvoslauncher;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

final class Model {
    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("launcher",Context.MODE_PRIVATE); }
    static boolean setup(Context c) { return prefs(c).getBoolean("setup_complete",false); }
    static final class App { String pkg,label; ComponentName component; Drawable icon; }
    static List<App> apps(Context c) {
        PackageManager pm=c.getPackageManager(); LinkedHashMap<String,App> found=new LinkedHashMap<>();
        for(String cat:new String[]{Intent.CATEGORY_LEANBACK_LAUNCHER,Intent.CATEGORY_LAUNCHER}) {
            for(ResolveInfo ri:pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(cat),0)) {
                String pkg=ri.activityInfo.packageName; if(pkg.equals(c.getPackageName())||found.containsKey(pkg))continue;
                App a=new App(); a.pkg=pkg; a.label=ri.loadLabel(pm).toString(); a.component=new ComponentName(pkg,ri.activityInfo.name); a.icon=ri.loadIcon(pm); found.put(pkg,a);
            }
        }
        List<App> result=new ArrayList<>(found.values()); result.sort((a,b)->a.label.compareToIgnoreCase(b.label)); return result;
    }
    static Intent launchIntent(Context c,String pkg) { Intent i=c.getPackageManager().getLeanbackLaunchIntentForPackage(pkg); return i!=null?i:c.getPackageManager().getLaunchIntentForPackage(pkg); }
    static boolean launch(Context c,String pkg) {
        Intent i=launchIntent(c,pkg); if(i==null)return false;
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        if(!Ui.start(c,i))return false; RecentAppsOverlay.recordAppUsed(c,pkg,true); return true;
    }
    static List<String> dock(Context c,List<App> apps) {
        List<String> ids=new ArrayList<>(); String saved=prefs(c).getString("dock",null);
        if(saved==null) { for(App a:apps) { ids.add(a.pkg); if(ids.size()==8)break; } if(!apps.isEmpty())prefs(c).edit().putString("dock",String.join(",",ids)).apply(); }
        else for(String id:saved.split(","))for(App a:apps)if(a.pkg.equals(id)){ids.add(id);break;}
        return ids;
    }
    static void toggleDock(Context c,String pkg,List<App> apps) {
        List<String> ids=dock(c,apps); if(ids.contains(pkg))ids.remove(pkg);
        else { if(ids.size()>=8){Ui.message(c,I18n.t(c,"В доке не больше 8 приложений","The dock holds up to 8 apps"));return;} ids.add(pkg); }
        prefs(c).edit().putString("dock",String.join(",",ids)).apply();
    }
}
