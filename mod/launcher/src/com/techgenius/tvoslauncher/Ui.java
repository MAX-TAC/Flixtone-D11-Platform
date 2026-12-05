package com.techgenius.tvoslauncher;

import android.app.Activity;
import android.content.Context;
import android.graphics.Point;
import android.os.Build;
import android.util.TypedValue;
import android.view.Display;
import android.view.WindowManager;
import android.widget.TextView;

/**
 * Resolution-independent sizing. The launcher is designed on a 960x540 grid (tvOS points / 2);
 * every size scales with the connected display's actual resolution, not its declared density,
 * so 720p, 1080p and 4K outputs (and any density setting) get the same proportions.
 */
public final class Ui {
    private Ui() { }

    /**
     * Background thread pool whose idle threads automatically exit after {@code keepAliveSec}
     * seconds and run at background priority so UI / RenderThread frames are never starved.
     */
    static java.util.concurrent.ExecutorService newIdlePool(
            int maxThreads, long keepAliveSec, final String namePrefix) {
        final java.util.concurrent.atomic.AtomicInteger seq = new java.util.concurrent.atomic.AtomicInteger(1);
        java.util.concurrent.ThreadPoolExecutor ex = new java.util.concurrent.ThreadPoolExecutor(
                Math.max(1, maxThreads),
                Math.max(1, maxThreads),
                Math.max(5L, keepAliveSec),
                java.util.concurrent.TimeUnit.SECONDS,
                new java.util.concurrent.LinkedBlockingQueue<Runnable>(),
                r -> {
                    Thread t = new Thread(() -> {
                        try {
                            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
                        } catch (Throwable ignored) { }
                        r.run();
                    }, namePrefix + "-" + seq.getAndIncrement());
                    t.setDaemon(true);
                    return t;
                });
        ex.allowCoreThreadTimeOut(true);
        return ex;
    }

    /** Display size in pixels for the window this context is shown on. */
    static Point screen(Context c) {
        Point p = new Point();
        WindowManager wm = (WindowManager) c.getSystemService(Context.WINDOW_SERVICE);
        Display d = Build.VERSION.SDK_INT >= 30 && c instanceof Activity ? ((Activity) c).getDisplay() : wm.getDefaultDisplay();
        if (d == null) d = wm.getDefaultDisplay();
        d.getRealSize(p);
        if (p.x < p.y) p.set(p.y, p.x);  // TVs are landscape; guard against a transient portrait report
        return p;
    }

    /** Pixels per design unit (1 unit = 1/960 of the screen width, capped by height for odd aspect ratios). */
    static float unit(Context c) {
        Point p = screen(c);
        return Math.min(p.x / 960f, p.y / 540f);
    }

    public static int px(Context c, float units) {
        return Math.round(units * unit(c));
    }

    private static final java.util.Map<String, android.graphics.Typeface> FONTS = new java.util.HashMap<>();

    /**
     * Inter (OFL, bundled): the closest open font to Apple's SF. "display" is Inter Display Bold for
     * large titles; "regular", "medium", "semibold" for UI and body text.
     */
    public static android.graphics.Typeface font(Context c, String weight) {
        android.graphics.Typeface t = FONTS.get(weight);
        if (t == null) {
            String file = weight.equals("clock") ? "Antonio-Light"
                    : weight.equals("clock_duo") ? "Bahnschrift"
                    : weight.equals("clock_rounded") ? "VarelaRound-Regular"
                    : weight.equals("display") ? "InterDisplay-Bold" : weight.equals("medium") ? "Inter-Medium"
                    : weight.equals("semibold") ? "Inter-SemiBold" : "Inter-Regular";
            try {
                t = android.graphics.Typeface.createFromAsset(c.getAssets(), "fonts/" + file + ".ttf");
            } catch (RuntimeException e) {
                try {
                    t = android.graphics.Typeface.createFromAsset(c.getAssets(), "fonts\\" + file + ".ttf");
                } catch (RuntimeException e2) {
                    t = android.graphics.Typeface.DEFAULT;
                }
            }
            FONTS.put(weight, t);
        }
        return t;
    }

    /**
     * Small, heavily blurred copy of an image (box blur, several passes). Used as the backdrop
     * that Liquid Glass surfaces sample; at this size it costs a few milliseconds.
     */


    /** Liquid Glass backdrop: blurred image with boosted saturation and a slight lift, baked in a single bitmap. */






    /** Text sized in design units so type scales with the display like everything else. */
    public static void textSize(TextView t, float units) {
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, units * unit(t.getContext()));
    }

    /**
     * Configures a dialog EditText for Android TV:
     * 1. Prevents the background window or dialog from shifting/panning when the keyboard opens.
     * 2. Closes the on-screen keyboard when the user clicks Done / OK / Enter on the keyboard,
     *    moving focus to the dialog's positive action button instead of requiring Back.
     */
    public static void setupDialogEditText(final android.widget.EditText in, final android.app.AlertDialog dlg) {
        if (in == null) return;
        Context ctx = in.getContext();
        if (ctx instanceof Activity) {
            android.view.Window aw = ((Activity) ctx).getWindow();
            if (aw != null) {
                aw.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING);
            }
        }
        if (dlg != null && dlg.getWindow() != null) {
            dlg.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING);
        }
        in.setSingleLine(true);
        in.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE
                | android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI);

        final Runnable closeImeAndFocusButton = () -> {
            try {
                android.view.inputmethod.InputMethodManager imm =
                        (android.view.inputmethod.InputMethodManager) in.getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
                if (imm != null) {
                    imm.hideSoftInputFromWindow(in.getWindowToken(), 0);
                    if (in.getApplicationWindowToken() != null) {
                        imm.hideSoftInputFromWindow(in.getApplicationWindowToken(), 0);
                    }
                }
            } catch (Throwable ignored) {
            }
            if (dlg != null) {
                android.widget.Button pos = dlg.getButton(android.content.DialogInterface.BUTTON_POSITIVE);
                if (pos != null && pos.getVisibility() == android.view.View.VISIBLE) {
                    pos.setFocusable(true);
                    pos.setFocusableInTouchMode(true);
                    pos.requestFocus();
                }
            }
        };

        in.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_DONE
                    || actionId == android.view.inputmethod.EditorInfo.IME_ACTION_GO
                    || actionId == android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
                    || actionId == android.view.inputmethod.EditorInfo.IME_ACTION_SEND
                    || actionId == android.view.inputmethod.EditorInfo.IME_ACTION_NEXT
                    || actionId == android.view.inputmethod.EditorInfo.IME_NULL
                    || (event != null && (event.getKeyCode() == android.view.KeyEvent.KEYCODE_ENTER
                        || event.getKeyCode() == android.view.KeyEvent.KEYCODE_NUMPAD_ENTER))) {
                closeImeAndFocusButton.run();
                return true;
            }
            return false;
        });

        in.setOnKeyListener((v, keyCode, event) -> {
            if (keyCode == android.view.KeyEvent.KEYCODE_ENTER
                    || keyCode == android.view.KeyEvent.KEYCODE_NUMPAD_ENTER) {
                if (event.getAction() == android.view.KeyEvent.ACTION_UP) {
                    closeImeAndFocusButton.run();
                }
                return true;
            }
            return false;
        });
    }
}
