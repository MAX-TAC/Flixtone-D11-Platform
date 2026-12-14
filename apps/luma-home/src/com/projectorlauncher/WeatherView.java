package com.projectorlauncher;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.KeyEvent;
import android.view.View;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Экран погоды: оконная панель справа в стиле меню настроек. */
public class WeatherView extends View {

    private Weather.Data data;
    private boolean finished;

    private final Paint bgPaint = new Paint();
    private final Paint panelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rowBgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint titlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint cityPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint curPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint curDescPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rowRightPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hintPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public WeatherView(Context c) {
        super(c);
        setFocusable(true);
        setFocusableInTouchMode(true);

        bgPaint.setColor(Color.parseColor("#BF000000"));
        panelPaint.setColor(Color.parseColor("#F5292929"));
        rowBgPaint.setColor(Color.parseColor("#FF454545"));

        titlePaint.setColor(Color.WHITE);
        titlePaint.setTextSize(dp(20));
        titlePaint.setTypeface(Typeface.DEFAULT_BOLD);
        titlePaint.setTextAlign(Paint.Align.CENTER);

        cityPaint.setColor(Color.parseColor("#C9CED6"));
        cityPaint.setTextSize(dp(15));
        cityPaint.setTextAlign(Paint.Align.CENTER);

        curPaint.setColor(Color.WHITE);
        curPaint.setTextSize(dp(56));
        curPaint.setTypeface(Typeface.create("sans-serif-thin", Typeface.NORMAL));
        curPaint.setTextAlign(Paint.Align.CENTER);

        curDescPaint.setColor(Color.parseColor("#C9CED6"));
        curDescPaint.setTextSize(dp(17));
        curDescPaint.setTextAlign(Paint.Align.CENTER);

        rowPaint.setColor(Color.parseColor("#EEF1F4"));
        rowPaint.setTextSize(dp(15));

        rowRightPaint.setColor(Color.parseColor("#C9CED6"));
        rowRightPaint.setTextSize(dp(15));
        rowRightPaint.setTextAlign(Paint.Align.RIGHT);

        linePaint.setColor(Color.parseColor("#33FFFFFF"));
        linePaint.setStrokeWidth(dp(1.5f));

        hintPaint.setColor(Color.parseColor("#99FFFFFF"));
        hintPaint.setTextSize(dp(14));
        hintPaint.setTextAlign(Paint.Align.LEFT);
    }

    private float dp(float v) {
        return v * getResources().getDisplayMetrics().density;
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        requestFocus();
        Weather.Data cached = Weather.cached(getContext());
        if (cached != null) {
            data = cached;
            invalidate();
        }
        final Context c = getContext();
        new Thread(new Runnable() {
            @Override public void run() {
                final Weather.Data d = Weather.fetch(c);
                post(new Runnable() {
                    @Override public void run() {
                        finished = true;
                        invalidate();
                        if (d != null) {
                            data = d;
                            invalidate();
                        }
                    }
                });
            }
        }, "weather").start();
    }

    private static String dayLabel(String iso) {
        try {
            Date d = new SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(iso);
            return new SimpleDateFormat("EEE, d MMM", new Locale("ru")).format(d);
        } catch (Exception e) {
            return iso;
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) return;

        canvas.drawRect(0, 0, w, h, bgPaint);

        float panelW = Math.min(dp(470), w * 0.52f);
        float left = w - panelW - dp(24);
        float top = dp(20);
        float bottom = h - dp(20);
        float right = left + panelW;
        RectF panel = new RectF(left, top, right, bottom);
        canvas.drawRoundRect(panel, dp(24), dp(24), panelPaint);

        float cx = left + panelW / 2f;
        canvas.drawText("Погода", cx, top + dp(40), titlePaint);

        if (data == null) {
            canvas.drawText(getContext().getSharedPreferences("weather",0).getBoolean("disabled",false)?"Погода отключена в настройках":finished ? "Нет данных о погоде" : "Загрузка…", cx, top + dp(120), curDescPaint);
            canvas.drawText("НАЗАД — закрыть", dp(40), h - dp(28), hintPaint);
            return;
        }

        canvas.drawText(data.city, cx, top + dp(68), cityPaint);
        canvas.drawText(Weather.tempStr(data.temp), cx, top + dp(134), curPaint);
        canvas.drawText(Weather.describe(data.code), cx, top + dp(158), curDescPaint);

        float lineY = top + dp(176);
        canvas.drawLine(left + dp(18), lineY, right - dp(18), lineY, linePaint);

        float y = top + dp(186);
        float rowH = dp(38);
        float gap = dp(5);
        int shown = 0;
        for (Weather.Day day : data.days) {
            if (y + rowH > bottom - dp(10)) break;
            RectF rr = new RectF(left + dp(14), y, right - dp(14), y + rowH);
            canvas.drawRoundRect(rr, dp(10), dp(10), rowBgPaint);
            Paint.FontMetrics fm = rowPaint.getFontMetrics();
            float ty = rr.centerY() - (fm.ascent + fm.descent) / 2f;
            canvas.drawText(dayLabel(day.label), left + dp(30), ty, rowPaint);
            String r = Weather.tempStr(day.tmin) + " … " + Weather.tempStr(day.tmax)
                    + "   " + Weather.describe(day.code);
            canvas.drawText(r, right - dp(30), ty, rowRightPaint);
            y += rowH + gap;
            shown++;
        }

        canvas.drawText("НАЗАД — закрыть", dp(40), h - dp(28), hintPaint);
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            ((Activity) getContext()).finish();
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }
}
