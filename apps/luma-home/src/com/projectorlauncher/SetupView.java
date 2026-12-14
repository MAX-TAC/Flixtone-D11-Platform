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
    private static final String[] SCANNING = {"Сканирование…", "Сканування…", "Scanning…", "Suche…", "Recherche…", "Buscando…", "Scansione…", "Procurando…", "Taranıyor…", "Skanowanie…", "扫描中…", "جارٍ البحث…"};
    private static final String[] NO_NETS = {"Сетей не найдено", "Мереж не знайдено", "No networks found", "Keine Netzwerke gefunden", "Aucun réseau trouvé", "No se encontraron redes", "Nessuna rete trovata", "Nenhuma rede encontrada", "Ağ bulunamadı", "Nie znaleziono sieci", "未找到网络", "لم يتم العثور على شبكات"};
    private static final String[] SEARCH_HINT = {"Поиск города…", "Пошук міста…", "Search city…", "Stadt suchen…", "Rechercher une ville…", "Buscar ciudad…", "Cerca città…", "Buscar cidade…", "Şehir ara…", "Szukaj miasta…", "搜索城市…", "ابحث عن مدينة…"};

    private int step = 0;
    private int sel = 0;
    private int start = 0;
    private int langSel = -1;
    private boolean focusOnSearch = false;
    private boolean autoLoc = true;
    private int imeBottom = 0;
    private boolean suppressSearch = false;

    private final Bitmap[] posImages = new Bitmap[4];
    private List<ScanResult> wifiResults = new ArrayList<>();
    private boolean wifiLoading = false;
    private List<Weather.Place> cityResults = new ArrayList<>();

    private EditText searchBox;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable doSearch = new Runnable() {
        @Override public void run() {
            final String q = searchBox.getText().toString().trim();
            if (q.isEmpty()) {
                cityResults.clear();
                invalidate();
                return;
            }
            final Context c = getContext();
            new Thread(new Runnable() {
                @Override public void run() {
                    final List<Weather.Place> found;
                    try {
                        found = Weather.search(q);
                    } catch (Exception e) {
                        return;
                    }
                    post(new Runnable() {
                        @Override public void run() {
                            cityResults = found;
                            invalidate();
                        }
                    });
                }
            }).start();
        }
    };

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
    private final Paint toggleTrack = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint toggleKnob = new Paint(Paint.ANTI_ALIAS_FLAG);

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
        rowFocusPaint.setColor(0xF2FFFFFF);

        borderPaint.setStyle(Paint.Style.STROKE);
        borderPaint.setStrokeWidth(dp(4));
        borderPaint.setColor(Color.WHITE);

        textPaint.setColor(Color.WHITE);
        textPaint.setTextSize(dp(17));
        textPaint.setTextAlign(Paint.Align.LEFT);
        textPaint.setTypeface(Typeface.DEFAULT);

        textFocusPaint.setColor(0xFF111114);
        textFocusPaint.setTextSize(dp(17));
        textFocusPaint.setTextAlign(Paint.Align.LEFT);
        textFocusPaint.setTypeface(Typeface.DEFAULT_BOLD);

        checkPaint.setColor(0xFF30D158);
        checkPaint.setTextSize(dp(20));
        checkPaint.setTextAlign(Paint.Align.RIGHT);
        checkPaint.setTypeface(Typeface.DEFAULT_BOLD);

        dotPaint.setColor(Color.WHITE);

        toggleTrack.setColor(0x55FFFFFF);
        toggleKnob.setColor(Color.WHITE);

        searchBox = new EditText(c);
        searchBox.setSingleLine(true);
        searchBox.setHint("Поиск города…");
        searchBox.setTextColor(Color.WHITE);
        searchBox.setHintTextColor(0x66FFFFFF);
        GradientDrawable sbg = new GradientDrawable();
        sbg.setCornerRadius(dp(12));
        sbg.setColor(0x26FFFFFF);
        searchBox.setBackground(sbg);
        searchBox.setTextSize(17);
        searchBox.setTypeface(Typeface.DEFAULT_BOLD);
        searchBox.setPadding((int) dp(22), 0, (int) dp(22), 0);
        searchBox.setVisibility(GONE);
        searchBox.setFocusable(true);
        searchBox.setOnKeyListener(new OnKeyListener() {
            @Override public boolean onKey(View v, int keyCode, KeyEvent event) {
                if (event.getAction() == KeyEvent.ACTION_DOWN) {
                    if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
                        focusOnSearch = false;
                        sel = 1;
                        if (cityResults.isEmpty()) sel = 2;
                        SetupView.this.requestFocus();
                        return true;
                    }
                    if (keyCode == KeyEvent.KEYCODE_DPAD_UP) {
                        focusOnSearch = false;
                        sel = 0;
                        SetupView.this.requestFocus();
                        return true;
                    }
                }
                return false;
            }
        });
        searchBox.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {
                if (suppressSearch) return;
                handler.removeCallbacks(doSearch);
                handler.postDelayed(doSearch, 500);
            }
            @Override public void afterTextChanged(Editable e) { }
        });
        addView(searchBox, new FrameLayout.LayoutParams((int) dp(520), (int) dp(42),
                Gravity.TOP | Gravity.CENTER_HORIZONTAL));
        ((FrameLayout.LayoutParams) searchBox.getLayoutParams()).topMargin = (int) dp(218);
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
        return LANGS.length;
    }

    private int itemCount() {
        if (step == 0) return 4;
        return LANGS.length;
    }

    private void next() {
        if (step < 1) {
            step++;
            sel = 0;
            start = 0;
            langSel = -1;
        } else {
            finishSetup();
        }
        invalidate();
    }

    private void enterCity() {
        searchBox.setHint(t(SEARCH_HINT));
        String city = getContext().getSharedPreferences("weather", Context.MODE_PRIVATE).getString("city", "");
        suppressSearch = true;
        searchBox.setText(city);
        suppressSearch = false;
        autoLoc = getContext().getSharedPreferences("weather", Context.MODE_PRIVATE).getString("lat", null) == null;
        cityResults.clear();
        searchBox.setVisibility(autoLoc ? GONE : VISIBLE);
        focusOnSearch = false;
    }

    private void finishSetup() {
        Prefs.putStr(getContext(), "setup_done", "1");
        try {
            ((MainActivity) getContext()).showHome();
        } catch (Throwable e) {
            ((Activity) getContext()).finish();
        }
    }

    private void startWifiScan() {
        wifiLoading = true;
        wifiResults.clear();
        invalidate();
        try {
            Settings.Secure.putInt(getContext().getContentResolver(), Settings.Secure.LOCATION_MODE, 3);
        } catch (Throwable ignored) { }
        final Context c = getContext();
        new Thread(new Runnable() {
            @Override public void run() {
                final List<ScanResult> nets = scanNetworks(c);
                post(new Runnable() {
                    @Override public void run() {
                        wifiResults = nets;
                        wifiLoading = false;
                        invalidate();
                    }
                });
            }
        }, "wifiscan").start();
    }

    private static List<ScanResult> scanNetworks(Context c) {
        List<ScanResult> out = new ArrayList<>();
        List<String> seen = new ArrayList<>();
        try {
            WifiManager wm = (WifiManager) c.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            if (wm != null && wm.isWifiEnabled()) {
                wm.startScan();
                Thread.sleep(1500);
                List<ScanResult> results = wm.getScanResults();
                Collections.sort(results, (a, b) -> Integer.compare(b.level, a.level));
                for (ScanResult r : results) {
                    if (r.SSID != null && !r.SSID.isEmpty() && !seen.contains(r.SSID)) {
                        seen.add(r.SSID);
                        out.add(r);
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return out;
    }

    private void selectWifi() {
        if (sel >= wifiResults.size()) { next(); return; }
        ScanResult r = wifiResults.get(sel);
        String caps = r.capabilities == null ? "" : r.capabilities;
        boolean open = !caps.contains("WEP") && !caps.contains("WPA") && !caps.contains("PSK")
                && !caps.contains("EAP") && !caps.contains("SAE");
        if (open) connectWifi(r, "");
        else askPassword(r);
    }

    private static String securityName(String caps) {
        if (caps == null) return "NONE";
        if (caps.contains("WEP")) return "WEP";
        if (caps.contains("SAE")) return "SAE";
        if (caps.contains("WPA") || caps.contains("PSK")) return "WPA_PSK";
        if (caps.contains("EAP")) return "EAP";
        return "NONE";
    }

    private void askPassword(final ScanResult r) {
        final Activity a = (Activity) getContext();
        final EditText in = new EditText(a);
        in.setSingleLine(true);
        in.setHint("Пароль сети");
        in.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        int pad = (int) dp(14);
        FrameLayout box = new FrameLayout(a);
        box.setPadding(pad, pad / 2, pad, 0);
        box.addView(in);
        new AlertDialog.Builder(a)
                .setTitle("Подключение к " + r.SSID)
                .setView(box)
                .setPositiveButton("Подключить", (d, w) -> connectWifi(r, in.getText().toString().trim()))
                .setNegativeButton("Отмена", null)
                .show();
        in.requestFocus();
    }

    private void connectWifi(ScanResult r, String password) {
        try {
            WifiManager wm = (WifiManager) getContext().getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            android.net.wifi.WifiConfiguration config = new android.net.wifi.WifiConfiguration();
            config.SSID = "\"" + r.SSID + "\"";
            String caps = r.capabilities == null ? "" : r.capabilities;
            if (caps.contains("WEP")) {
                config.wepKeys[0] = "\"" + password + "\"";
                config.wepTxKeyIndex = 0;
                config.allowedKeyManagement.set(android.net.wifi.WifiConfiguration.KeyMgmt.NONE);
                config.allowedAuthAlgorithms.set(android.net.wifi.WifiConfiguration.AuthAlgorithm.OPEN);
                config.allowedAuthAlgorithms.set(android.net.wifi.WifiConfiguration.AuthAlgorithm.SHARED);
            } else if (caps.contains("WPA") || caps.contains("PSK") || caps.contains("SAE")) {
                config.allowedKeyManagement.set(android.net.wifi.WifiConfiguration.KeyMgmt.WPA_PSK);
                config.preSharedKey = "\"" + password + "\"";
            } else {
                config.allowedKeyManagement.set(android.net.wifi.WifiConfiguration.KeyMgmt.NONE);
            }
            int netId = (Integer) WifiManager.class.getMethod("addNetwork", android.net.wifi.WifiConfiguration.class).invoke(wm, config);
            if (netId >= 0) {
                WifiManager.class.getMethod("enableNetwork", int.class, boolean.class).invoke(wm, netId, true);
                WifiManager.class.getMethod("reconnect").invoke(wm);
                Toast.makeText(getContext(), "Подключение к " + r.SSID + "…", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(getContext(), "Не удалось подключиться", Toast.LENGTH_SHORT).show();
            }
        } catch (Throwable e) {
            Toast.makeText(getContext(), "Не удалось подключиться", Toast.LENGTH_SHORT).show();
        }
    }

    private void activate() {
        if (step == 0) {
            Prefs.putStr(getContext(), "proj_pos", String.valueOf(sel));
            next();
        } else {
            Prefs.putStr(getContext(), "lang", LANGS[sel][0]);
            next();
        }
    }

    private void setPlace(Weather.Place p) {
        getContext().getSharedPreferences("weather", Context.MODE_PRIVATE).edit()
                .putString("lat", String.valueOf(p.lat))
                .putString("lon", String.valueOf(p.lon))
                .putString("city", p.name)
                .apply();
    }

    private void clearCity() {
        getContext().getSharedPreferences("weather", Context.MODE_PRIVATE).edit()
                .remove("lat").remove("lon").remove("city").apply();
    }

    private void closeKeyboard() {
        try {
            InputMethodManager imm = (InputMethodManager) getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
            imm.hideSoftInputFromWindow(searchBox.getWindowToken(), 0);
        } catch (Throwable ignored) { }
    }

    @Override
    public WindowInsets onApplyWindowInsets(WindowInsets insets) {
        if (android.os.Build.VERSION.SDK_INT >= 21) {
            imeBottom = insets.getSystemWindowInsetBottom();
        }
        return super.onApplyWindowInsets(insets);
    }

    private void updateStart(int visible) {
        int count = listCount();
        if (sel < start) start = sel;
        else if (sel >= start + visible) start = sel - visible + 1;
        if (start < 0) start = 0;
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (focusOnSearch) return false;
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
                    langSel = sel;
                    updateStart(6);
                }
                invalidate();
                return true;
            case KeyEvent.KEYCODE_DPAD_DOWN:
                if (step == 0) {
                    if (sel < 2) { sel += 2; applyPos(); }
                } else {
                    sel = Math.min(itemCount() - 1, sel + 1);
                    langSel = sel;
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

    private void drawWifi(Canvas canvas, float w, float h) {
        if (wifiLoading) {
            canvas.drawText(t(SCANNING), w / 2f, dp(260), subPaint);
            return;
        }
        if (wifiResults.isEmpty()) {
            canvas.drawText(t(NO_NETS), w / 2f, dp(230), subPaint);
        }
        drawRows(canvas, w, h, 6);
        drawActionPill(canvas, w, t(SKIP), sel == itemCount() - 1);
    }

    private void drawCity(Canvas canvas, float w, float h) {
        float rowH = dp(50);
        float rowW = dp(520);
        float left = (w - rowW) / 2f;
        float top0 = dp(160);

        // переключатель всегда виден
        RectF tr = new RectF(left, top0, left + rowW, top0 + rowH - dp(8));
        canvas.drawRoundRect(tr, dp(12), dp(12), sel == 0 && !focusOnSearch ? rowFocusPaint : rowPaint);
        Paint p = (sel == 0 && !focusOnSearch) ? textFocusPaint : textPaint;
        canvas.drawText(t(AUTO), left + dp(22), tr.centerY() - (p.ascent() + p.descent()) / 2f, p);
        drawToggle(canvas, left + rowW - dp(70), tr.centerY(), autoLoc);

        if (!autoLoc) {
            int count = cityResults.size();
            float resTop = dp(280);
            float bottom = getHeight();
            if (focusOnSearch && imeBottom > 0) bottom = getHeight() - imeBottom;
            float avail = bottom - resTop - dp(16);
            int visible = Math.max(1, (int) (avail / rowH));
            if (sel >= 1 && sel <= count) {
                if (sel - 1 < start) start = sel - 1;
                else if (sel - 1 >= start + visible) start = sel - visible + 1;
            }
            for (int i = start; i < count && i < start + visible; i++) {
                float top = resTop + (i - start) * rowH;
                int idx = i + 1;
                Weather.Place pl = cityResults.get(i);
                String label = pl.detail.isEmpty() ? pl.name : pl.name + " · " + pl.detail;
                drawRow(canvas, left, top, rowW, rowH - dp(8), label, sel == idx, false);
            }
        }
        if (!focusOnSearch) {
            drawActionPill(canvas, w, t(DONE), sel == itemCount() - 1);
        }
    }

    private void drawToggle(Canvas canvas, float cx, float cy, boolean on) {
        float trackW = dp(52);
        float trackH = dp(28);
        RectF track = new RectF(cx - trackW / 2f, cy - trackH / 2f, cx + trackW / 2f, cy + trackH / 2f);
        toggleTrack.setColor(on ? 0xFF30D158 : 0xFF8A8A8A);
        canvas.drawRoundRect(track, dp(14), dp(14), toggleTrack);
        float knobR = dp(12);
        float knobX = on ? track.right - knobR - dp(2) : track.left + knobR + dp(2);
        canvas.drawCircle(knobX, cy, knobR, toggleKnob);
    }

    private void drawActionPill(Canvas canvas, float w, String label, boolean focused) {
        float bw = dp(240);
        float bh = dp(56);
        float bx = (w - bw) / 2f;
        float by = getHeight() - dp(80);
        RectF r = new RectF(bx, by, bx + bw, by + bh);
        canvas.drawRoundRect(r, dp(28), dp(28), focused ? rowFocusPaint : rowPaint);
        Paint p = focused ? textFocusPaint : textPaint;
        p.setTextAlign(Paint.Align.CENTER);
        canvas.drawText(label, r.centerX(), r.centerY() - (p.ascent() + p.descent()) / 2f, p);
        p.setTextAlign(Paint.Align.LEFT);
    }

    private String labelFor(int i) {
        if (step == 1) return LANGS[i][1];
        return wifiResults.get(i).SSID;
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
        float total = 2 * dp(22);
        float startX = (w - total) / 2f;
        for (int i = 0; i < 2; i++) {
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
