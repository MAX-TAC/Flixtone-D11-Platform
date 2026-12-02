package com.techgenius.tvoslauncher;

import android.Manifest;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.wifi.ScanResult;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import java.util.List;
import java.util.Locale;

public final class SetupActivity extends BaseActivity {
    private int step,selected=-1;private LinearLayout body;private WifiSetup wifi;private boolean applying;
    @Override public void onCreate(Bundle state){super.onCreate(state);if(Model.setup(this)){home();return;}step=state!=null?state.getInt("step"):Model.prefs(this).getInt("setup_step",0);step=Math.max(0,Math.min(3,step));wifi=new WifiSetup(this,()->{if(step==2&&!isDestroyed())networks();});render();}
    @Override protected void onResume(){super.onResume();if(wifi==null)return;wifi.start();if(step==2)networks();if(step==0&&Model.prefs(this).getBoolean("projection_oem_open",false)){Model.prefs(this).edit().remove("projection_oem_open").apply();selected=ProjectorPlacement.card(Projection.current());render();}}
    @Override protected void onPause(){if(wifi!=null)wifi.stop();super.onPause();}
    @Override protected void onSaveInstanceState(Bundle out){out.putInt("step",step);super.onSaveInstanceState(out);}
    private void render(){String[] titles={t("Как установлен проектор?","How is the projector installed?"),t("Выберите язык","Choose language"),t("Подключение к сети","Connect to a network"),t("Откуда показывать погоду?","Choose a weather location")};body=Ui.page(this,(step+1)+" / 4 · "+titles[step]);
        switch(step){case 0:placement();break;case 1:languages();break;case 2:networks();return;case 3:location();break;}navigation();
    }
    private void navigation(){LinearLayout nav=Ui.row(this);nav.setTag("setup_nav");if(step>0)nav.addView(Ui.button(this,t("Назад","Back"),()->go(step-1)));if(step==3)nav.addView(Ui.button(this,t("Пропустить погоду","Skip weather"),()->{Model.prefs(this).edit().putBoolean("weather_enabled",false).apply();complete();}));nav.addView(Ui.button(this,step==3?t("Готово","Finish"):t("Далее","Next"),this::next));LinearLayout outer=(LinearLayout)body.getParent().getParent();android.view.View previous=outer.findViewWithTag("setup_nav");if(previous!=null)outer.removeView(previous);outer.addView(nav);}
    private void go(int n){step=n;Model.prefs(this).edit().putInt("setup_step",step).apply();render();if(step==2)wifi.scan();}
    private void next(){
        if(applying)return;
        if(step==0){if(selected<0||ProjectorPlacement.card(Projection.current())!=selected){Ui.message(this,t("Выберите и примените положение проектора","Select and apply the projector position"));return;}}
        if(step==1&&!Model.prefs(this).getBoolean("language_selected",false)){Ui.message(this,t("Подтвердите язык в списке","Confirm a language from the list"));return;}
        if(step==2&&!wifi.connected()){Ui.message(this,t("Сначала подключитесь к Wi-Fi или Ethernet","Connect to Wi-Fi or Ethernet first"));return;}
        if(step==3){if(!Weather.enabled(this)){Ui.message(this,t("Выберите город или пропустите погоду","Choose a city or skip weather"));return;}complete();}else go(step+1);
    }
    private void placement(){selected=ProjectorPlacement.card(Projection.current());String[] labels={t("Настольный спереди","Desktop front"),t("Потолочный спереди","Ceiling front"),t("Настольный сзади","Desktop rear"),t("Потолочный сзади","Ceiling rear")};int[] pictures={R.drawable.proj_desktop_front,R.drawable.proj_ceiling_front,R.drawable.proj_desktop_rear,R.drawable.proj_ceiling_rear};
        LinearLayout row=null;for(int n=0;n<4;n++){if(n%2==0){row=Ui.row(this);Ui.add(body,row);}int index=n;LinearLayout card=Ui.column(this);card.setGravity(Gravity.CENTER);Ui.pad(card,8);Ui.focusable(card);card.setSelected(n==selected);ImageView image=new ImageView(this);image.setImageResource(pictures[n]);image.setScaleType(ImageView.ScaleType.FIT_CENTER);image.setBackground(Ui.shape(this,0xffeeeeee,0));card.addView(image,new LinearLayout.LayoutParams(Ui.dp(this,180),Ui.dp(this,100)));card.addView(Ui.text(this,labels[n],17));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,Ui.dp(this,144),1);p.setMargins(4,4,4,4);row.addView(card,p);
            card.setOnClickListener(v->{if(applying)return;applying=true;Projection.apply(this,index,ok->{applying=false;if(ok){selected=index;render();}else{Ui.message(this,t("Не удалось применить положение. Откройте штатный экран","Cannot apply position. Open the system projection screen"));}});});}
        Ui.add(body,Ui.button(this,t("Штатный экран положения","System projection screen"),()->{Model.prefs(this).edit().putBoolean("projection_oem_open",true).apply();Projection.openOem(this);}));
    }
    private void languages(){String current=I18n.locale(this).toLanguageTag();for(Locale locale:I18n.available()){Button b=Ui.button(this,I18n.label(locale),()->{boolean system=I18n.setLocale(this,locale);Model.prefs(this).edit().putBoolean("language_selected",true).apply();if(!system)Ui.message(this,t("Язык лаунчера изменён; для языка системы нужны системные права","Launcher language changed; system language needs platform permissions"));recreate();});b.setSelected(current.equals(locale.toLanguageTag()));Ui.add(body,b);}}
    private void networks(){if(step!=2||body==null)return;body.removeAllViews();Ui.add(body,Ui.text(this,wifi.status(),20));Ui.add(body,Ui.button(this,t("Обновить сети","Refresh networks"),()->wifi.scan()));Ui.add(body,Ui.button(this,t("Системные настройки Wi-Fi","System Wi-Fi settings"),()->wifi.system()));
        List<ScanResult> found=wifi.networks();for(ScanResult s:found){String security=WifiSetup.security(s);String title=(security.equals("Open")?"":"🔒 ")+s.SSID+" · "+android.net.wifi.WifiManager.calculateSignalLevel(s.level,5)+"/4 · "+security;Ui.add(body,Ui.button(this,title,()->wifi.choose(s)));}if(found.isEmpty())Ui.add(body,Ui.text(this,t("Нет результатов. Разрешите геолокацию для сканирования или откройте системные настройки.","No results. Allow location for scanning or open system settings."),17));navigation();}
    private void location(){Ui.add(body,Ui.button(this,t("Имя профиля: ","Profile name: ")+Model.prefs(this).getString("profile_name",""),()->Ui.input(this,t("Как вас зовут?","Your name"),Model.prefs(this).getString("profile_name",""),false,s->{Model.prefs(this).edit().putString("profile_name",s).apply();render();})));
        Ui.add(body,Ui.text(this,Model.prefs(this).getString("weather_city",t("Город не выбран","No city selected")),22));
        Ui.add(body,Ui.button(this,t("Определить автоматически","Detect automatically"),this::locate));Ui.add(body,Ui.button(this,t("Выбрать другой город","Choose another city"),()->WeatherSettings.search(this,this::render)));
    }
    private void locate(){if(checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.ACCESS_COARSE_LOCATION,Manifest.permission.ACCESS_FINE_LOCATION},402);return;}WeatherSettings.locate(this,this::render);}
    @Override public void onRequestPermissionsResult(int code,String[] p,int[] grants){super.onRequestPermissionsResult(code,p,grants);if(code==401){if(wifi.permission())wifi.scan();else networks();}if(code==402){if(checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)==PackageManager.PERMISSION_GRANTED)locate();else Ui.message(this,t("Можно выбрать город вручную","You can select a city manually"));}}
    private void complete(){if(!Model.prefs(this).edit().putBoolean("setup_complete",true).remove("setup_step").commit()){Ui.message(this,t("Не удалось сохранить настройку","Cannot save setup"));return;}Ui.message(this,t("Настройка завершена. Добро пожаловать!","Setup complete. Welcome!"));home();}
    private void home(){startActivity(new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_NEW_TASK));finish();}
    @Override public void onBackPressed(){if(step>0&&!applying)go(step-1);}
}
