package com.techgenius.tvoslauncher;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;

/** OEM ImageUtils.setProjectorModeDirectValue protocol. Never writes guessed persist properties. */
final class Projection {
    static final String PROPERTY="persist.rjpj.projector.mode";
    static String property(String name){try{return (String)Class.forName("android.os.SystemProperties").getMethod("get",String.class,String.class).invoke(null,name,"");}catch(Exception e){return "";}}
    static int current(){try{return Integer.parseInt(property(PROPERTY));}catch(NumberFormatException e){return -1;}}
    interface Result{void done(boolean ok);}
    static void apply(Activity a,int card,Result result){
        int mode=ProjectorPlacement.mode(card);if(!"8054".equals(property("ro.rjpj.machine.id"))){result.done(false);return;}
        try{
            Intent i=new Intent().setComponent(new ComponentName("mediatek.factorymenu.ui","mediatek.tvsetting.factory.ui.ApiService")).putExtra("projector_mode_value",mode);
            if(a.startService(i)==null){result.done(false);return;}
            // The service updates the property asynchronously. A readback is not proof of optical effect.
            poll(a,mode,12,result);
        }catch(RuntimeException e){android.util.Log.w("FlixToneHome","Projection API unavailable",e);result.done(false);}
    }
    private static void poll(Activity a,int mode,int remaining,Result callback){
        Ui.MAIN.postDelayed(()->{if(a.isDestroyed())return;if(current()==mode){Model.prefs(a).edit().putInt("projection_card",ProjectorPlacement.card(mode)).putBoolean("projection_selected",true).apply();callback.done(true);}else if(remaining>0)poll(a,mode,remaining-1,callback);else callback.done(false);},150);
    }
    static boolean openOem(Activity a){return Ui.start(a,new Intent().setComponent(new ComponentName("com.coolux.source","com.coolux.source.activity.ProjectModelActivity")));}
}
