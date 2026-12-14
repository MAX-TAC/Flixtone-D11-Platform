package com.projectorlauncher;

import android.graphics.*;

final class ClockFace {
    static final String[] NAMES={"Тонкий","Обычный","Средний","Жирный","Курсив","Точечный","Лёгкий","Сегментный"};
    private static final int[][] DIGITS={
        {14,17,17,17,17,17,14},{4,12,4,4,4,4,14},{14,17,1,2,4,8,31},
        {30,1,1,14,1,1,30},{2,6,10,18,31,2,2},{31,16,16,30,1,1,30},
        {14,16,16,30,17,17,14},{31,1,2,4,8,8,8},{14,17,17,14,17,17,14},
        {14,17,17,15,1,1,14},{0,4,4,0,4,4,0}
    };
    private static final int[] SEG={63,6,91,79,102,109,125,7,127,111};
    private static final float[][] LINES={{.4f,0,3.6f,0},{4,.4f,4,2.6f},{4,3.4f,4,5.6f},
        {.4f,6,3.6f,6},{0,3.4f,0,5.6f},{0,.4f,0,2.6f},{.4f,3,3.6f,3}};
    static Typeface font(int id) {
        switch(id) {
            case 0:return Typeface.create("sans-serif-thin",0);
            case 2:return Typeface.create("sans-serif-medium",0);
            case 3:return Typeface.DEFAULT_BOLD;
            case 4:return Typeface.create("sans-serif",Typeface.ITALIC);
            case 6:return Typeface.create("sans-serif-light",0);
            default:return Typeface.DEFAULT;
        }
    }
    static void draw(Canvas c,String s,float x,float y,float size,int style,Paint p) {
        p.setTextAlign(Paint.Align.CENTER);
        if(style!=5 && style!=7) {
            p.setTypeface(font(style)); p.setTextSize(size);
            c.drawText(s,x,y-(p.ascent()+p.descent())/2,p);
            return;
        }
        float step=size*.109f;
        float left=x-((s.length()-1)*6.5f-3+4)*step/2;
        float top=y-3*step;
        p.setStrokeWidth(.62f*step);
        p.setStrokeCap(Paint.Cap.ROUND);
        for(int i=0;i<s.length();i++) {
            int n=s.charAt(i)-'0';
            if(n<0 || n>9) {
                c.drawCircle(left+step*.5f,y-1.42f*step,step*.42f,p);
                c.drawCircle(left+step*.5f,y+1.42f*step,step*.42f,p);
                left+=step*3.5f;
                continue;
            }
            if(style==5) {
                for(int r=0;r<7;r++) for(int b=0;b<5;b++)
                    if((DIGITS[n][r] & (16>>b))!=0)
                        c.drawCircle(left+b*step,top+r*step,step*.394f,p);
            } else {
                for(int b=0;b<7;b++) if((SEG[n]&(1<<b))!=0) {
                    float[] l=LINES[b];
                    c.drawLine(left+step*l[0],top+step*l[1],left+step*l[2],top+step*l[3],p);
                }
            }
            left+=step*6.5f;
        }
    }
}
