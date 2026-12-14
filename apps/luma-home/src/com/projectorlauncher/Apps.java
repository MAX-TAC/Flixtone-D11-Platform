package com.projectorlauncher;

import android.content.*;
import android.content.pm.*;
import android.graphics.drawable.Drawable;
import java.util.*;

final class AppInfo {
    final String label, pkg;
    final Drawable icon;
    final Intent launch;
    AppInfo(String name,String id,Drawable image,Intent intent) {
        label=name; pkg=id; icon=image; launch=intent;
    }
}

final class Apps {
    static Intent launch(PackageManager pm,String pkg) {
        Intent i=pm.getLeanbackLaunchIntentForPackage(pkg);
        return i==null ? pm.getLaunchIntentForPackage(pkg) : i;
    }
    static List<AppInfo> all(Context c) {
        PackageManager pm=c.getPackageManager();
        Map<String,AppInfo> seen=new LinkedHashMap<>();
        for(String category:new String[]{Intent.CATEGORY_LEANBACK_LAUNCHER,Intent.CATEGORY_LAUNCHER}) {
            Intent main=new Intent(Intent.ACTION_MAIN).addCategory(category);
            for(ResolveInfo ri:pm.queryIntentActivities(main,0)) {
                if(ri.activityInfo==null || !ri.activityInfo.exported) continue;
                String pkg=ri.activityInfo.packageName;
                if(pkg.equals(c.getPackageName()) || seen.containsKey(pkg)) continue;
                try {
                    Intent i=new Intent(main).setClassName(pkg,ri.activityInfo.name)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
                    seen.put(pkg,new AppInfo(ri.loadLabel(pm).toString(),pkg,ri.loadIcon(pm),i));
                } catch(RuntimeException ignored) { }
            }
        }
        List<AppInfo> result=new ArrayList<>(seen.values());
        result.sort((a,b)->a.label.compareToIgnoreCase(b.label));
        return result;
    }
}
