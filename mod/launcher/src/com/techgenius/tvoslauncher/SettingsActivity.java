package com.techgenius.tvoslauncher;

import android.Manifest;
import android.app.AlertDialog;
import android.app.role.RoleManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.KeyEvent;
import android.widget.LinearLayout;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class SettingsActivity extends BaseActivity {
    private LinearLayout body;static boolean capturing;
    @Override public void onCreate(Bundle state){super.onCreate(state);render();}
    private void render(){body=Ui.page(this,t("Настройки лаунчера","Launcher settings"));
        Ui.section(body,t("Внешний вид","Appearance"));
        add(t("Обои","Wallpaper"),this::wallpapers);
        add(t("Вид часов","Clock style"),()->new AlertDialog.Builder(this).setTitle(t("Вид часов","Clock style")).setSingleChoiceItems(new String[]{t("Большие горизонтальные","Large horizontal"),t("Большие вертикальные","Large vertical"),t("Компактные с датой","Compact with date"),t("Тонкие","Light"),t("Жирные","Bold")},Model.prefs(this).getInt("clock_style",0),(d,n)->{Model.prefs(this).edit().putInt("clock_style",n).apply();d.dismiss();}).show());
        add(t("Показывать погоду: ","Show weather: ")+(Weather.enabled(this)?t("да","yes"):t("нет","no")),()->{if(!Model.prefs(this).contains("weather_lat")){WeatherSettings.search(this,this::render);return;}Model.prefs(this).edit().putBoolean("weather_enabled",!Weather.enabled(this)).apply();render();});
        Ui.section(body,t("Профиль","Profile"));add(t("Имя: ","Name: ")+Model.prefs(this).getString("profile_name",""),()->Ui.input(this,t("Имя профиля","Profile name"),Model.prefs(this).getString("profile_name",""),false,s->{Model.prefs(this).edit().putString("profile_name",s).apply();render();}));
        add(t("Аватар","Avatar"),()->new AlertDialog.Builder(this).setTitle(t("Аватар","Avatar")).setSingleChoiceItems(new String[]{"●","◆","★","▲"},Model.prefs(this).getInt("avatar",0),(d,n)->{Model.prefs(this).edit().putInt("avatar",n).apply();d.dismiss();}).show());
        Ui.section(body,t("Погода","Weather"));add(t("Город: ","City: ")+Model.prefs(this).getString("weather_city",t("не выбран","not selected")),()->WeatherSettings.search(this,this::render));add(t("Определить город автоматически","Detect city automatically"),this::locate);
        Ui.section(body,t("Лаунчер","Launcher"));add(t("Лаунчер по умолчанию","Default launcher"),this::homes);add(t("Приложения в доке","Dock apps"),()->startActivity(new Intent(this,AllAppsActivity.class).putExtra("edit_dock",true)));
        Ui.section(body,t("Кнопки","Remote buttons"));add(t("Настройка кнопок пульта","Map remote buttons"),this::buttons);add(t("Доступность: ","Accessibility: ")+(PowerService.instance!=null?t("включена","enabled"):t("нужна для двойного MENU","required for double MENU")),()->Ui.start(this,new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        Ui.section(body,t("Система","System"));add(t("Язык","Language"),this::languages);add(t("Настройки проектора","Projector settings"),()->ControlPanelOverlay.show(this));
        Ui.section(body,t("Сброс","Reset"));add(t("Сбросить настройки лаунчера","Reset launcher preferences"),()->new AlertDialog.Builder(this).setTitle(t("Сбросить настройки лаунчера?","Reset launcher preferences?")).setMessage(t("Док, обои, профиль, погода и кнопки будут сброшены. При следующем запуске откроется первоначальная настройка.","Dock, wallpaper, profile, weather and button mappings will be reset. First-run setup will open again.")).setNegativeButton(android.R.string.cancel,null).setPositiveButton(android.R.string.ok,(d,n)->reset()).show());
    }
    private void add(String label,Runnable action){Ui.add(body,Ui.button(this,label,action));}
    private void wallpapers(){String[] names=WallpaperManager2.builtins(this);List<String> labels=new ArrayList<>();String[] ru={"Фиолетовый","Горы и туман","Грани","Линии","Остров","Озеро"},en={"Violet","Mountains and mist","Facets","Lines","Island","Lake"};for(int n=0;n<names.length;n++)labels.add(n<ru.length?t(ru[n],en[n]):names[n]);labels.add(t("Своя картинка…","Custom image…"));new AlertDialog.Builder(this).setTitle(t("Обои","Wallpaper")).setItems(labels.toArray(new String[0]),(d,n)->{if(n==names.length)WallpaperManager2.pick(this);else Model.prefs(this).edit().putString("wallpaper",names[n]).apply();}).show();}
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request==WallpaperManager2.PICK&&result==RESULT_OK&&data!=null&&data.getData()!=null)WallpaperManager2.importImage(this,data.getData(),()->Ui.message(this,t("Обои сохранены","Wallpaper saved")));}
    private void languages(){List<Locale> locales=I18n.available();String[] labels=new String[locales.size()];int selected=-1;for(int n=0;n<labels.length;n++){labels[n]=I18n.label(locales.get(n));if(locales.get(n).toLanguageTag().equals(I18n.locale(this).toLanguageTag()))selected=n;}new AlertDialog.Builder(this).setTitle(t("Язык","Language")).setSingleChoiceItems(labels,selected,(d,n)->{boolean system=I18n.setLocale(this,locales.get(n));d.dismiss();if(!system)Ui.message(this,t("Изменён язык лаунчера; язык системы требует системных прав","Launcher language changed; system language needs platform permissions"));recreate();}).show();}
    private void locate(){if(checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.ACCESS_COARSE_LOCATION,Manifest.permission.ACCESS_FINE_LOCATION},402);return;}WeatherSettings.locate(this,this::render);}
    @Override public void onRequestPermissionsResult(int code,String[] p,int[] grants){super.onRequestPermissionsResult(code,p,grants);if(code==402&&checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)==PackageManager.PERMISSION_GRANTED)locate();}
    private void homes(){List<ResolveInfo> homes=getPackageManager().queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),0);String[] labels=new String[homes.size()];for(int n=0;n<labels.length;n++)labels[n]=homes.get(n).loadLabel(getPackageManager()).toString();
        // HOME role selection belongs to Android, not a Runtime.exec shell with the app UID.
        new AlertDialog.Builder(this).setTitle(t("Установленные лаунчеры","Installed launchers")).setItems(labels,(d,n)->{
            if(homes.get(n).activityInfo.packageName.equals(getPackageName())){RoleManager rm=(RoleManager)getSystemService(ROLE_SERVICE);if(rm.isRoleAvailable(RoleManager.ROLE_HOME)){startActivityForResult(rm.createRequestRoleIntent(RoleManager.ROLE_HOME),302);return;}}
            Ui.start(this,new Intent(Settings.ACTION_HOME_SETTINGS));
        }).setNeutralButton(t("Системный выбор","System chooser"),(d,n)->Ui.start(this,new Intent(Settings.ACTION_HOME_SETTINGS))).show();
    }
    private void buttons(){String[] labels={t("Назначить кнопку","Assign a button"),t("Удалить назначение","Remove a mapping")};new AlertDialog.Builder(this).setTitle(t("Двойной MENU — недавние приложения","Double MENU — recent apps")).setItems(labels,(d,n)->{if(n==0){capturing=true;Ui.message(this,t("Нажмите свободную кнопку пульта. Назад — отмена","Press an unused remote button. Back cancels"));}else removeMapping();}).show();}
    @Override public boolean dispatchKeyEvent(KeyEvent e){if(capturing){if(e.getKeyCode()==KeyEvent.KEYCODE_BACK){capturing=false;return true;}if(e.getAction()==KeyEvent.ACTION_UP){capturing=false;if(!ButtonMapper.capturable(e.getKeyCode())){Ui.message(this,t("Эта кнопка зарезервирована для навигации","This button is reserved for navigation"));return true;}chooseTarget(e.getKeyCode());}return true;}return super.dispatchKeyEvent(e);}
    @Override protected void onPause(){capturing=false;super.onPause();}
    private void chooseTarget(int key){String[] labels={t("Главный экран","Home"),t("Все приложения","All apps"),t("Недавние приложения","Recent apps"),t("Настройки лаунчера","Launcher settings"),t("Источники","Inputs"),t("Запуск приложения…","Launch an app…")};String[] targets={"home","apps","recents","settings","inputs"};new AlertDialog.Builder(this).setTitle(KeyEvent.keyCodeToString(key)).setItems(labels,(d,n)->{if(n<targets.length)ButtonMapper.set(this,key,targets[n]);else Ui.work(()->{List<Model.App> apps=Model.apps(this);Ui.MAIN.post(()->{if(isDestroyed())return;String[] names=new String[apps.size()];for(int x=0;x<names.length;x++)names[x]=apps.get(x).label;new AlertDialog.Builder(this).setItems(names,(di,x)->ButtonMapper.set(this,key,"app:"+apps.get(x).pkg)).show();});});}).show();}
    private void removeMapping(){List<Integer> keys=new ArrayList<>();for(String k:Model.prefs(this).getAll().keySet())if(k.startsWith("button_"))try{keys.add(Integer.parseInt(k.substring(7)));}catch(NumberFormatException ignored){}String[] labels=new String[keys.size()];for(int n=0;n<labels.length;n++)labels[n]=KeyEvent.keyCodeToString(keys.get(n));new AlertDialog.Builder(this).setItems(labels,(d,n)->Model.prefs(this).edit().remove("button_"+keys.get(n)).apply()).show();}
    private void reset(){Model.prefs(this).edit().clear().commit();getSharedPreferences("recents",MODE_PRIVATE).edit().clear().commit();new java.io.File(getFilesDir(),"wallpaper").delete();startActivity(new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_NEW_TASK));finish();}
}
