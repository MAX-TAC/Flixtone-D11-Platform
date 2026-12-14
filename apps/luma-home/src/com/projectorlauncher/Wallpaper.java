package com.projectorlauncher;

import android.content.*;
import android.graphics.*;
import android.provider.Settings;
import android.util.DisplayMetrics;
import java.io.*;
import java.net.*;
import java.util.*;
import org.json.*;

final class Wallpaper {
    static final String[] TAGS={"nature","mountains","space","architecture","minimalism","abstract","night city"};
    static final String[] LABELS={"Природа","Горы","Космос","Архитектура","Минимализм","Абстракция","Ночной город"};
    private static final int LIMIT=24*1024*1024;
    private static long retryAfter;
    static File folder(Context c) {
        File f=new File(c.getFilesDir(),"backgrounds"); f.mkdirs(); return f;
    }
    static Bitmap load(Context c) {
        String mode=Prefs.getStr(c,"wallpaper","image");
        String name="custom".equals(mode)?"custom.jpg":"online".equals(mode)?Prefs.getStr(c,"local",""):"";
        if(!name.isEmpty()) {
            Bitmap b=decode(c,new File(folder(c),name));
            if(b!=null) return b;
        }
        return decode(c,null);
    }
    private static Bitmap decode(Context c,File f) {
        try {
            BitmapFactory.Options o=new BitmapFactory.Options();
            o.inJustDecodeBounds=true;
            try(InputStream s=f==null?c.getAssets().open("wallpaper.jpg"):new FileInputStream(f)) {
                BitmapFactory.decodeStream(s,null,o);
            }
            int w=o.outWidth, h=o.outHeight;
            if(w<=0 || h<=0 || w>30000 || h>30000) return null;
            DisplayMetrics m=c.getResources().getDisplayMetrics();
            int tw=Math.min(3840,m.widthPixels),th=Math.min(2160,m.heightPixels);
            int sample=1;
            while((w/(sample*2)>=tw && h/(sample*2)>=th) ||
                ((long)w*h/sample/sample>Math.max(3000000L,(long)tw*th*3/2))) sample*=2;
            o.inSampleSize=sample; o.inJustDecodeBounds=false;
            try(InputStream s=f==null?c.getAssets().open("wallpaper.jpg"):new FileInputStream(f)) {
                return BitmapFactory.decodeStream(s,null,o);
            }
        } catch(Exception | OutOfMemoryError e) { return null; }
    }
    static Rect crop(Bitmap b,int w,int h) {
        int bw=b.getWidth(),bh=b.getHeight();
        float k=Math.max((float)w/bw,(float)h/bh);
        int l=Math.max(0,(bw-Math.round(w/k))/2),t=Math.max(0,(bh-Math.round(h/k))/2);
        return new Rect(l,t,bw-l,bh-t);
    }
    static boolean bright(Bitmap b,Rect crop,float x,float y,float width,float height) {
        long sum=0;
        for(int i=0;i<32;i++) for(int j=0;j<12;j++) {
            int p=b.getPixel(crop.left+(int)((x+width*i/32)*crop.width()),
                crop.top+(int)((y+height*j/12)*crop.height()));
            sum+=299*Color.red(p)+587*Color.green(p)+114*Color.blue(p);
        }
        return sum>145000L*32*12;
    }
    private static void copy(InputStream input,OutputStream out,int max) throws IOException {
        byte[] buf=new byte[16384];
        int n,total=0;
        while((n=input.read(buf))!=-1) {
            total+=n;
            if(total>max) throw new IOException("Image too large");
            out.write(buf,0,n);
        }
    }
    static synchronized boolean importPhoto(Context c,android.net.Uri uri) {
        File tmp=new File(folder(c),"custom.part");
        try {
            try(InputStream in=c.getContentResolver().openInputStream(uri);
                    OutputStream out=new FileOutputStream(tmp)) {copy(in,out,LIMIT);}
            Bitmap test=decode(c,tmp);
            if(test==null) return false;
            test.recycle();
            if(!tmp.renameTo(new File(folder(c),"custom.jpg"))) return false;
            Prefs.putStr(c,"wallpaper","custom");
            return true;
        } catch(Exception e) {return false;} finally {tmp.delete();}
    }
    private static void download(String url,OutputStream out,int max) throws IOException {
        URL u=new URL(url);
        if(!"https".equals(u.getProtocol()) || !("wallhaven.cc".equals(u.getHost()) ||
                "w.wallhaven.cc".equals(u.getHost()))) throw new IOException("Invalid host");
        HttpURLConnection conn=(HttpURLConnection)u.openConnection();
        conn.setConnectTimeout(6000); conn.setReadTimeout(10000); conn.setInstanceFollowRedirects(false);
        try {
            if(conn.getResponseCode()!=200) throw new IOException("HTTP "+conn.getResponseCode());
            try(InputStream in=conn.getInputStream()){copy(in,out,max);}
        } finally {conn.disconnect();}
    }
    static synchronized boolean update(Context c) {
        SharedPreferences sp=Prefs.sp(c);
        if(!"online".equals(sp.getString("wallpaper",""))) return false;
        int boot=Settings.Global.getInt(c.getContentResolver(),"boot_count",-1);
        String tag=sp.getString("tag","nature");
        long now=System.currentTimeMillis();
        if(android.os.SystemClock.elapsedRealtime()<retryAfter) return false;
        if(!Logic.due(sp.getString("interval","boot"),sp.getLong("changed",0),now,sp.getInt("boot",-2),boot)
                && new File(folder(c),sp.getString("local","")).isFile()) return false;
        retryAfter=android.os.SystemClock.elapsedRealtime()+300000;
        File tmp=new File(folder(c),"online.part");
        try {
            ByteArrayOutputStream data=new ByteArrayOutputStream();
            download("https://wallhaven.cc/api/v1/search?categories=100&purity=100&ratios=16x9&atleast=3840x2160&sorting=random&q="+URLEncoder.encode(tag,"UTF-8"),data,1048576);
            JSONArray results=new JSONObject(data.toString("UTF-8")).getJSONArray("data");
            String path=null;
            for(int i=0;i<results.length();i++){
                JSONObject o=results.getJSONObject(i);
                if(!"sfw".equals(o.optString("purity")) || o.optInt("file_size")>LIMIT
                        || o.optInt("dimension_x")<3840 || o.optInt("dimension_y")<2160
                        || o.optString("path").equals(sp.getString("remote",""))) continue;
                path=o.getString("path"); break;
            }
            if(path==null) return false;
            try(OutputStream out=new FileOutputStream(tmp)){download(path,out,LIMIT);}
            Bitmap test=decode(c,tmp);
            if(test==null) return false;
            test.recycle();
            if(!"online".equals(sp.getString("wallpaper","")) || !tag.equals(sp.getString("tag","nature"))) return false;
            int slot=(sp.getInt("slot",0)+1)%5;
            String name="photo"+slot+".jpg";
            if(!tmp.renameTo(new File(folder(c),name))) return false;
            sp.edit().putString("local",name).putInt("slot",slot).putInt("boot",boot)
                .putLong("changed",now).putString("remote",path).apply();
            retryAfter=0;
            return true;
        } catch(Exception e) {return false;} finally {tmp.delete();}
    }
    static void reset(Context c) {
        retryAfter=0;
        Prefs.sp(c).edit().remove("changed").apply();
    }
}
