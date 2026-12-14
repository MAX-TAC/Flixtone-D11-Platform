package com.projectorlauncher;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.KeyEvent;
import android.view.View;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/** Главный экран: часы, дата, док (раскрывается вверх в меню), верхние кнопки, перемещение. */
public class HomeView extends View {

    private int cols = 10;
    private int clockFont = 0;
    private int clockColor = 0;
    private String wallpaperMode = "image";
    private String lang = "ru";
    private Weather.Data weatherData;

    private final Paint timePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint datePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint weatherPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tooltipPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tooltipTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint platePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint focusPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint underlinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint btnFocusPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint iconStroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint iconFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint moveBorderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path platePath = new Path();

    private Bitmap wallpaper;
    private boolean darkText;
    private boolean darkTextMode = true;
    private List<AppInfo> apps = new ArrayList<>();

    private boolean expanded = false;
    private float expandProgress = 0f;
    private android.animation.ValueAnimator expandAnim;
    private boolean focusOnButtons = false;
    private int btnIndex = 0;
    private int focusIndex = 0;

    private boolean moveMode = false;
    private boolean longPressFired = false;
    private boolean centerDown = false;
    private int moveIndex = 0;
    private List<AppInfo> moveSnapshot = new ArrayList<>();

    private static final int BTN_COUNT=3;
    private static final String[] BUTTONS={"Источники","Погода","Настройки"};
    private final android.graphics.Rect srcRect=new android.graphics.Rect();
    private final android.graphics.Rect destRect=new android.graphics.Rect();
    private final Paint imagePaint=new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint rowPaint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint overlay=new Paint();
    private boolean darkButtons,darkDate,active,registered,h12;
    private int firstRow=1, appGeneration,wallGeneration;
    private String clockTime="",clockDate="",weatherLine="",loadedPhoto="";
    private long nextWeather;
    private boolean wallBusy;
    private final android.content.BroadcastReceiver packages=new android.content.BroadcastReceiver(){
        @Override public void onReceive(Context c,Intent i) {
            if(i.getBooleanExtra(Intent.EXTRA_REPLACING,false) && Intent.ACTION_PACKAGE_REMOVED.equals(i.getAction()))return;
            if(moveMode)cancelMove();
            loadAppsAsync();
        }
    };
    private final Runnable tick=new Runnable() {
        public void run(){
            if(!active)return;
            updateClock();
            long now=System.currentTimeMillis();
            if(now>=nextWeather && !getContext().getSharedPreferences("weather",0).getBoolean("disabled",false)){
                nextWeather=now+3600000;loadWeatherAsync();
            }
            if("online".equals(wallpaperMode) && !wallBusy) updateWallpaper();
            invalidate();
            postDelayed(this,Logic.untilMinute(now));
        }
    };

    private final Runnable longPress=()->{
        if(!moveMode && centerDown && !focusOnButtons && focusIndex<apps.size()){
            longPressFired=true;
            invalidate();
        }
    };

    private final RectF selectedIcon=new RectF();
    private void appMenu(){
        if(focusIndex<0 || focusIndex>=apps.size())return;
        AppInfo current=apps.get(focusIndex);
        android.widget.LinearLayout menu=new android.widget.LinearLayout(getContext());
        menu.setOrientation(android.widget.LinearLayout.VERTICAL);menu.setPadding((int)dp(6),(int)dp(6),(int)dp(6),(int)dp(6));
        android.graphics.drawable.GradientDrawable bg=new android.graphics.drawable.GradientDrawable();
        bg.setColor(0xF0242424);bg.setCornerRadius(dp(12));menu.setBackground(bg);
        android.widget.PopupWindow popup=new android.widget.PopupWindow(menu,(int)dp(240),-2,true);
        popup.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
        popup.setOutsideTouchable(true);popup.setElevation(dp(8));popup.setAnimationStyle(0);
        String[] choices={"Переместить","Сведения о приложении"};
        for(int i=0;i<choices.length;i++){
            final int choice=i;
            android.widget.TextView row=new android.widget.TextView(getContext());
            row.setText(choices[i]);row.setTextSize(17);row.setTextColor(Color.WHITE);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);row.setPadding((int)dp(14),0,(int)dp(10),0);
            row.setFocusable(true);row.setClickable(true);
            row.setOnFocusChangeListener((v,f)->{v.setBackgroundColor(f?0xFF80C4FF:Color.TRANSPARENT);row.setTextColor(f?0xFF121820:Color.WHITE);});
            row.setOnClickListener(v->{
                popup.dismiss();int position=apps.indexOf(current);if(position<0)return;
                if(choice==0){
                    if(!expanded && apps.size()>cols)setExpanded(true);
                    moveMode=true;moveIndex=focusIndex=position;moveSnapshot=new ArrayList<>(apps);
                }else try{getContext().startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    android.net.Uri.fromParts("package",current.pkg,null)));}catch(RuntimeException e){Toast.makeText(getContext(),"Сведения недоступны",Toast.LENGTH_SHORT).show();}
                invalidate();
            });
            menu.addView(row,new android.widget.LinearLayout.LayoutParams(-1,(int)dp(44)));
        }
        float x=Math.max(dp(8),Math.min(getWidth()-dp(248),selectedIcon.centerX()-dp(120)));
        float y=Math.max(dp(8),selectedIcon.top-dp(112));
        popup.showAtLocation(this,android.view.Gravity.TOP|android.view.Gravity.LEFT,(int)x,(int)y);
        menu.getChildAt(0).requestFocus();
    }

    public HomeView(Context c) {
        super(c);
        setBackgroundColor(0xFF17191D);
        setFocusable(true);
        setFocusableInTouchMode(true);

        timePaint.setTextAlign(Paint.Align.CENTER);
        timePaint.setTypeface(Typeface.create("sans-serif-thin", Typeface.NORMAL));

        datePaint.setTextSize(dp(22));
        datePaint.setTextAlign(Paint.Align.CENTER);

        weatherPaint.setTextSize(dp(22));
        weatherPaint.setTextAlign(Paint.Align.CENTER);

        tooltipPaint.setColor(Color.parseColor("#E61A1A1A"));
        tooltipTextPaint.setTextSize(dp(15));
        tooltipTextPaint.setTextAlign(Paint.Align.CENTER);
        tooltipTextPaint.setColor(Color.WHITE);
        tooltipTextPaint.setTypeface(Typeface.DEFAULT_BOLD);

        platePaint.setColor(0xBF000000);
        focusPaint.setColor(0xFFE0F1FF);
        rowPaint.setColor(0x32FFFFFF);
        underlinePaint.setColor(0xFF8FCEFF);
        moveBorderPaint.setStyle(Paint.Style.STROKE);
        moveBorderPaint.setStrokeWidth(dp(4));
        moveBorderPaint.setColor(Color.parseColor("#4C8DFF"));

        btnIndex=2;
    }

    private float dp(float v) {
        return v * getResources().getDisplayMetrics().density;
    }

    void reloadPrefs() {
        SharedPreferences sp = getContext().getSharedPreferences("settings", Context.MODE_PRIVATE);
        cols=Logic.columns(sp.getString("cols","10"));
        try { clockFont = Integer.parseInt(sp.getString("clock_font", "0")); }
        catch (Exception e) { clockFont = 0; }
        try { clockColor = Integer.parseInt(sp.getString("clock_color", "0")); }
        catch (Exception e) { clockColor = 0; }
        wallpaperMode = sp.getString("wallpaper", "image");
        lang = sp.getString("lang", "ru");
        h12="12".equals(sp.getString("format","24"));
        updateClock();
    }

    private void updateClock(){
        Calendar now=Calendar.getInstance();
        int hour=now.get(Calendar.HOUR_OF_DAY);
        if(h12)hour=(hour+11)%12+1;
        clockTime=String.format(Locale.US,"%02d:%02d",hour,now.get(Calendar.MINUTE));
        Locale loc=Locale.forLanguageTag(lang);
        clockDate=new java.text.SimpleDateFormat("EEEE, d MMMM",loc).format(now.getTime());
        if(!clockDate.isEmpty())clockDate=clockDate.substring(0,1).toUpperCase(loc)+clockDate.substring(1);
        weatherLine=weatherData==null?"":Weather.tempStr(weatherData.temp)+"   "+Weather.describe(weatherData.code)+"   "+weatherData.city;
    }
    void resumeHome(){
        if(!isAttachedToWindow())return;
        active=true;
        reloadPrefs();
        String key=wallpaperMode+Prefs.getStr(getContext(),"local","");
        if(!key.equals(loadedPhoto)||"custom".equals(wallpaperMode)){
            loadedPhoto=key;
            if("gray".equals(wallpaperMode)||"white".equals(wallpaperMode)){
                wallGeneration++;wallpaper=null;
            }else loadWallpaperAsync();
        }
        Weather.Data cache=getContext().getSharedPreferences("weather",0).getBoolean("disabled",false)?null:Weather.cached(getContext());
        if(cache==null && weatherData!=null)nextWeather=0;
        if(!getContext().getSharedPreferences("weather",0).getBoolean("disabled",false) &&
                cache==null && Prefs.sp(getContext()).getLong("weatherVersion",0)!=getContext().getSharedPreferences("weather",0).getLong("generation",0)){
            Prefs.sp(getContext()).edit().putLong("weatherVersion",getContext().getSharedPreferences("weather",0).getLong("generation",0)).apply();
            nextWeather=0;
        }
        weatherData=cache;updateClock();
        removeCallbacks(tick);post(tick);
    }
    void pauseHome(){
        active=false;invalidate();removeCallbacks(tick);removeCallbacks(longPress);
        centerDown=false;longPressFired=false;
        if(moveMode)cancelMove();
    }
    @Override protected void onAttachedToWindow(){
        super.onAttachedToWindow();
        android.content.IntentFilter f=new android.content.IntentFilter(Intent.ACTION_PACKAGE_ADDED);
        f.addAction(Intent.ACTION_PACKAGE_REMOVED);f.addAction(Intent.ACTION_PACKAGE_CHANGED);f.addDataScheme("package");
        try {getContext().registerReceiver(packages,f);registered=true;}catch(RuntimeException ignored){}
        loadAppsAsync();resumeHome();requestFocus();
    }
    @Override protected void onDetachedFromWindow(){
        pauseHome();wallGeneration++;appGeneration++;
        if(registered){getContext().unregisterReceiver(packages);registered=false;}
        super.onDetachedFromWindow();
    }
    private void loadAppsAsync() {
        final int generation=++appGeneration;
        final Context c = getContext();
        new Thread(new Runnable() {
            @Override public void run() {
                final List<AppInfo> list;
                try {list=orderBySaved(Apps.all(c),c);} catch(RuntimeException e){return;}
                post(new Runnable() {
                    @Override public void run() {
                        if(generation!=appGeneration || moveMode)return;
                        apps=list;
                        if(!expanded || apps.size()<=cols)collapse();
                        if(!apps.isEmpty() && getContext().getSharedPreferences("order",0).getString("apps","").isEmpty())saveOrder();
                        focusIndex = Math.min(focusIndex, Math.max(0, apps.size() - 1));
                        invalidate();
                    }
                });
            }
        }, "apps").start();
    }

    private static List<AppInfo> orderBySaved(List<AppInfo> all, Context c) {
        SharedPreferences sp = c.getSharedPreferences("order", Context.MODE_PRIVATE);
        String saved = sp.getString("apps", "");
        List<AppInfo> ordered = new ArrayList<>();
        if (!saved.isEmpty()) {
            for (String pkg : saved.split(",")) {
                for (AppInfo a : all) {
                    if (a.pkg.equals(pkg) && !ordered.contains(a)) {
                        ordered.add(a);
                        break;
                    }
                }
            }
        }
        for (AppInfo a : all) {
            if (!ordered.contains(a)) ordered.add(a);
        }
        return ordered;
    }

    private void saveOrder() {
        StringBuilder sb = new StringBuilder();
        for (AppInfo a : apps) {
            if (sb.length() > 0) sb.append(',');
            sb.append(a.pkg);
        }
        getContext().getSharedPreferences("order", Context.MODE_PRIVATE)
                .edit().putString("apps", sb.toString()).apply();
    }

    private void updateWallpaper(){
        wallBusy=true;
        Context c=getContext().getApplicationContext();
        new Thread(()->{
            boolean changed=false;
            try {changed=Wallpaper.update(c);}catch(RuntimeException ignored){}
            final boolean refreshed=changed;
            post(()->{
                wallBusy=false;
                if(refreshed && active && "online".equals(wallpaperMode)){
                    loadedPhoto=wallpaperMode+Prefs.getStr(c,"local","");
                    loadWallpaperAsync();
                }
            });
        },"online-bg").start();
    }
    private void loadWallpaperAsync() {
        int generation=++wallGeneration;
        Context c=getContext().getApplicationContext();
        new Thread(()->{
            Bitmap b=Wallpaper.load(c);
            post(()->{
                if(generation!=wallGeneration || b==null)return;
                wallpaper=b;
                sampleWallpaper();
                invalidate();
            });
        },"wallpaper").start();
    }
    @Override protected void onSizeChanged(int w,int h,int oldW,int oldH){
        super.onSizeChanged(w,h,oldW,oldH);
        sampleWallpaper();
    }
    private void sampleWallpaper(){
        if(wallpaper==null || getWidth()==0 || getHeight()==0)return;
        destRect.set(0,0,getWidth(),getHeight());
        srcRect.set(Wallpaper.crop(wallpaper,getWidth(),getHeight()));
        darkText=Wallpaper.bright(wallpaper,srcRect,.30f,.32f,.40f,.16f);
        darkDate=Wallpaper.bright(wallpaper,srcRect,.28f,.22f,.44f,.07f);
        darkButtons=Wallpaper.bright(wallpaper,srcRect,.75f,.025f,.24f,.13f);
    }

    private void loadWeatherAsync() {
        final Context c = getContext();
        Weather.Data cached = Weather.cached(c);
        if (cached != null) {
            weatherData = cached;
            invalidate();
        }
        new Thread(new Runnable() {
            @Override public void run() {
                final Weather.Data d = Weather.fetch(c);
                post(new Runnable() {
                    @Override public void run() {
                        if (d != null && isAttachedToWindow()) {
                            weatherData = d;
                            updateClock();
                            invalidate();
                        }
                    }
                });
            }
        }, "weather").start();
    }

    private void applyTextColors(){
        boolean solid="gray".equals(wallpaperMode)||"white".equals(wallpaperMode);
        boolean dark=clockColor==1 || clockColor==0 && (solid || wallpaper!=null && darkText);
        boolean dateDark=clockColor==1 || clockColor==0 && (solid || wallpaper!=null && darkDate);
        darkTextMode=solid || wallpaper!=null && darkButtons;
        timePaint.setColor(dark?0xFF13171A:Color.WHITE);
        datePaint.setColor(dateDark?0xFF161A20:Color.WHITE);
        timePaint.setShadowLayer(dp(3),0,dp(1),dark?0x44FFFFFF:0x66000000);
        datePaint.setShadowLayer(dp(2),0,dp(1),dateDark?0x77FFFFFF:0x99000000);
    }

    private int dockCount() {
        return Math.min(cols, apps.size());
    }

    private void moveLeft() {
        if (moveMode) { moveTo(-1, 0); return; }
        if (focusOnButtons) { btnIndex = Math.max(0, btnIndex - 1); }
        else if (expanded) { int col = focusIndex % cols; if (col > 0) focusIndex--; }
        else { focusIndex = Math.max(0, focusIndex - 1); }
        invalidate();
    }

    private void moveRight() {
        if (moveMode) { moveTo(1, 0); return; }
        if (focusOnButtons) { btnIndex = Math.min(BTN_COUNT - 1, btnIndex + 1); }
        else if (expanded) { int col = focusIndex % cols; if (col < cols - 1 && focusIndex + 1 < apps.size()) focusIndex++; }
        else { focusIndex = Logic.visible(focusIndex+1,dockCount()); }
        invalidate();
    }

    private void moveUp() {
        if (moveMode) { moveTo(0, -1); return; }
        if (focusOnButtons) { return; }
        if (expanded) {
            if (focusIndex < cols) {
                collapse();
            } else {
                focusIndex -= cols;
            }
        } else {
            focusOnButtons = true;
            btnIndex=2;
        }
        invalidate();
    }

    private void moveDown() {
        if (moveMode) { moveTo(0, 1); return; }
        if (focusOnButtons) { focusOnButtons = false; }
        else if (expanded) {
            focusIndex=Logic.down(focusIndex,apps.size(),cols);
        } else {
            if (apps.size() > dockCount()) setExpanded(true);
        }
        invalidate();
    }

    private int neighborIndex(int dx, int dy) {
        if (dy == -1) { // вверх
            if (moveIndex < cols) return -1;
            return moveIndex - cols;
        } else if (dy == 1) { // вниз
            int n=Logic.down(moveIndex,apps.size(),cols);
            return n==moveIndex ? -1 : n;
        } else {
            int col = moveIndex % cols;
            if (dx == -1 && col <= 0) return -1;
            if (dx == 1 && (col >= cols - 1 || moveIndex + 1 >= apps.size())) return -1;
            return moveIndex + dx;
        }
    }

    /** Перемещение вставкой: убираем элемент и вставляем на место соседа, список сдвигается. */
    private void moveTo(int dx, int dy) {
        int j = neighborIndex(dx, dy);
        if (j < 0) return;
        if(j>=cols && !expanded)setExpanded(true);
        AppInfo x = apps.remove(moveIndex);
        int ins = Math.max(0, Math.min(j, apps.size()));
        apps.add(ins, x);
        moveIndex = ins;
        focusIndex = ins;
        invalidate();
    }

    private void activate() {
        if (focusOnButtons) {
            if(btnIndex==0) SettingsActivity.openMod(getContext(),true);
            else if(btnIndex==1)getContext().startActivity(new Intent(getContext(),WeatherActivity.class).addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION));
            else SettingsActivity.openMod(getContext(),false);
        } else if (focusIndex>=0 && focusIndex<apps.size()) {
            try { getContext().startActivity(apps.get(focusIndex).launch); }
            catch(RuntimeException e) {
                Toast.makeText(getContext(),"Не удалось открыть приложение",Toast.LENGTH_SHORT).show();
                loadAppsAsync();
            }
        }
    }

    private void cancelMove() {
        apps = moveSnapshot;
        moveMode = false;
        focusIndex = Math.min(focusIndex, Math.max(0, apps.size() - 1));
        invalidate();
    }

    private void commitMove() {
        moveMode = false;
        saveOrder();
        invalidate();
    }

    void collapse() {
        focusIndex=Logic.collapse(focusIndex,apps.size(),cols);
        firstRow=1;
        if(expanded)setExpanded(false);
        invalidate();
    }

    private void setExpanded(boolean exp) {
        if (expanded == exp && (expandAnim == null || !expandAnim.isRunning())) return;
        expanded = exp;
        if (expandAnim != null) expandAnim.cancel();
        float to = exp ? 1f : 0f;
        expandAnim = android.animation.ValueAnimator.ofFloat(expandProgress, to);
        expandAnim.setDuration(exp ? 240 : 190);
        expandAnim.setInterpolator(new android.view.animation.DecelerateInterpolator());
        expandAnim.addUpdateListener(a -> {
            expandProgress = (float) a.getAnimatedValue();
            postInvalidateOnAnimation();
        });
        expandAnim.start();
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        switch (keyCode) {
            case KeyEvent.KEYCODE_MENU:
                if(event.getRepeatCount()==0)getContext().startActivity(new Intent(getContext(),SettingsActivity.class).addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION));
                return true;
            case KeyEvent.KEYCODE_DPAD_LEFT: moveLeft(); return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT: moveRight(); return true;
            case KeyEvent.KEYCODE_DPAD_UP: moveUp(); return true;
            case KeyEvent.KEYCODE_DPAD_DOWN: moveDown(); return true;
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
                if (event.getRepeatCount()!=0 || centerDown) return true;
                centerDown = true;
                if (moveMode) return true;
                postDelayed(longPress, 550);
                return true;
            case KeyEvent.KEYCODE_BACK:
                if(focusOnButtons){focusOnButtons=false;invalidate();return true;}
                if (moveMode) { cancelMove(); return true; }
                if (expanded) { collapse(); return true; }
                return true;
            case KeyEvent.KEYCODE_HOME:
                if (expanded) { collapse(); return true; }
                return super.onKeyDown(keyCode, event);
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    public boolean onKeyUp(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER) {
            removeCallbacks(longPress);
            if(event.isCanceled()) {longPressFired=false; centerDown=false;return true;}
            if(longPressFired) {longPressFired=false;centerDown=false;appMenu();return true;}
            if (!centerDown) return true; // «чужая» отдача ОК — игнорируем
            centerDown = false;
            if (moveMode) { commitMove(); return true; }
            activate();
            return true;
        }
        return super.onKeyUp(keyCode, event);
    }

    // ---------- отрисовка ----------

    void drawBackground(Canvas canvas,float w,float h){
        if("gray".equals(wallpaperMode))canvas.drawColor(0xFFE9E9EC);
        else if("white".equals(wallpaperMode))canvas.drawColor(Color.WHITE);
        else if(wallpaper!=null)canvas.drawBitmap(wallpaper,srcRect,destRect,imagePaint);
        else canvas.drawColor(0xFF17191D);
    }
    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w=getWidth(),h=getHeight();
        if(w<=0 || h<=0)return;
        drawBackground(canvas,w,h);
        applyTextColors();
        float p=expandProgress;
        if(p>0){
            overlay.setColor(((int)(p*86))<<24);
            canvas.drawRect(0,0,w,h,overlay);
        }
        float cy=h*(.41f-.25f*p);
        float scale=1-.40f*p;
        float size=Math.min(dp(112),h*.215f)*scale;
        datePaint.setTextSize(Math.min(dp(18),h*.034f)*scale);
        weatherPaint.setTextSize(Math.min(dp(18),h*.034f)*scale);
        weatherPaint.setColor(datePaint.getColor());
        canvas.drawText(clockDate,w/2,cy-size*.72f,datePaint);
        ClockFace.draw(canvas,clockTime,w/2,cy,size,clockFont,timePaint);
        String below=weatherLine;
        if(h12)below=(Calendar.getInstance().get(Calendar.HOUR_OF_DAY)<12?"AM":"PM")+(below.isEmpty()?"":"   ·   "+below);
        canvas.drawText(below,w/2,cy+size*.74f,weatherPaint);
        drawButtons(canvas,w);
        drawDockLayer(canvas,w,h);
        drawChevron(canvas,w,h);
    }

    private void drawChevron(Canvas canvas, float w, float h) {
        float a = 1f - Math.min(1f, expandProgress * 1.8f);
        if (a <= 0.02f) return;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(dp(2.8f));
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setColor(darkTextMode ? Color.parseColor("#1A1A1A") : Color.WHITE);
        p.setAlpha((int) (195 * a));
        float cx = w / 2f;
        float cy = h - dp(9);
        float half = dp(24);
        float drop = dp(6);
        Path path = new Path();
        path.moveTo(cx - half, cy - drop);
        path.lineTo(cx, cy + drop);
        path.lineTo(cx + half, cy - drop);
        canvas.drawPath(path, p);
    }

    private void drawButtons(Canvas canvas, float w) {
        float size = dp(30);
        float gap = dp(24);
        float margin = dp(30);
        float total = BTN_COUNT * size + (BTN_COUNT - 1) * gap;
        float left = w - margin - total;
        float top = dp(26);
        for (int i = 0; i < BTN_COUNT; i++) {
            float l = left + i * (size + gap);
            boolean focused = focusOnButtons && btnIndex == i;
            if (focused) {
                Paint bg=btnFocusPaint;
                bg.setColor(darkTextMode ? 0x1F000000 : 0x33FFFFFF);
                canvas.drawRoundRect(new RectF(l - dp(8), top - dp(8), l + size + dp(8), top + size + dp(8)),
                        dp(14), dp(14), bg);
            }
            if(focused && active)drawTooltip(canvas,BUTTONS[i],l+size/2,top+size+dp(58));
            drawGlyph(canvas, i, new RectF(l, top, l + size, top + size),
                    darkTextMode ? Color.parseColor("#1A1A1A") : Color.WHITE);
        }
    }

    private void drawGlyph(Canvas canvas, int which, RectF r, int color) {
        iconStroke.setColor(color);
        iconStroke.setStyle(Paint.Style.STROKE);
        iconStroke.setStrokeWidth(dp(2.4f));
        iconStroke.setStrokeCap(Paint.Cap.ROUND);
        iconStroke.setStrokeJoin(Paint.Join.ROUND);
        iconFill.setColor(color);
        iconFill.setStyle(Paint.Style.FILL);
        float cx = r.centerX(), cy = r.centerY(), s = r.width();
        if(which==0){
            canvas.drawRoundRect(r.left+s*.04f,r.top+s*.14f,r.right-s*.04f,r.bottom-s*.22f,dp(4),dp(4),iconStroke);
            canvas.drawLine(cx-s*.22f,r.bottom-s*.04f,cx+s*.22f,r.bottom-s*.04f,iconStroke);
        } else if (which == 1) {
            // солнце (погода)
            float rad = s * 0.19f;
            canvas.drawCircle(cx, cy, rad, iconStroke);
            for (int i = 0; i < 8; i++) {
                double a = i * Math.PI / 4.0;
                float x1 = cx + (float) (Math.cos(a) * (rad + s * 0.09f));
                float y1 = cy + (float) (Math.sin(a) * (rad + s * 0.09f));
                float x2 = cx + (float) (Math.cos(a) * (rad + s * 0.19f));
                float y2 = cy + (float) (Math.sin(a) * (rad + s * 0.19f));
                canvas.drawLine(x1, y1, x2, y2, iconStroke);
            }
        } else {
            // ползунки (настройки)
            float[] knobs = {-0.22f, 0.10f, -0.06f};
            for (int i = 0; i < 3; i++) {
                float y = cy + (i - 1) * s * 0.26f;
                canvas.drawLine(cx - s * 0.40f, y, cx + s * 0.40f, y, iconStroke);
                canvas.drawCircle(cx + knobs[i] * s, y, dp(3.6f), iconFill);
            }
        }
    }

    private void drawDockLayer(Canvas canvas,float w,float h){
        int count=dockCount();
        if(count==0){
            tooltipTextPaint.setColor(darkTextMode?Color.BLACK:Color.WHITE);
            canvas.drawText("Приложения",w/2,h-dp(56),tooltipTextPaint);
            tooltipTextPaint.setColor(Color.WHITE);return;
        }
        float cell=Math.min(dp(72),(w-dp(66))/count);
        float rowH=Math.min(dp(58),Math.min(cell*.94f,h*.134f));
        float pad=dp(6), bottom=h-dp(24), width=count*cell+pad*2;
        float left=(w-width)/2;
        int rows=Logic.rows(apps.size(),cols);
        int cap=Math.max(1,(int)((bottom-h*.29f-2*pad)/rowH)-1);
        int n=Math.min(cap,rows-1);
        firstRow=Logic.scroll(firstRow,focusIndex/cols,cap,rows);
        float top=bottom-(rowH+2*pad)-n*rowH*expandProgress;
        float y=top+pad;
        float icon=Math.min(dp(46),rowH*.80f);
        RectF plate=new RectF(left,top,left+width,bottom);
        platePath.reset();platePath.addRoundRect(plate,dp(24),dp(24),Path.Direction.CW);
        canvas.save();
        canvas.clipPath(platePath);
        canvas.drawRoundRect(plate,dp(24),dp(24),platePaint);
        if(expandProgress>0) {
            rowPaint.setAlpha((int)(expandProgress*48));
            canvas.drawRoundRect(left+dp(7),y-dp(2),left+width-dp(7),y+rowH+dp(2),dp(17),dp(17),rowPaint);
        }
        for(int i=0;i<count;i++)drawIcon(canvas,apps.get(i),i,left+pad,y,cell,icon,rowH);
        if(expandProgress>0){
            for(int r=0;r<n;r++){
                float yy=y+rowH*(1+r);
                if(yy>=bottom)break;
                for(int c=0;c<cols;c++){
                    int i=(firstRow+r)*cols+c;
                    if(i>=apps.size())break;
                    drawIcon(canvas,apps.get(i),i,left+pad,yy,cell,icon,rowH);
                }
            }
            if(rows-1>cap){
                float track=rowH*cap,sy=y+rowH+track*(firstRow-1)/(rows-1);
                canvas.drawRoundRect(left+width-dp(6),sy,left+width-dp(3),sy+track*cap/(rows-1),dp(2),dp(2),underlinePaint);
            }
        }
        canvas.restore();
        if(active && !focusOnButtons && focusIndex<apps.size()){
            String label=moveMode?"Переместить  ·  OK — сохранить  ·  BACK — отменить":apps.get(focusIndex).label;
            float x=left+pad+(focusIndex%cols+.5f)*cell;
            drawTooltip(canvas,label,x,top);
        }
    }

    private void drawIcon(Canvas canvas, AppInfo app, int idx, float left, float top,
                          float cell, float icon, float rowH) {
        float cx = left + (idx % cols) * cell + cell / 2f;
        float cy = top + rowH / 2f;
        boolean focused = !focusOnButtons && focusIndex == idx;
        boolean isMoving = moveMode && moveIndex == idx;
        if(focused)selectedIcon.set(cx-icon/2,cy-icon/2,cx+icon/2,cy+icon/2);
        if(focused)icon*=1.05f;
        float focusSize=Math.min(cell*.92f,rowH*.91f);
        RectF fr = new RectF(cx - focusSize / 2f, cy - focusSize / 2f,
                cx + focusSize / 2f, cy + focusSize / 2f);
        if (focused && !isMoving) {
            canvas.drawRoundRect(fr, dp(14), dp(14), focusPaint);
        }
        android.graphics.drawable.Drawable d = app.icon;
        if (d != null) {
            canvas.save();
            if(focused){
                platePath.reset();
                platePath.addRoundRect(fr,dp(14),dp(14),Path.Direction.CW);
                canvas.clipPath(platePath);
            }
            float il = cx - icon / 2f;
            float it = cy - icon / 2f;
            d.setBounds((int) il, (int) it, (int) (il + icon), (int) (it + icon));
            d.draw(canvas);
            canvas.restore();
        }
        if(focused && !isMoving){
            moveBorderPaint.setStrokeWidth(dp(2));
            moveBorderPaint.setColor(0xFFA8DCFF);
            canvas.drawRoundRect(fr,dp(14),dp(14),moveBorderPaint);
        }
        if (isMoving || (longPressFired && focused)) {
            moveBorderPaint.setStrokeWidth(dp(4));moveBorderPaint.setColor(0xFF4C8DFF);
            canvas.drawRoundRect(fr, dp(14), dp(14), moveBorderPaint);
        }
    }

    private void drawTooltip(Canvas canvas, String label, float cx, float iconTop) {
        String t=label.length()>34 && !moveMode?label.substring(0,33)+"…":label;
        float tw = tooltipTextPaint.measureText(t);
        float bw = tw + dp(28);
        float bh = dp(26);
        float bx = cx - bw / 2f;
        float by = iconTop - dp(30);
        if (bx < dp(8)) bx = dp(8);
        if (bx + bw > getWidth() - dp(8)) bx = getWidth() - dp(8) - bw;
        canvas.drawRoundRect(new RectF(bx, by, bx + bw, by + bh), dp(10), dp(10), tooltipPaint);
        Paint.FontMetrics fm = tooltipTextPaint.getFontMetrics();
        float ty = by + bh / 2f - (fm.ascent + fm.descent) / 2f;
        canvas.drawText(t, bx + bw / 2f, ty, tooltipTextPaint);
    }
}
