package com.projectorlauncher;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.view.KeyEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Диспетчер приложений в стиле tvOS: карусель карточек, круглая корзина справа. */
public class RecentsView extends View {

    static final class RecentApp {
        final String label;
        final String pkg;
        final Drawable banner;
        final Intent launch;

        RecentApp(String label, String pkg, Drawable banner, Intent launch) {
            this.label = label;
            this.pkg = pkg;
            this.banner = banner;
            this.launch = launch;
        }
    }

    private final Paint dimPaint = new Paint();
    private final Paint hintPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint cardPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint cardBorderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint memPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint trashFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint trashX = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint focusRing = new Paint(Paint.ANTI_ALIAS_FLAG);

    private List<RecentApp> recents = new ArrayList<>();
    private int selected = 0;
    private float selAnim = 0f;
    private ValueAnimator selAnimator;
    private int closingIdx = -1;
    private float closeAnim = 0f;
    private ValueAnimator closeAnimator;
    private long totalMem = 1;
    private long availMem = 0;
    private String memText = "";
    private final boolean canStop;

    public RecentsView(Context c) {
        super(c);
        canStop = c.checkSelfPermission("android.permission.FORCE_STOP_PACKAGES")==PackageManager.PERMISSION_GRANTED;
        setBackgroundColor(Color.TRANSPARENT);
        setFocusable(true);
        setFocusableInTouchMode(true);

        dimPaint.setColor(Color.parseColor("#BF000000"));

        hintPaint.setColor(Color.parseColor("#CCCCCC"));
        hintPaint.setTextSize(dp(15));
        hintPaint.setTextAlign(Paint.Align.CENTER);

        memPaint.setColor(Color.parseColor("#DDDDDD"));
        memPaint.setTextSize(dp(13));
        memPaint.setTextAlign(Paint.Align.RIGHT);

        cardPaint.setColor(0xFF292929);
        cardBorderPaint.setStyle(Paint.Style.STROKE);
        cardBorderPaint.setStrokeWidth(dp(4));
        cardBorderPaint.setColor(Color.parseColor("#80C4FF"));

        trashFill.setStyle(Paint.Style.FILL);
        trashFill.setColor(Color.parseColor("#8E8E93"));
        trashX.setStyle(Paint.Style.STROKE);
        trashX.setStrokeWidth(dp(3.4f));
        trashX.setStrokeCap(Paint.Cap.ROUND);
        trashX.setColor(Color.parseColor("#4A4A4A"));
        focusRing.setStyle(Paint.Style.STROKE);
        focusRing.setStrokeWidth(dp(4));
        focusRing.setColor(Color.parseColor("#80C4FF"));
    }

    private float dp(float v) {
        return v * getResources().getDisplayMetrics().density;
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        requestFocus();

        loadAsync();
    }

    private void loadAsync() {
        final Context c = getContext();
        new Thread(new Runnable() {
            @Override public void run() {
                final List<RecentApp> list = loadRecents(c);
                post(new Runnable() {
                    @Override public void run() {
                        recents = list;
                        selected = 0;
                        selAnim = 0;
                        invalidate();
                    }
                });
            }
        }, "recents").start();

        ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
        ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
        try { am.getMemoryInfo(mi); } catch (Throwable ignored) { }
        totalMem = mi.totalMem;
        availMem = mi.availMem;
        memText = "Использовано " + gb(Math.max(0, totalMem - availMem)) + " ГБ из " + gb(totalMem) + " ГБ";
    }

    static List<RecentApp> loadRecents(Context c) {
        List<RecentApp> out = new ArrayList<>();
        PackageManager pm = c.getPackageManager();
        Set<String> seen = new HashSet<>();

        List<String> packages = new ArrayList<>();
        Set<String> skip = new HashSet<>();
        skip.add(c.getPackageName());
        skip.add("com.android.systemui");
        try {
            android.view.inputmethod.InputMethodManager imm =
                    (android.view.inputmethod.InputMethodManager) c.getSystemService(Context.INPUT_METHOD_SERVICE);
            for (android.view.inputmethod.InputMethodInfo imi : imm.getInputMethodList()) {
                skip.add(imi.getPackageName());
            }
        } catch (Throwable ignored) {
        }
        // задачи, которые открывал пользователь
        try {
            ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
            List<ActivityManager.RunningTaskInfo> tasks = am.getRunningTasks(60);
            if (tasks != null) {
                for (ActivityManager.RunningTaskInfo t : tasks) {
                    String p = null;
                    if (t.baseActivity != null) p = t.baseActivity.getPackageName();
                    else if (t.topActivity != null) p = t.topActivity.getPackageName();
                    if (p != null && !skip.contains(p) && !packages.contains(p)) {
                        packages.add(p);
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        // Without task access, show the recent foreground history of this service session.
        if (c.checkSelfPermission("android.permission.REAL_GET_TASKS")!=PackageManager.PERMISSION_GRANTED) {
            packages.clear();
            for(String p : PowerService.recentHistory()) if(!skip.contains(p)) packages.add(p);
        }

        for (String pkg : packages) {
            if (pkg.equals(c.getPackageName()) || seen.contains(pkg)) continue;
            try {
                Intent li=Apps.launch(pm,pkg);
                if(li==null) continue;
                ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
                String label = pm.getApplicationLabel(ai).toString();
                android.content.pm.ResolveInfo activity=pm.resolveActivity(li,0);
                Drawable banner=activity==null||activity.activityInfo==null?null:activity.activityInfo.loadBanner(pm);
                if(banner==null)banner=pm.getApplicationBanner(pkg);
                if(banner==null)banner=pm.getApplicationIcon(pkg);
                li.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                out.add(new RecentApp(label, pkg, banner, li));
                seen.add(pkg);
            } catch (Throwable ignored) {
            }
            if (out.size() >= 10) break;
        }
        return out;
    }

    private static boolean forceStop(Context c, String pkg) {
        ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
        try {
            java.lang.reflect.Method m = ActivityManager.class.getMethod("forceStopPackage", String.class);
            m.invoke(am, pkg);
            return true;
        } catch (Exception e) { return false; }
    }

    private int itemCount() {
        return recents.size() + (canStop ? 1 : 0);
    }

    private void finishNoAnim() {
        final Activity a = (Activity) getContext();
        animate().alpha(0f).setDuration(170).withEndAction(new Runnable() {
            @Override public void run() { a.finish(); }
        }).start();
    }

    // ---------- управление ----------

    private void animateSel() {
        if (selAnimator != null) selAnimator.cancel();
        selAnimator = ValueAnimator.ofFloat(selAnim, selected);
        selAnimator.setDuration(200);
        selAnimator.setInterpolator(new DecelerateInterpolator());
        selAnimator.addUpdateListener(a -> {
            selAnim = (Float) a.getAnimatedValue();
            postInvalidateOnAnimation();
        });
        selAnimator.start();
    }

    private void moveSelected(int dir) {
        if (closingIdx >= 0) return;
        int n = itemCount();
        if (n == 0) return;
        int next = Math.max(0, Math.min(n - 1, selected + dir));
        if (next == selected) return;
        selected = next;
        animateSel();
    }

    private void closeAll() {
        int n = 0;
        for (RecentApp a : recents) if(forceStop(getContext(), a.pkg)) n++;
        if(n==recents.size())recents.clear();
        Toast.makeText(getContext(), "Закрыто приложений: " + n, Toast.LENGTH_SHORT).show();
        finishNoAnim();
    }

    private void openSelected() {
        if (recents.isEmpty() || closingIdx >= 0) return;
        if (canStop && selected >= recents.size()) { // корзина
            closeAll();
            return;
        }
        if (selected < 0 || selected>=recents.size()) return;
        try {
            getContext().startActivity(recents.get(selected).launch);
        } catch (Throwable ignored) {
        }
        finishNoAnim();
    }

    private void closeSelected() {
        if (closingIdx >= 0) return;
        if (!canStop || selected < 0 || selected >= recents.size()) return;
        closingIdx = selected;
        closeAnim = 0f;
        if (closeAnimator != null) closeAnimator.cancel();
        closeAnimator = ValueAnimator.ofFloat(0f, 1f);
        closeAnimator.setDuration(430);
        closeAnimator.setInterpolator(new DecelerateInterpolator());
        closeAnimator.addUpdateListener(a -> {
            closeAnim = (Float) a.getAnimatedValue();
            postInvalidateOnAnimation();
        });
        closeAnimator.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator a) { finishClose(); }
        });
        closeAnimator.start();
    }

    private void finishClose() {
        if (closingIdx >= 0 && closingIdx < recents.size()) {
            if (forceStop(getContext(), recents.get(closingIdx).pkg)) recents.remove(closingIdx);
            else Toast.makeText(getContext(), "Нет доступа к остановке приложения", Toast.LENGTH_SHORT).show();
        }
        closingIdx = -1;
        if (recents.isEmpty()) {
            finishNoAnim();
            return;
        }
        if (selected > recents.size() - 1) selected = Math.max(0, recents.size() - 1);
        selAnim = selected;
        invalidate();
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        switch (keyCode) {
            case KeyEvent.KEYCODE_DPAD_LEFT: moveSelected(-1); return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT: moveSelected(1); return true;
            case KeyEvent.KEYCODE_DPAD_UP: closeSelected(); return true;
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
                openSelected();
                return true;
            case KeyEvent.KEYCODE_BACK:
                finishNoAnim();
                return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    // ---------- отрисовка ----------

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) return;

        canvas.drawRect(0, 0, w, h, dimPaint);

        if (!memText.isEmpty()) {
            canvas.drawText(memText, w - dp(28), dp(34), memPaint);
            float start=w-dp(208);
            canvas.drawRoundRect(start,dp(43),w-dp(28),dp(47),dp(2),dp(2),cardPaint);
            memPaint.setColor(0xFF80C4FF);
            canvas.drawRoundRect(start,dp(43),start+dp(180)*(1f-(float)availMem/Math.max(1,totalMem)),dp(47),dp(2),dp(2),memPaint);
            memPaint.setColor(0xFFDDDDDD);
        }

        if (recents.isEmpty() && closingIdx < 0) {
            hintPaint.setTextSize(dp(18));
            canvas.drawText("Нет недавних приложений", w / 2f, h / 2f, hintPaint);
            hintPaint.setTextSize(dp(15));
        } else {
            drawCards(canvas, w, h);
            if (closingIdx >= 0) drawClosingCard(canvas, w, h);
        }

        if(!recents.isEmpty())canvas.drawText(!canStop?"Недавние приложения     ·     OK  Открыть":selected==recents.size()?"OK — закрыть все приложения":"▲  Закрыть приложение     ·     OK  Открыть",w/2f,h-dp(34),hintPaint);
    }

    private String gb(long bytes) {
        return String.format(Locale.US, "%.1f", bytes / 1024f / 1024f / 1024f).replace('.', ',');
    }

    private void drawCards(Canvas canvas, float w, float h) {
        int n = itemCount();
        float cardW = dp(250);
        float cardH = cardW * 9f / 16f;
        float gap = dp(22);
        float cy = h * 0.47f;

        for (int i = 0; i < n; i++) {
            if (i == closingIdx) continue;
            float off = i - selAnim;
            if (Math.abs(off)>1.65f) continue;
            boolean sel = Math.abs(off) < 0.5f;
            float scale = sel ? 1.10f : Math.max(0.90f, 1f - Math.abs(off) * 0.07f);
            float cw = cardW * scale;
            float ch = cardH * scale;
            float cx = w / 2f + off * (cardW + gap);
            float left = cx - cw / 2f;
            float top = cy - ch / 2f;
            if (canStop && i == n - 1) {
                drawTrash(canvas, left, top, cw, ch, sel);
            } else {
                drawCard(canvas, recents.get(i), left, top, cw, ch, sel);
            }
        }
    }

    private void drawCardShadow(Canvas canvas, RectF r, float radius) {
        for (int i = 3; i >= 0; i--) {
            float d = dp(2f + i * 2.5f);
            int a = 0x20 - i * 0x06;
            shadowPaint.setColor(a << 24);
            canvas.drawRoundRect(new RectF(r.left - d, r.top - d + dp(2), r.right + d, r.bottom + d + dp(2)),
                    radius + d, radius + d, shadowPaint);
        }
    }

    private void drawCard(Canvas canvas, RecentApp app, float left, float top, float cw, float ch, boolean sel) {
        RectF r = new RectF(left, top, left + cw, top + ch);
        drawCardShadow(canvas, r, dp(16));
        canvas.drawRoundRect(r, dp(16), dp(16), cardPaint);
        if (app.banner != null) {
            int half=(int)(ch*.23f), cx=(int)r.centerX(), cy=(int)(r.centerY()-ch*.09f);
            int iw=app.banner.getIntrinsicWidth(),ih=app.banner.getIntrinsicHeight();
            float ratio=iw>0 && ih>0?(float)iw/ih:1;
            int hw=(int)Math.min(cw*.39f,half*ratio);
            app.banner.setBounds(cx-hw,cy-half,cx+hw,cy+half);
            app.banner.draw(canvas);
        }
        String label=app.label;
        if (hintPaint.measureText(label)>cw-dp(18))
            label=label.substring(0,hintPaint.breakText(label,true,cw-dp(36),null))+"…";
        canvas.drawText(label,r.centerX(),r.bottom-ch*.13f,hintPaint);
        if (sel) {
            canvas.drawRoundRect(new RectF(r.left + dp(2), r.top + dp(2), r.right - dp(2), r.bottom - dp(2)),
                    dp(15), dp(15), cardBorderPaint);
        }
    }

    private void drawTrash(Canvas canvas, float left, float top, float cw, float ch, boolean sel) {
        float cx = left + cw / 2f, cy = top + ch / 2f;
        float base = Math.min(cw, ch) * 0.32f;
        float r = sel ? base * 1.06f : base;
        drawCardShadow(canvas, new RectF(cx - r, cy - r, cx + r, cy + r), r);
        canvas.drawCircle(cx, cy, r, trashFill);
        float x = r * 0.34f;
        trashX.setStrokeWidth(dp(3.4f));
        canvas.drawLine(cx - x, cy - x, cx + x, cy + x, trashX);
        canvas.drawLine(cx - x, cy + x, cx + x, cy - x, trashX);
        if (sel) {
            canvas.drawCircle(cx, cy, r + dp(4), focusRing);
        }
    }

    private void drawClosingCard(Canvas canvas, float w, float h) {
        if (closingIdx < 0 || closingIdx >= recents.size()) return;
        RecentApp app = recents.get(closingIdx);
        float cardW = dp(250);
        float cardH = cardW * 9f / 16f;
        float gap = dp(22);
        float cy = h * 0.47f - closeAnim * dp(120);
        float scale = 1.10f * (1f - 0.45f * closeAnim);
        float cw = cardW * scale;
        float ch = cardH * scale;
        float cx = w / 2f + (closingIdx - selected) * (cardW + gap);
        float left = cx - cw / 2f;
        float top = cy - ch / 2f;
        int stack=canvas.saveLayerAlpha(left-dp(12),top-dp(12),left+cw+dp(12),top+ch+dp(12),(int)(255*(1-closeAnim)));
        drawCard(canvas,app,left,top,cw,ch,true);
        canvas.restoreToCount(stack);
    }
}
