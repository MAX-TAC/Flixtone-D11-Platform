package com.techgenius.tvoslauncher;

import android.content.Context;
import android.view.Gravity;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

final class WeatherView extends LinearLayout {
    private final ImageView icon; private final TextView label;
    WeatherView(Context c) {super(c);setGravity(Gravity.CENTER_VERTICAL);Ui.pad(this,10);Ui.focusable(this);icon=new ImageView(c);addView(icon,new LayoutParams(Ui.dp(c,42),Ui.dp(c,42)));label=Ui.text(c,"",18);addView(label);update();}
    void update() {
        setVisibility(Weather.enabled(getContext())?VISIBLE:GONE);Weather.Data d=Weather.cached(getContext());
        if(d==null){label.setText(I18n.t(getContext(),"Погода недоступна","Weather unavailable"));icon.setImageDrawable(null);return;}
        icon.setImageBitmap(WeatherIcons.get(d.code,d.day,Ui.dp(getContext(),42)));label.setText((d.temp>0?"+":"")+d.temp+"°  "+d.city+(System.currentTimeMillis()-d.at>2*Weather.INTERVAL?" · "+I18n.t(getContext(),"сохранено","cached"):""));
    }
}
