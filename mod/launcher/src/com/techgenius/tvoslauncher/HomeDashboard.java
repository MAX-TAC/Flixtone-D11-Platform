package com.techgenius.tvoslauncher;

import android.content.Context;
import android.graphics.Typeface;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.text.SimpleDateFormat;
import java.util.Date;

final class HomeDashboard extends LinearLayout {
    private final TextView clock,date,name;
    HomeDashboard(Context c) {
        super(c);setOrientation(VERTICAL);setGravity(Gravity.CENTER);clock=Ui.text(c,"",96);date=Ui.text(c,"",20);name=Ui.text(c,"",20);
        addView(clock);addView(date);addView(name);Ui.focusable(this,0x001a1a1a);setOnClickListener(v->Ui.start(c,new android.content.Intent(c,SettingsActivity.class)));update();
    }
    void update() {
        Context c=getContext();int style=Model.prefs(c).getInt("clock_style",0);String pattern=android.text.format.DateFormat.is24HourFormat(c)?"HH:mm":"h:mm a";
        if(style==1)pattern="HH\nmm";clock.setTextSize(style==1?72:style==2?48:96);clock.setLineSpacing(0,0.9f);
        clock.setTypeface(Typeface.create(style==3?"sans-serif-light":"sans-serif",style==4?Typeface.BOLD:Typeface.NORMAL));clock.setText(new SimpleDateFormat(pattern,I18n.locale(c)).format(new Date()));
        date.setText(new SimpleDateFormat("EEEE, d MMMM",I18n.locale(c)).format(new Date()));name.setText(Model.prefs(c).getString("profile_name",""));name.setVisibility(name.length()==0?GONE:VISIBLE);
        int avatar=Model.prefs(c).getInt("avatar",0);name.setCompoundDrawablesWithIntrinsicBounds(null,null,null,null);if(name.length()>0)name.setText(new String[]{"● ","◆ ","★ ","▲ "}[Math.floorMod(avatar,4)]+name.getText());
        setGravity(style==2?Gravity.CENTER_VERTICAL|Gravity.START:Gravity.CENTER);
        int textGravity=style==2?Gravity.START:Gravity.CENTER;
        clock.setGravity(textGravity);date.setGravity(textGravity);name.setGravity(textGravity);
    }
}
