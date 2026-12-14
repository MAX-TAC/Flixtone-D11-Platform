package com.projectorlauncher;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.app.ActivityManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import java.util.concurrent.CopyOnWriteArrayList;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * Служба спец. возможностей: ловит долгое нажатие HOME (диспетчер)
 * и долгое нажатие BACK (открыть предыдущее приложение).
 */
public class PowerService extends AccessibilityService {

    private final Logic.Hold home = new Logic.Hold();
    private final Logic.Hold back = new Logic.Hold();
    private String foreground;
    private static final List<String> history = new CopyOnWriteArrayList<>();
    static List<String> recentHistory() { return new ArrayList<>(history); }
    @Override public void onDestroy() {
        history.clear();
        super.onDestroy();
    }

    @Override
    protected void onServiceConnected() {
        AccessibilityServiceInfo info = getServiceInfo();
        info.flags |= AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS;
        info.eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED;
        info.notificationTimeout = 100;
        setServiceInfo(info);
        android.util.Log.i("PL", "PowerService connected, caps=" + info.getCapabilities());
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        try {
            if (event.getEventType() == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
                    && event.getPackageName() != null) {
                String pkg = event.getPackageName().toString();
                if(!pkg.equals("com.android.systemui") && !pkg.equals("android")) foreground=pkg;
                if (!pkg.equals(getPackageName()) && !pkg.equals("com.android.systemui") && !pkg.equals("android")) {
                    history.remove(pkg);
                    history.add(0, pkg);
                    while (history.size() > 12) history.remove(history.size() - 1);
                }
            }
        } catch (Throwable ignored) { }
    }

    @Override
    public void onInterrupt() {
    }

    private String currentForeground() {
        try {
            ActivityManager am = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
            List<ActivityManager.RunningTaskInfo> t = am.getRunningTasks(1);
            if (t != null && !t.isEmpty() && t.get(0).topActivity != null) {
                return t.get(0).topActivity.getPackageName();
            }
        } catch (Throwable ignored) { }
        return null;
    }

    private void openPreviousApp() {
        String cur=foreground!=null?foreground:currentForeground();
        if(cur==null && !history.isEmpty() && MainActivity.instance==null) cur=history.get(0);
        PackageManager pm = getPackageManager();
        for (String p : history) {
            if (p.equals(getPackageName())) continue;
            if (cur != null && p.equals(cur)) continue;
            Intent li;
            try{li=Apps.launch(pm,p);}catch(RuntimeException ignored){continue;}
            if (li != null) {
                li.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                try { startActivity(li); return; } catch (RuntimeException ignored) { }
            }
        }
    }

    @Override
    protected boolean onKeyEvent(KeyEvent event) {
        int code = event.getKeyCode();
        if (code!=KeyEvent.KEYCODE_HOME && code!=KeyEvent.KEYCODE_BACK) return false;
        boolean isHome=code==KeyEvent.KEYCODE_HOME;
        Logic.Hold key=isHome ? home : back;
        if(event.getAction()==KeyEvent.ACTION_DOWN) {
            key.down(event.getEventTime(),event.getRepeatCount(),event.isLongPress());
            return true;
        }
        if(event.getAction()!=KeyEvent.ACTION_UP) return false;
        boolean held=key.up(event.getEventTime(),isHome?350:400,event.isCanceled());
        if(event.isCanceled()) return true;
        RecentsActivity recent=RecentsActivity.instance;
        if(held && recent==null) {
            if(isHome) {
                try {
                    startActivity(new Intent(this, RecentsActivity.class)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_MULTIPLE_TASK
                            |Intent.FLAG_ACTIVITY_NO_ANIMATION));
                } catch(RuntimeException error) { android.util.Log.w("PL","Cannot open recents",error); performGlobalAction(GLOBAL_ACTION_HOME); }
            } else openPreviousApp();
        } else if(isHome && recent!=null) {
            recent.fadeAndFinish();
            performGlobalAction(GLOBAL_ACTION_HOME);
        } else {
            performGlobalAction(isHome?GLOBAL_ACTION_HOME:GLOBAL_ACTION_BACK);
        }
        return true;
    }
}
