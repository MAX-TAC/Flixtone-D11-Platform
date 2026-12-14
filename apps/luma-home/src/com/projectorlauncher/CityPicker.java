package com.projectorlauncher;

import android.app.*;
import android.content.*;
import android.widget.*;
import java.util.List;

final class CityPicker {
    interface Selection { void accept(Weather.Place place); }
    static void save(Context c,Weather.Place place) {
        SharedPreferences.Editor ed=c.getSharedPreferences("weather",0).edit().remove("data").remove("lat").remove("lon").remove("city").putBoolean("disabled",false)
            .putLong("generation",System.currentTimeMillis());
        if(place!=null) ed.putString("city",place.name).putString("lat",""+place.lat).putString("lon",""+place.lon);
        ed.apply();
    }
    static void show(Activity a, Selection onPick){
        EditText box=new EditText(a);
        box.setSingleLine();
        new AlertDialog.Builder(a).setTitle("Название города").setView(box)
            .setNegativeButton("Отмена",null).setPositiveButton("Найти",(dialog,id)->{
                String q=box.getText().toString().trim();
                if(q.isEmpty())return;
                Toast.makeText(a,"Поиск города…",Toast.LENGTH_SHORT).show();
                new Thread(()->{
                    try {
                        List<Weather.Place> matches=Weather.search(q);
                        String[] lines=new String[matches.size()];
                        for(int i=0;i<lines.length;i++) lines[i]=matches.get(i).name+"  "+matches.get(i).detail;
                        a.runOnUiThread(()->{
                            if(a.isFinishing()||a.isDestroyed())return;
                            if(lines.length==0){Toast.makeText(a,"Город не найден",Toast.LENGTH_SHORT).show();return;}
                            new AlertDialog.Builder(a).setTitle("Выберите город")
                                .setItems(lines,(d,k)->onPick.accept(matches.get(k))).show();
                        });
                    } catch(Exception e) {a.runOnUiThread(()->Toast.makeText(a,"Поиск недоступен",Toast.LENGTH_SHORT).show());}
                },"city").start();
            }).show();
    }
}
