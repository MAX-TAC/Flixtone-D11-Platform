package com.projectorlauncher;
import android.app.Activity;
import android.content.Context;
import android.graphics.*;
import android.view.*;
import java.text.SimpleDateFormat;
import java.util.Locale;
public class WeatherView extends View {
    private Weather.Data data;
    private boolean finished,loading;
    private String error="";
    private Bitmap fallback;
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    public WeatherView(Context c){super(c);setFocusable(true);setFocusableInTouchMode(true);}
    private float dp(float v){return v*getResources().getDisplayMetrics().density;}
    @Override protected void onAttachedToWindow(){
        super.onAttachedToWindow();requestFocus();data=Weather.cached(getContext());
        if(MainActivity.instance==null || MainActivity.instance.home==null)new Thread(()->{
            Bitmap b=Wallpaper.load(getContext());post(()->{if(isAttachedToWindow()){fallback=b;invalidate();}});
        },"forecast-background").start();
        reload();
    }
    private void reload(){
        if(loading)return;
        if(getContext().getSharedPreferences("weather",0).getBoolean("disabled",false)){finished=true;error="";invalidate();return;}
        loading=true;error="";invalidate();
        new Thread(()->{
            Weather.Data next=Weather.fetch(getContext());
            post(()->{if(!isAttachedToWindow())return;loading=false;finished=true;
                if(next!=null)data=next;else error=data==null?"Нет данных. Проверьте сеть и выбранный город.":"Не удалось обновить. Показан сохранённый прогноз.";
                invalidate();});
        },"forecast").start();
    }
    private void text(Canvas c,String s,float x,float y,float size,int color,Paint.Align align){
        p.setColor(color);p.setTextSize(dp(size));p.setTypeface(Typeface.DEFAULT);p.setTextAlign(align);c.drawText(s,x,y,p);
    }
    private String day(String iso){try{return new SimpleDateFormat("EEE, d MMM",Locale.forLanguageTag("ru")).format(new SimpleDateFormat("yyyy-MM-dd",Locale.US).parse(iso));}catch(Exception e){return iso;}}
    @Override protected void onDraw(Canvas c){
        float w=getWidth(),h=getHeight();
        HomeView home=MainActivity.instance==null?null:MainActivity.instance.home;
        if(home!=null)home.drawBackground(c,w,h);
        else if(fallback!=null)c.drawBitmap(fallback,Wallpaper.crop(fallback,(int)w,(int)h),new RectF(0,0,w,h),p);
        else c.drawColor(0xFF17191D);
        c.drawColor(0xBF000000);
        text(c,"Погода",dp(44),dp(48),24,-1,Paint.Align.LEFT);
        boolean disabled=getContext().getSharedPreferences("weather",0).getBoolean("disabled",false);
        if(disabled){text(c,"Погода выключена. Включите её в настройках лаунчера.",w/2,h/2,20,-1,Paint.Align.CENTER);}
        else if(data==null){text(c,finished?error:"Загрузка прогноза…",w/2,h/2,20,-1,Paint.Align.CENTER);}
        else{
            text(c,data.city,dp(44),dp(91),21,0xFFCED8E2,Paint.Align.LEFT);
            text(c,Weather.tempStr(data.temp),dp(44),dp(196),80,-1,Paint.Align.LEFT);
            text(c,Weather.describe(data.code),dp(46),dp(232),22,-1,Paint.Align.LEFT);
            float detailX=w*.45f;
            if(!Double.isNaN(data.feels))text(c,"Ощущается как "+Weather.tempStr(data.feels),detailX,dp(136),20,-1,Paint.Align.LEFT);
            if(!Double.isNaN(data.humidity))text(c,"Влажность "+Math.round(data.humidity)+" %",detailX,dp(174),20,-1,Paint.Align.LEFT);
            if(!Double.isNaN(data.wind))text(c,String.format(Locale.forLanguageTag("ru"),"Ветер %.1f м/с",data.wind),detailX,dp(212),20,-1,Paint.Align.LEFT);
            int n=Math.min(7,data.days.size());float gap=dp(10),left=dp(44),cw=(w-left*2-gap*6)/7;
            float top=Math.max(dp(270),h*.53f),bottom=h-dp(68);
            for(int i=0;i<n;i++){
                Weather.Day d=data.days.get(i);float x=left+i*(cw+gap),cx=x+cw/2;
                p.setColor(0x24FFFFFF);c.drawRoundRect(x,top,x+cw,bottom,dp(12),dp(12),p);
                text(c,day(d.label),cx,top+dp(28),14,0xFFE5EAF0,Paint.Align.CENTER);
                text(c,Weather.tempStr(d.tmax),cx,top+dp(67),26,-1,Paint.Align.CENTER);
                text(c,Weather.tempStr(d.tmin),cx,top+dp(92),18,0xFFBDCAD8,Paint.Align.CENTER);
                text(c,Weather.describe(d.code),cx,top+dp(124),13,-1,Paint.Align.CENTER);
                if(!Double.isNaN(d.rain))text(c,"Осадки "+Math.round(d.rain)+" %",cx,top+dp(148),12,0xFFBDCAD8,Paint.Align.CENTER);
            }
        }
        text(c,loading?"Обновление…":error.isEmpty()?"Open-Meteo":error,dp(44),h-dp(25),13,0xFFC0C9D0,Paint.Align.LEFT);
        text(c,"OK — обновить     BACK — закрыть",w-dp(44),h-dp(25),13,0xFFC0C9D0,Paint.Align.RIGHT);
    }
    @Override public boolean onKeyDown(int key,KeyEvent e){
        if(key==KeyEvent.KEYCODE_BACK){((Activity)getContext()).finish();return true;}
        if(key==KeyEvent.KEYCODE_DPAD_CENTER||key==KeyEvent.KEYCODE_ENTER){if(e.getRepeatCount()==0)reload();return true;}
        return super.onKeyDown(key,e);
    }
}
