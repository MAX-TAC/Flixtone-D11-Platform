package com.techgenius.tvoslauncher;

import android.accessibilityservice.AccessibilityService;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityEvent;

/** Event-driven remote shortcuts; no logcat/getevent, ADB, wake locks, or background polling. */
public final class PowerService extends AccessibilityService {
    static PowerService instance;private final MenuTapDetector menu=new MenuTapDetector();
    @Override protected void onServiceConnected(){super.onServiceConnected();instance=this;}
    @Override public void onAccessibilityEvent(AccessibilityEvent e){if(e.getEventType()==AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED&&e.getPackageName()!=null)RecentAppsOverlay.recordAppUsed(this,e.getPackageName().toString(),false);}
    @Override protected boolean onKeyEvent(KeyEvent e){
        if(SettingsActivity.capturing)return false;
        int key=e.getKeyCode();
        if(key==KeyEvent.KEYCODE_MENU){
            if(e.getAction()==KeyEvent.ACTION_DOWN)return menu.down(e.getEventTime(),e.getRepeatCount());
            if(e.getAction()==KeyEvent.ACTION_UP){int action=menu.up(e.getEventTime(),e.isCanceled());if(action==2)RecentAppsOverlay.show(this);return action!=0;}
        }
        String target=ButtonMapper.target(this,key);if(target.isEmpty())return false;
        if(e.getAction()==KeyEvent.ACTION_UP&&!e.isCanceled())ButtonMapper.perform(this,target);return true;
    }
    @Override public void onInterrupt(){RecentAppsOverlay.dismiss();}
    @Override public void onDestroy(){if(instance==this)instance=null;RecentAppsOverlay.dismiss();super.onDestroy();}
}
