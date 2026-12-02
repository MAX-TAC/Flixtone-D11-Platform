package com.techgenius.tvoslauncher;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.widget.ImageView;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.Arrays;

/** Static images; sampled to the actual display. No renderer, polling, video or persistent 4K bitmap. */
final class WallpaperManager2 {
    static final int PICK=301;
    static String[] builtins(Context c) {try {String[] names=c.getAssets().list("wallpapers");Arrays.sort(names);return names;}catch(Exception e){return new String[0];}}
    static void pick(Activity a) {try {a.startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE),PICK);}catch(RuntimeException e){Ui.message(a,I18n.t(a,"Установите файловый менеджер для выбора изображения","Install a file manager to choose an image"));}}
    static void importImage(Activity a,Uri uri,Runnable done) {
        Context c=a.getApplicationContext();Ui.work(()->{
            File tmp=new File(c.getFilesDir(),"wallpaper.tmp");
            try {
                try(InputStream in=c.getContentResolver().openInputStream(uri);FileOutputStream out=new FileOutputStream(tmp)){if(in==null)throw new java.io.IOException();byte[] b=new byte[16384];int n,total=0;while((n=in.read(b))!=-1){total+=n;if(total>32*1024*1024)throw new java.io.IOException("Image too large");out.write(b,0,n);}}
                BitmapFactory.Options opts=new BitmapFactory.Options();opts.inJustDecodeBounds=true;BitmapFactory.decodeFile(tmp.getPath(),opts);if(opts.outWidth<1||opts.outHeight<1)throw new java.io.IOException("Not an image");
                File dest=new File(c.getFilesDir(),"wallpaper");if(!tmp.renameTo(dest))throw new java.io.IOException("Cannot save wallpaper");
                Model.prefs(c).edit().putString("wallpaper","custom").apply();Ui.MAIN.post(()->{if(!a.isDestroyed())done.run();});
            } catch(Exception e){tmp.delete();Ui.MAIN.post(()->Ui.message(c,I18n.t(c,"Не удалось прочитать изображение (максимум 32 МБ)","Cannot read image (maximum 32 MB)")));}
        });
    }
    private static InputStream open(Context c,String id) throws Exception {return "custom".equals(id)?new FileInputStream(new File(c.getFilesDir(),"wallpaper")):c.getAssets().open("wallpapers/"+id);}
    static void load(Activity a,ImageView view) {
        String[] names=builtins(a);String id=Model.prefs(a).getString("wallpaper",names.length>0?names[0]:"");if(id.isEmpty())return;
        int w=a.getResources().getDisplayMetrics().widthPixels,h=a.getResources().getDisplayMetrics().heightPixels;
        Ui.work(()->{Bitmap image=null;try{
            BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;try(InputStream in=open(a,id)){BitmapFactory.decodeStream(in,null,o);}o.inSampleSize=1;
            while(o.outWidth/(o.inSampleSize*2)>=w&&o.outHeight/(o.inSampleSize*2)>=h)o.inSampleSize*=2;
            // Bound decode memory even on malformed or unusually large custom images.
            while((long)Math.max(1,o.outWidth/o.inSampleSize)*Math.max(1,o.outHeight/o.inSampleSize)>4_194_304L)o.inSampleSize*=2;
            o.inJustDecodeBounds=false;o.inPreferredConfig=Bitmap.Config.RGB_565;try(InputStream in=open(a,id)){image=BitmapFactory.decodeStream(in,null,o);}
        }catch(Exception|OutOfMemoryError e){android.util.Log.w("FlixToneHome","Wallpaper unavailable");}
        Bitmap result=image;Ui.MAIN.post(()->{if(!a.isDestroyed()&&view.isAttachedToWindow())view.setImageBitmap(result);else if(result!=null)result.recycle();});});
    }
}
