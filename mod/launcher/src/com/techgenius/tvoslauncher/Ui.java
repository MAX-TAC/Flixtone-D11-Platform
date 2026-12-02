package com.techgenius.tvoslauncher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

final class Ui {
    static final int BG=0xff1a1a1a, CARD=0xff292929, FOCUS=0xff3d3d3d, ACCENT=0xff4285f4, SECONDARY=0xffb3b3b3;
    static final Handler MAIN=new Handler(Looper.getMainLooper());
    private static final ThreadPoolExecutor IO=new ThreadPoolExecutor(2,2,15,TimeUnit.SECONDS,new LinkedBlockingQueue<>(),r->{Thread t=new Thread(r,"launcher-io"); t.setDaemon(true); return t;});
    static { IO.allowCoreThreadTimeOut(true); }
    static void work(Runnable r) { IO.execute(r); }
    static int dp(Context c,float d) { return Math.round(d*c.getResources().getDisplayMetrics().density); }
    static void fullscreen(Activity a) { a.getWindow().getDecorView().setSystemUiVisibility(5894); }
    static LinearLayout column(Context c) { LinearLayout l=new LinearLayout(c); l.setOrientation(LinearLayout.VERTICAL); return l; }
    static LinearLayout row(Context c) { LinearLayout l=new LinearLayout(c); l.setGravity(Gravity.CENTER_VERTICAL); return l; }
    static TextView text(Context c,String s,float size) { TextView v=new TextView(c); v.setText(s); v.setTextColor(Color.WHITE); v.setTextSize(size); return v; }
    static void pad(View v,int n) { int d=dp(v.getContext(),n); v.setPadding(d,d,d,d); }
    static GradientDrawable shape(Context c,int color,int stroke) { GradientDrawable d=new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(c,10)); if(stroke!=0)d.setStroke(dp(c,2),stroke); return d; }
    static void focusable(View v) {
        focusable(v,CARD);
    }
    static void focusable(View v,int background) {
        v.setId(View.generateViewId()); v.setFocusable(true); v.setFocusableInTouchMode(true);
        StateListDrawable bg=new StateListDrawable();
        bg.addState(new int[]{android.R.attr.state_focused},shape(v.getContext(),FOCUS,Color.WHITE));
        bg.addState(new int[]{android.R.attr.state_selected},shape(v.getContext(),0xff24344e,ACCENT));
        bg.addState(new int[]{},shape(v.getContext(),background,0)); v.setBackground(bg);
    }
    static Button button(Context c,String s,Runnable action) { Button b=new Button(c); b.setText(s); b.setTextSize(17); b.setTextColor(Color.WHITE); b.setAllCaps(false); b.setMinHeight(dp(c,46)); pad(b,10); focusable(b); b.setOnClickListener(v->action.run()); return b; }
    static void add(LinearLayout parent,View child) { LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2); p.bottomMargin=dp(parent.getContext(),8); parent.addView(child,p); }
    static LinearLayout page(Activity a,String title) {
        LinearLayout outer=column(a); pad(outer,24); outer.setBackgroundColor(BG);
        TextView heading=text(a,title,28); add(outer,heading);
        ScrollView scroll=new ScrollView(a); scroll.setFillViewport(false); LinearLayout content=column(a);
        scroll.addView(content); outer.addView(scroll,new LinearLayout.LayoutParams(-1,0,1)); a.setContentView(outer); return content;
    }
    static void message(Context c,String s) { Toast.makeText(c,s,Toast.LENGTH_LONG).show(); }
    static boolean start(Context c,Intent i) { try { c.startActivity(i); return true; } catch(RuntimeException e) { message(c,I18n.t(c,"Экран недоступен","Screen unavailable")); return false; } }
    interface TextResult { void accept(String text); }
    static void input(Activity a,String title,String initial,boolean password,TextResult result) {
        EditText e=new EditText(a); e.setSingleLine(true); e.setText(initial); e.setInputType(password?129:1); pad(e,16);
        AlertDialog d=new AlertDialog.Builder(a).setTitle(title).setView(e).setNegativeButton(android.R.string.cancel,null).setPositiveButton(android.R.string.ok,null).create();
        d.setOnShowListener(v->{ d.getButton(-1).setOnClickListener(w->{String s=e.getText().toString(); if(!password)s=s.trim(); result.accept(s); d.dismiss();}); e.requestFocus(); }); d.show();
    }
    static void section(LinearLayout p,String text) { TextView h=text(p.getContext(),text,20); h.setTextColor(ACCENT); pad(h,8); add(p,h); }
}
