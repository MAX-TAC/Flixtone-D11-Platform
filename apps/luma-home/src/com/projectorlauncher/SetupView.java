package com.projectorlauncher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.wifi.ScanResult;
import android.net.wifi.WifiManager;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowInsets;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.Toast;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Мастер первичной настройки в стиле tvOS. */
public class SetupView extends FrameLayout {

    private static final String[] POS_ASSETS = {"desktop_front.png", "desktop_rear.png", "ceiling_front.png", "ceiling_rear.png"};
    private static final int[] FLIP_MODES = {0, 2, 1, 3};

    private static final String[][] LANGS = {
            {"ru", "Русский"}, {"uk", "Українська"}, {"en", "English"}, {"de", "Deutsch"},
            {"fr", "Français"}, {"es", "Español"}, {"it", "Italiano"}, {"pt", "Português"},
            {"tr", "Türkçe"}, {"pl", "Polski"}, {"zh", "中文"}, {"ar", "العربية"}};

    private static final String[][] TITLES = {
            {"Положение проектора", "Язык", "WiFi", "Местоположение для погоды"},
            {"Положення проєктора", "Мова", "WiFi", "Розташування для погоди"},
            {"Projector Position", "Language", "WiFi", "Location for weather"},
            {"Projektorposition", "Sprache", "WiFi", "Standort für Wetter"},
            {"Position du projecteur", "Langue", "WiFi", "Localisation météo"},
            {"Posición del proyector", "Idioma", "WiFi", "Ubicación del clima"},
            {"Posizione proiettore", "Lingua", "WiFi", "Posizione meteo"},
            {"Posição do projetor", "Idioma", "WiFi", "Localização do clima"},
            {"Projektör Konumu", "Dil", "WiFi", "Hava durumu konumu"},
            {"Położenie projektora", "Język", "WiFi", "Lokalizacja pogody"},
            {"投影仪位置", "语言", "WiFi", "天气位置"},
            {"موضع جهاز العرض", "اللغة", "WiFi", "موقع الطقس"},
    };

    private static final String[] SKIP = {"Пропустить", "Пропустити", "Skip", "Überspringen", "Ignorer", "Omitir", "Salta", "Pular", "Atla", "Pomiń", "跳过", "تخطي"};
    private static final String[] DONE = {"Готово", "Готово", "Done", "Fertig", "Terminé", "Listo", "Fatto", "Concluído", "Bitti", "Gotowe", "完成", "تم"};
    private static final String[] AUTO = {"Автоматически по сети", "Автоматично по мережі", "Automatically by network", "Automatisch per Netz", "Automatiquement par réseau", "Automáticamente por red", "Automaticamente via rete", "Automaticamente pela rede", "Ağ üzerinden otomatik", "Automatycznie po sieci", "自动按网络", "تلقائي عبر الشبكة"};
    private static final String[] SEARCH_HINT = {"Поиск города…", "Пошук міста…", "Search city…", "Stadt suchen…", "Rechercher une ville…", "Buscar ciudad…", "Cerca città…", "Buscar cidade…", "Şehir ara…", "Szukaj miasta…", "搜索城市…", "ابحث عن مدينة…"};

    private int step,sel,start;
    private int langSel=-1;
    private final Bitmap[] posImages=new Bitmap[4];
    private boolean wifiVisited;

    private final Paint bgPaint = new Paint();
    private final Paint titlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint subPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rowFocusPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textFocusPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint checkPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    
    

    public SetupView(Context c) {
        super(c);
        setFocusable(true);
        setFocusableInTouchMode(true);
        setWillNotDraw(false);
        setBackgroundColor(Color.parseColor("#0B0B0E"));

        titlePaint.setColor(Color.WHITE);
        titlePaint.setTextSize(dp(30));
        titlePaint.setTextAlign(Paint.Align.CENTER);
        titlePaint.setTypeface(Typeface.DEFAULT_BOLD);

        subPaint.setColor(0xB3FFFFFF);
        subPaint.setTextSize(dp(15));
        subPaint.setTextAlign(Paint.Align.CENTER);

        rowPaint.setColor(0x26FFFFFF);
        rowFocusPaint.setColor(0xFF9ED3FF);

        borderPaint.setStyle(Paint.Style.STROKE);
        borderPaint.setStrokeWidth(dp(4));
        borderPaint.setColor(0xFF9ED3FF);

        textPaint.setColor(Color.WHITE);
        textPaint.setTextSize(dp(17));
        textPaint.setTextAlign(Paint.Align.LEFT);
        textPaint.setTypeface(Typeface.DEFAULT);

        textFocusPaint.setColor(0xFF111114);
        textFocusPaint.setTextSize(dp(17));
        textFocusPaint.setTextAlign(Paint.Align.LEFT);
        textFocusPaint.setTypeface(Typeface.DEFAULT_BOLD);

        checkPaint.setColor(0xFF5FD899);
        checkPaint.setTextSize(dp(20));
        checkPaint.setTextAlign(Paint.Align.RIGHT);
        checkPaint.setTypeface(Typeface.DEFAULT_BOLD);

        dotPaint.setColor(Color.WHITE);

    }

    private float dp(float v) {
        return v * getResources().getDisplayMetrics().density;
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        requestFocus();
        loadPosImages();
    }

    private void loadPosImages() {
        final Context c = getContext();
        new Thread(new Runnable() {
            @Override public void run() {
                for (int i = 0; i < 4; i++) {
                    posImages[i] = loadAsset(c, "setup/" + POS_ASSETS[i]);
                }
                post(new Runnable() {
                    @Override public void run() { invalidate(); }
                });
            }
        }, "setup-images").start();
    }

    private static Bitmap loadAsset(Context c, String name) {
        try {
            InputStream in = c.getAssets().open(name);
            try { return BitmapFactory.decodeStream(in); } finally { in.close(); }
        } catch (Throwable t) {
            return null;
        }
    }

    private int langIdx() {
        if (step == 1 && langSel >= 0) return langSel;
        String lang = Prefs.getStr(getContext(), "lang", "ru");
        for (int i = 0; i < LANGS.length; i++) if (LANGS[i][0].equals(lang)) return i;
        return 0;
    }

    private String t(String[] arr) {
        return arr[langIdx()];
    }

    private int listCount() {
        return step==1 ? LANGS.length : step==0 ? 4 : step==2 ? 2 : 3;
    }
    private void next(){
        if(step==3){finishSetup();return;}
        step++; sel=0; start=0; langSel=-1;
        invalidate();
    }
    private void finishSetup() {
        Prefs.putStr(getContext(), "setup_done", "1");
        try {
            ((MainActivity) getContext()).showHome();
        } catch (Throwable e) {
            ((Activity) getContext()).finish();
        }
    }

    private void activate(){
        switch(step){
            case 0:
                Prefs.putStr(getContext(),"proj_pos",String.valueOf(sel));
                next();
                break;
            case 1:
                Prefs.putStr(getContext(),"lang",LANGS[sel][0]);
                next();
                break;
            case 2:
                if(sel==1){next();return;}
                try {
                    getContext().startActivity(new Intent(Settings.ACTION_WIFI_SETTINGS));
                    wifiVisited=true;
                    sel=1;
                    invalidate();
                } catch(RuntimeException e) {
                    Toast.makeText(getContext(),"Настройки Wi-Fi недоступны",Toast.LENGTH_SHORT).show();
                }
                break;
            case 3:
                if(sel==1){
                    CityPicker.show((Activity)getContext(),place->{
                        if(isAttachedToWindow() && step==3) {
                            CityPicker.save(getContext(),place);
                            finishSetup();
                        }
                    });
                } else {
                    getContext().getSharedPreferences("weather",0).edit().clear()
                        .putBoolean("disabled",sel==2).apply();
                    finishSetup();
                }
                break;
        }
    }

    private void updateStart(int visible) {
        int count = listCount();
        if (sel < start) start = sel;
        else if (sel >= start + visible) start = sel - visible + 1;
        if (start < 0) start = 0;
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if(event.getRepeatCount()>0 && (keyCode==KeyEvent.KEYCODE_DPAD_CENTER || keyCode==KeyEvent.KEYCODE_ENTER))return true;
        switch (keyCode) {
            case KeyEvent.KEYCODE_DPAD_LEFT:
                if (step == 0 && sel % 2 == 1) { sel--; applyPos(); }
                invalidate();
                return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                if (step == 0 && sel % 2 == 0) { sel++; applyPos(); }
                invalidate();
                return true;
            case KeyEvent.KEYCODE_DPAD_UP:
                if (step == 0) {
                    if (sel >= 2) { sel -= 2; applyPos(); }
                } else {
                    sel = Math.max(0, sel - 1);
                    if(step==1) langSel = sel;
                    updateStart(6);
                }
                invalidate();
                return true;
            case KeyEvent.KEYCODE_DPAD_DOWN:
                if (step == 0) {
                    if (sel < 2) { sel += 2; applyPos(); }
                } else {
                    sel = Math.min(listCount() - 1, sel + 1);
                    if(step==1) langSel = sel;
                    updateStart(6);
                }
                invalidate();
                return true;
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
                activate();
                return true;
            case KeyEvent.KEYCODE_BACK:
                if (step > 0) {
                    step--; sel = 0; start = 0; langSel = -1;
                    invalidate();
                }
                return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    private void applyPos() {
        Projector.setMode(FLIP_MODES[sel]);
    }

    // ---------- отрисовка ----------

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();

        bgPaint.setShader(new LinearGradient(0, 0, 0, h, 0xFF18181E, 0xFF0B0B0E, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, bgPaint);
        bgPaint.setShader(null);

        if (step != 0) {
            canvas.drawText(TITLES[langIdx()][step], w / 2f, dp(120), titlePaint);
        }

        if (step == 0) drawPosition(canvas, w, h);
        else drawRows(canvas, w, h, 6);

        drawDots(canvas, w, h);
    }

    private void drawPosition(Canvas canvas, float w, float h) {
        float imgW = dp(260);
        float imgH = dp(150);
        float gap = dp(20);
        float totalW = imgW * 2 + gap;
        float totalH = imgH * 2 + gap;
        float left0 = (w - totalW) / 2f;
        float top0 = (h - totalH) / 2f;
        for (int i = 0; i < 4; i++) {
            int r = i / 2;
            int col = i % 2;
            float left = left0 + col * (imgW + gap);
            float top = top0 + r * (imgH + gap);
            RectF rect = new RectF(left, top, left + imgW, top + imgH);
            if (posImages[i] != null) {
                canvas.drawBitmap(posImages[i], null, rect, null);
            } else {
                canvas.drawRoundRect(rect, dp(16), dp(16), rowPaint);
            }
            if (sel == i) {
                canvas.drawRoundRect(rect, dp(16), dp(16), borderPaint);
            }
        }
    }

    private void drawRows(Canvas canvas, float w, float h, int visible) {
        int count = listCount();
        float rowH = dp(50);
        float rowW = dp(520);
        float left = (w - rowW) / 2f;
        float top0 = dp(160);
        for (int i = start; i < count && i < start + visible; i++) {
            float top = top0 + (i - start) * rowH;
            drawRow(canvas, left, top, rowW, rowH - dp(8), labelFor(i), sel == i, isChecked(i));
        }
    }

    private String labelFor(int i) {
        if(step==1)return LANGS[i][1];
        if(step==2)return i==0?"Wi-Fi":t(wifiVisited?DONE:SKIP);
        if(i==0)return t(AUTO);
        if(i==1)return t(SEARCH_HINT);
        return t(SKIP);
    }

    private boolean isChecked(int i) {
        if (step == 1) {
            String lang = Prefs.getStr(getContext(), "lang", "ru");
            return LANGS[i][0].equals(lang);
        }
        return false;
    }

    private void drawRow(Canvas canvas, float left, float top, float rowW, float rowH,
                         String label, boolean focused, boolean checked) {
        RectF r = new RectF(left, top, left + rowW, top + rowH);
        canvas.drawRoundRect(r, dp(12), dp(12), focused ? rowFocusPaint : rowPaint);
        Paint p = focused ? textFocusPaint : textPaint;
        p.setTextAlign(Paint.Align.LEFT);
        canvas.drawText(label, left + dp(22), r.centerY() - (p.ascent() + p.descent()) / 2f, p);
        if (checked) {
            canvas.drawText("\u2713", left + rowW - dp(22), r.centerY() - (checkPaint.ascent() + checkPaint.descent()) / 2f, checkPaint);
        }
    }

    private void drawDots(Canvas canvas, float w, float h) {
        float total = 4 * dp(22);
        float startX = (w - total) / 2f;
        for (int i = 0; i < 4; i++) {
            float cx = startX + i * dp(22) + dp(11);
            if (i == step) {
                canvas.drawCircle(cx, dp(40), dp(5), dotPaint);
            } else {
                dotPaint.setColor(0x59FFFFFF);
                canvas.drawCircle(cx, dp(40), dp(4), dotPaint);
                dotPaint.setColor(Color.WHITE);
            }
        }
    }
}
