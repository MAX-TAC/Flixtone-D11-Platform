package com.projectorlauncher;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.util.*;

public class SettingsActivity extends OverlayActivity {
    private static final String[] MODES={"image","custom","online","gray","white"};
    private static final String[] WALL={"Встроенные","Свой файл","Wallhaven 4K","Серый фон","Белый фон"};
    private static final String[] INTERVAL={"boot","1","6","24","off"};
    private static final String[] TIMES={"При включении","Каждый час","Каждые 6 часов","Раз в сутки","Вручную"};
    private static final String[] COLOR={"Авто","Тёмный","Светлый"};
    private int page,selected;
    private LinearLayout list;
    private FrameLayout root;
    private int returnRow;
    private boolean locating;
    private String locationStatus="";
    private final Paint preview=new Paint(Paint.ANTI_ALIAS_FLAG);
    private int dp(int v) {return Math.round(v*getResources().getDisplayMetrics().density);}
    private String pref(String k,String def){return Prefs.getStr(this,k,def);}
    private void save(String k,String value){Prefs.putStr(this,k,value);}
    private int index(String key,String[] values,String def) {
        return Math.max(0,Arrays.asList(values).indexOf(pref(key,def)));
    }
    private int font() {return index("clock_font",new String[]{"0","1","2","3","4","5","6","7"},"0");}
    private GradientDrawable box(int color,int radius) {
        GradientDrawable bg=new GradientDrawable(); bg.setColor(color); bg.setCornerRadius(dp(radius)); return bg;
    }
    private TextView text(String content,int size,int color){
        TextView t=new TextView(this);
        t.setText(content); t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP,size);
        t.setTextColor(color);t.setGravity(Gravity.CENTER_VERTICAL);
        t.setSingleLine(); t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        return t;
    }
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().getDecorView().setSystemUiVisibility(5894);
        root=new FrameLayout(this);
        root.setBackgroundColor(0xBF000000);
        setContentView(root);
        show(0,0);
    }
    private void row(String title,String value,Runnable click) {
        final int position=list.getChildCount();
        LinearLayout line=new LinearLayout(this);
        line.setGravity(Gravity.CENTER_VERTICAL); line.setPadding(dp(18),0,dp(16),0);
        line.setFocusable(true); line.setClickable(true);
        TextView label=text(title,page==0?20:17,Color.WHITE);
        TextView detail=text(value,15,0xFFBAD1E4);
        detail.setMaxWidth(dp(205));
        line.addView(label,new LinearLayout.LayoutParams(0,-1,1));
        line.addView(detail,new LinearLayout.LayoutParams(-2,-1));
        line.setBackground(box(0xFF373737,14));
        line.setOnFocusChangeListener((v,focus)->{
            v.setBackground(box(focus?0xFF9ED3FF:0xFF373737,14));
            label.setTextColor(focus?0xFF101D27:Color.WHITE);
            detail.setTextColor(focus?0xFF123752:0xFFBAD1E4);
            if(focus) selected=position;
        });
        line.setOnClickListener(v->click.run());
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(page==0?66:51));
        lp.bottomMargin=dp(7);list.addView(line,lp);
    }
    private void show(int category,int focus){
        page=category;
        root.removeAllViews();
        LinearLayout panel=new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackground(box(0xF7292929,24));
        panel.setPadding(dp(20),dp(16),dp(20),dp(14));
        int width=Math.min(dp(page==0?388:492),getResources().getDisplayMetrics().widthPixels-dp(40));
        FrameLayout.LayoutParams frame=new FrameLayout.LayoutParams(width,page==0?-2:-1,
                page==0?Gravity.CENTER:Gravity.END|Gravity.CENTER_VERTICAL);
        frame.setMargins(dp(20),dp(20),dp(20),dp(20));
        root.addView(panel,frame);
        String[] names={"Настройки","Настройки лаунчера","Часы","Обои","Погода",""};
        TextView title=text(names[category],23,Color.WHITE);
        title.setTypeface(Typeface.create("sans-serif-medium",0));
        title.setPadding(dp(6),0,0,dp(8));
        panel.addView(title,new LinearLayout.LayoutParams(-1,dp(55)));
        if(page==2) {
            panel.addView(new View(this) {
                protected void onDraw(Canvas c) {
                    preview.setColor(0xFFE5F4FF);
                    ClockFace.draw(c,"12:48",getWidth()/2f,getHeight()/2f,dp(80),font(),preview);
                }
            },new LinearLayout.LayoutParams(-1,dp(105)));
        }
        ScrollView scroll=new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setDescendantFocusability(ViewGroup.FOCUS_AFTER_DESCENDANTS);
        panel.addView(scroll,new LinearLayout.LayoutParams(-1,page==0?-2:0,page==0?0:1));
        list=new LinearLayout(this); list.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(list,new ScrollView.LayoutParams(-1,-2));
        String mode=pref("wallpaper","image");
        String cols=pref("cols","10");
        String city=getSharedPreferences("weather",0).getBoolean("disabled",false)?"Выключена":getSharedPreferences("weather",0).getString("city","Авто");
        switch(page) {
            case 0:
                row("Настройки лаунчера","›",()->show(1,0));
                row("Настройки системы","›",()->{if(openMod(this,false)) finish();});
                break;
            case 1:
                row("Обои",WALL[index("wallpaper",MODES,"image")],()->sub(3));
                row("Часы",ClockFace.NAMES[font()],()->sub(2));
                row("Погода",city,()->sub(4));
                row("Иконок в доке",cols,()->{save("cols","10".equals(cols)?"8":"8".equals(cols)?"9":"10"); refresh();});
                break;
            case 2:
                row("Стиль",ClockFace.NAMES[font()],()->{save("clock_font",""+((font()+1)%ClockFace.NAMES.length));refresh();});
                int color=index("clock_color",new String[]{"0","1","2"},"0");
                row("Цвет",COLOR[color],()->{save("clock_color",""+((color+1)%3));refresh();});
                boolean h12="12".equals(pref("format","24"));
                row("Формат",h12?"12 часов":"24 часа",()->{save("format",h12?"24":"12");refresh();});
                break;
            case 3:
                row("Источник",WALL[index("wallpaper",MODES,"image")],()->{
                    int next=(index("wallpaper",MODES,"image")+1)%MODES.length;
                    if(next==1 && !new java.io.File(Wallpaper.folder(this),"custom.jpg").exists()) next=2;
                    save("wallpaper",MODES[next]); refresh();
                });
                row("Выбрать файл","›",this::pickWallpaper);
                if("online".equals(mode)){
                    int tag=index("tag",Wallpaper.TAGS,"nature");
                    int freq=index("interval",INTERVAL,"boot");
                    row("Подборка",Wallpaper.LABELS[tag],()->{save("tag",Wallpaper.TAGS[(tag+1)%Wallpaper.TAGS.length]);Wallpaper.reset(this);refresh();});
                    row("Смена обоев",TIMES[freq],()->{save("interval",INTERVAL[(freq+1)%INTERVAL.length]);refresh();});
                    row("Сменить сейчас","›",()->{Wallpaper.reset(this);finish();});
                }
                break;
            case 4:
                boolean enabled=!getSharedPreferences("weather",0).getBoolean("disabled",false);
                row("Показывать погоду",enabled?"Включено":"Выключено",()->{
                    getSharedPreferences("weather",0).edit().putBoolean("disabled",enabled)
                        .putLong("generation",System.currentTimeMillis()).apply();refresh();
                });
                row("Город",getSharedPreferences("weather",0).getString("city","Не выбран"),this::chooseCity);
                row("Определить по IP",locating?"Определение…":locationStatus.isEmpty()?"›":locationStatus,this::locate);
                break;

        }
        if(page!=0) panel.addView(text("Luma Home   ·   0.3",13,0xFFB2B7BE),new LinearLayout.LayoutParams(-1,dp(25)));
        View target=list.getChildAt(Logic.visible(focus,list.getChildCount()));
        target.requestFocus();
        target.post(target::requestFocus);
    }
    private void sub(int p){returnRow=selected;show(p,0);}
    private void refresh(){show(page,selected);}
    private void message(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    static boolean openMod(Context c,boolean sources){
        String target=sources?"com.android.tv.settings.system.InputsActivity":"com.android.tv.settings.MainSettings";
        try {
            c.startActivity(new Intent().setClassName("com.android.tv.settings",target)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_NO_ANIMATION));
            return true;
        } catch(RuntimeException e) {
            Toast.makeText(c,"Не удалось открыть "+(sources?"источники":"системные настройки"),Toast.LENGTH_SHORT).show();
            return false;
        }
    }
    private void pickWallpaper(){
        for(String action:new String[]{Intent.ACTION_OPEN_DOCUMENT,Intent.ACTION_GET_CONTENT}) {
            Intent pick=new Intent(action).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE);
            for(android.content.pm.ResolveInfo info:getPackageManager().queryIntentActivities(pick,0)) {
                if(info.activityInfo==null || !info.activityInfo.exported ||
                    info.activityInfo.packageName.equals("com.android.tv.frameworkpackagestubs"))continue;
                try {startActivityForResult(new Intent(pick).setClassName(info.activityInfo.packageName,info.activityInfo.name),8);return;}
                catch(RuntimeException ignored) { }
            }
        }
        startActivity(new Intent(this,WallpaperPickerActivity.class));
    }
    private void locate(){
        if(locating)return;
        locating=true;locationStatus="";refresh();
        new Thread(()->{
            Weather.Place place=Weather.locate();
            runOnUiThread(()->{
                if(isFinishing()||isDestroyed())return;
                locating=false;
                if(place!=null){CityPicker.save(this,place);locationStatus=place.name;}
                else {locationStatus="Повторить";message("Не удалось определить город. Проверьте сеть или выберите город вручную");}
                if(page==4)refresh();
            });
        },"locate").start();
    }
    @Override public void onBackPressed(){
        if(page==0) finish();
        else if(page==1) show(0,0);
        else show(1,returnRow);
    }
    @Override public boolean dispatchKeyEvent(KeyEvent e){
        if(e.getKeyCode()==KeyEvent.KEYCODE_BACK){
            if(e.getAction()==KeyEvent.ACTION_UP && !e.isCanceled()) onBackPressed();
            return true;
        }
        if(e.getKeyCode()==KeyEvent.KEYCODE_DPAD_CENTER || e.getKeyCode()==KeyEvent.KEYCODE_ENTER) {
            if(e.getAction()==KeyEvent.ACTION_UP && !e.isCanceled()) list.getChildAt(selected).performClick();
            return true;
        }
        return super.dispatchKeyEvent(e);
    }
    private void changeCity(Weather.Place place) {
        CityPicker.save(this,place);
        refresh();
    }
    private void chooseCity(){
        CityPicker.show(this,place->{if(page==4)changeCity(place);});
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request!=8 || result!=RESULT_OK || data==null || data.getData()==null)return;
        new Thread(()->{
            boolean ok=Wallpaper.importPhoto(getApplicationContext(),data.getData());
            runOnUiThread(()->{
                if(isFinishing()||isDestroyed())return;
                if(ok) refresh(); else message("Не удалось прочитать изображение до 24 МБ");
            });
        },"import").start();
    }
}
