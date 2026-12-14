package com.projectorlauncher;
import android.Manifest;
import android.content.ContentUris;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.widget.*;
import java.util.ArrayList;
public class WallpaperPickerActivity extends OverlayActivity {
    private LinearLayout list;
    private String permission(){return Build.VERSION.SDK_INT>=33?Manifest.permission.READ_MEDIA_IMAGES:Manifest.permission.READ_EXTERNAL_STORAGE;}
    @Override protected void onCreate(Bundle b){
        super.onCreate(b);
        ScrollView scroll=new ScrollView(this);scroll.setBackgroundColor(0xE6000000);
        list=new LinearLayout(this);list.setOrientation(1);list.setPadding(64,40,64,40);
        scroll.addView(list);setContentView(scroll);label("Выбор обоев");
        if(checkSelfPermission(permission())==PackageManager.PERMISSION_GRANTED)load();
        else requestPermissions(new String[]{permission()},9);
    }
    private void label(String s){TextView t=new TextView(this);t.setText(s);t.setTextColor(-1);t.setTextSize(20);t.setPadding(12,16,12,16);list.addView(t);}
    @Override public void onRequestPermissionsResult(int r,String[] p,int[] g){
        super.onRequestPermissionsResult(r,p,g);
        if(r==9 && g.length>0 && g[0]==PackageManager.PERMISSION_GRANTED)load();
        else label("Для выбора обоев разрешите доступ к изображениям в настройках приложения.");
    }
    private void load(){
        new Thread(()->{
            ArrayList<Long> ids=new ArrayList<>();ArrayList<String> names=new ArrayList<>();
            try(Cursor c=getContentResolver().query(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                new String[]{"_id","_display_name"},null,null,"date_added DESC")){
                if(c!=null)while(c.moveToNext() && ids.size()<200){ids.add(c.getLong(0));names.add(c.getString(1));}
            }catch(RuntimeException ignored){}
            runOnUiThread(()->{
                if(isFinishing()||isDestroyed())return;
                if(ids.isEmpty())label("Изображения не найдены. Скопируйте картинки в папку Pictures или выберите их через файловый менеджер.");
                for(int i=0;i<ids.size();i++){
                    final long id=ids.get(i);Button b=new Button(this);b.setAllCaps(false);b.setText(names.get(i));list.addView(b);
                    if(i==0)b.requestFocus();
                    b.setOnClickListener(v->{b.setEnabled(false);new Thread(()->{
                        boolean ok=Wallpaper.importPhoto(this,ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,id));
                        runOnUiThread(()->{if(isDestroyed())return;if(ok)finish();else{b.setEnabled(true);Toast.makeText(this,"Не удалось прочитать изображение",0).show();}});
                    },"wallpaper-import").start();});
                }
            });
        },"wallpaper-list").start();
    }
}
