package com.projectorlauncher;
import android.content.Context;
import android.content.res.TypedArray;
import android.content.res.Configuration;
import android.graphics.Color;
import android.view.ContextThemeWrapper;
final class PanelStyle {
    final int surface,text,secondary,card;
    PanelStyle(Context c){
        int mode=c.getResources().getConfiguration().uiMode;
        boolean night=(mode&Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES;
        boolean tv=(mode&Configuration.UI_MODE_TYPE_MASK)==Configuration.UI_MODE_TYPE_TELEVISION;
        android.content.res.Resources.Theme theme=c.getResources().newTheme();
        theme.applyStyle(night&&!tv?android.R.style.Theme_DeviceDefault_Dialog_Alert:android.R.style.Theme_DeviceDefault_Light_Dialog_Alert,true);
        TypedArray a=new ContextThemeWrapper(c,theme).obtainStyledAttributes(new int[]{android.R.attr.colorBackgroundFloating,android.R.attr.colorBackground,android.R.attr.textColorPrimary,android.R.attr.textColorSecondary});
        try{surface=a.getColor(0,a.getColor(1,Color.DKGRAY));text=a.getColor(2,Color.WHITE);secondary=a.getColor(3,text);}
        finally{a.recycle();}
        card=Color.rgb(Math.round(Color.red(surface)*.925f+Color.red(text)*.075f),Math.round(Color.green(surface)*.925f+Color.green(text)*.075f),Math.round(Color.blue(surface)*.925f+Color.blue(text)*.075f));
    }
}
