package com.techgenius.tvoslauncher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.media.tv.TvContract;
import android.media.tv.TvInputInfo;
import android.media.tv.TvInputManager;
import java.util.List;
import java.util.regex.Pattern;

final class Inputs {
    // Match the exact hardware suffix, not HW60 or a CEC child containing HW6 in the middle.
    static boolean matches(String id,int port){return id!=null&&Pattern.compile("(?:^|/)HW"+(port==1?6:7)+"$").matcher(id).find();}
    static void show(Activity a){new AlertDialog.Builder(a).setTitle(I18n.t(a,"Источники сигнала","Inputs")).setItems(new String[]{"HDMI 1","HDMI 2"},(d,n)->open(a,n+1)).show();}
    static boolean open(Context c,int port){if(port!=1&&port!=2)return false;TvInputManager manager=(TvInputManager)c.getSystemService(Context.TV_INPUT_SERVICE);
        try{for(TvInputInfo info:manager.getTvInputList())if(matches(info.getId(),port))return Ui.start(c,new Intent(Intent.ACTION_VIEW,TvContract.buildChannelUriForPassthroughInput(info.getId())).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));}catch(RuntimeException e){android.util.Log.w("FlixToneHome","HDMI unavailable",e);}
        Ui.message(c,I18n.t(c,"Вход HDMI не зарегистрирован системой","HDMI input is not registered by the system"));return false;
    }
}
