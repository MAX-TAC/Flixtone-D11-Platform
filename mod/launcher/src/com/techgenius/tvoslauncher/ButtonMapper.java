package com.techgenius.tvoslauncher;

import android.content.Context;
import android.content.Intent;
import android.view.KeyEvent;

/** Basic single-press remapping. MENU is reserved for the global double tap. */
final class ButtonMapper {
    static boolean capturable(int key){return key!=KeyEvent.KEYCODE_MENU&&key!=KeyEvent.KEYCODE_HOME&&key!=KeyEvent.KEYCODE_BACK&&key!=KeyEvent.KEYCODE_POWER&&key!=KeyEvent.KEYCODE_VOLUME_UP&&key!=KeyEvent.KEYCODE_VOLUME_DOWN&&key!=KeyEvent.KEYCODE_VOLUME_MUTE&&key!=KeyEvent.KEYCODE_DPAD_CENTER&&key!=KeyEvent.KEYCODE_ENTER&&(key<KeyEvent.KEYCODE_DPAD_UP||key>KeyEvent.KEYCODE_DPAD_RIGHT);}
    static String target(Context c,int key){return capturable(key)?Model.prefs(c).getString("button_"+key,""):"";}
    static void set(Context c,int key,String target){if(capturable(key))Model.prefs(c).edit().putString("button_"+key,target).apply();}
    static void perform(Context c,String target){
        switch(target){case "home":Ui.start(c,new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));break;
            case "apps":Ui.start(c,new Intent(c,AllAppsActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));break;
            case "recents":RecentAppsOverlay.show(c);break;
            case "settings":Ui.start(c,new Intent(c,SettingsActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));break;
            case "inputs":Ui.start(c,new Intent(c,MainActivity.class).putExtra("inputs",true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));break;
            default:if(target.startsWith("app:"))Model.launch(c,target.substring(4));
        }
    }
}
