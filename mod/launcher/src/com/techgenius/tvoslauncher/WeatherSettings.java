package com.techgenius.tvoslauncher;

import android.app.Activity;
import android.app.AlertDialog;
import java.util.List;

final class WeatherSettings {
    static void search(Activity a,Runnable changed){Ui.input(a,I18n.t(a,"Введите город","Enter a city"),"",false,q->{if(q.length()<2)return;Ui.work(()->{try{List<Weather.Place> found=Weather.search(a,q);Ui.MAIN.post(()->{if(a.isDestroyed())return;if(found.isEmpty()){Ui.message(a,I18n.t(a,"Город не найден","City not found"));return;}String[] labels=new String[found.size()];for(int i=0;i<labels.length;i++)labels[i]=found.get(i).name;new AlertDialog.Builder(a).setTitle(I18n.t(a,"Выберите город","Select a city")).setItems(labels,(d,n)->{Weather.setPlace(a,found.get(n));changed.run();}).show();});}catch(Exception e){Ui.MAIN.post(()->Ui.message(a,I18n.t(a,"Поиск города недоступен. Проверьте подключение к интернету","City search unavailable. Check your internet connection")));}});});}
    static void locate(Activity a,Runnable changed){Ui.work(()->{try{Weather.Place p=Weather.locate(a);Ui.MAIN.post(()->{if(a.isDestroyed())return;new AlertDialog.Builder(a).setTitle(I18n.t(a,"Определено автоматически","Detected automatically")).setMessage(p.name).setNegativeButton(android.R.string.cancel,null).setPositiveButton(android.R.string.ok,(d,n)->{Weather.setPlace(a,p);changed.run();}).show();});}catch(Exception e){Ui.MAIN.post(()->{if(a.isDestroyed())return;Ui.message(a,I18n.t(a,"В Android нет свежих координат. Выберите город вручную","Android has no recent location. Choose a city manually"));search(a,changed);});}});}
}
