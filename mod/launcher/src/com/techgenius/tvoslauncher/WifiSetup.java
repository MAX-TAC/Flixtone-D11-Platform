package com.techgenius.tvoslauncher;

import android.Manifest;
import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.wifi.ScanResult;
import android.net.wifi.WifiConfiguration;
import android.net.wifi.WifiManager;
import android.provider.Settings;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

@SuppressWarnings("deprecation") final class WifiSetup {
    private final Activity activity;private final WifiManager wifi;private final Runnable changed;private boolean registered;
    private final BroadcastReceiver receiver=new BroadcastReceiver(){public void onReceive(Context c,Intent i){changed.run();}};
    WifiSetup(Activity a,Runnable onChanged){activity=a;wifi=(WifiManager)a.getApplicationContext().getSystemService(Context.WIFI_SERVICE);changed=onChanged;}
    void start(){if(registered||wifi==null)return;IntentFilter f=new IntentFilter(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION);f.addAction(WifiManager.NETWORK_STATE_CHANGED_ACTION);f.addAction(WifiManager.WIFI_STATE_CHANGED_ACTION);activity.registerReceiver(receiver,f,Context.RECEIVER_NOT_EXPORTED);registered=true;}
    void stop(){if(registered){activity.unregisterReceiver(receiver);registered=false;}}
    boolean permission(){return activity.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED;}
    void scan(){
        if(wifi==null){system();return;}
        if(!permission()){activity.requestPermissions(new String[]{Manifest.permission.ACCESS_COARSE_LOCATION,Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.NEARBY_WIFI_DEVICES},401);return;}
        try{if(!wifi.isWifiEnabled()){if(!wifi.setWifiEnabled(true))system();return;}if(!wifi.startScan())Ui.message(activity,I18n.t(activity,"Показаны сохранённые результаты. Новое сканирование пока недоступно","Showing cached results. A new scan is temporarily unavailable"));changed.run();}catch(SecurityException e){system();}
    }
    List<ScanResult> networks(){List<ScanResult> result=new ArrayList<>();if(wifi==null||!permission())return result;try{
        List<ScanResult> scan=new ArrayList<>(wifi.getScanResults());scan.sort((a,b)->Integer.compare(b.level,a.level));LinkedHashMap<String,ScanResult> unique=new LinkedHashMap<>();
        for(ScanResult s:scan)if(!s.SSID.isEmpty())unique.putIfAbsent(s.SSID+"|"+security(s),s);result.addAll(unique.values());
    }catch(SecurityException ignored){}return result;}
    static String security(ScanResult s){String caps=s.capabilities;return caps.contains("EAP")?"Enterprise":caps.contains("PSK")?"WPA2":caps.contains("SAE")?"WPA3":caps.contains("WEP")?"WEP":caps.contains("OWE")?"OWE":"Open";}
    static String quote(String s){return "\""+s.replace("\\","\\\\").replace("\"","\\\"")+"\"";}
    void choose(ScanResult s){String security=security(s);if(security.equals("Enterprise")||security.equals("WEP")){system();return;}
        if(security.equals("Open")||security.equals("OWE"))connect(s,"");else Ui.input(activity,s.SSID,"",true,password->{if(password.length()<8||password.length()>63){Ui.message(activity,I18n.t(activity,"Пароль: от 8 до 63 символов","Password: 8–63 characters"));return;}connect(s,password);});
    }
    private void connect(ScanResult s,String password){
        try{WifiConfiguration config=new WifiConfiguration();config.SSID=quote(s.SSID);String security=security(s);
            if(security.equals("Open"))config.allowedKeyManagement.set(WifiConfiguration.KeyMgmt.NONE);
            else if(security.equals("OWE")){config.allowedKeyManagement.set(WifiConfiguration.KeyMgmt.OWE);WifiConfiguration.class.getField("requirePmf").setBoolean(config,true);}
            else{config.allowedKeyManagement.set(security.equals("WPA3")?WifiConfiguration.KeyMgmt.SAE:WifiConfiguration.KeyMgmt.WPA_PSK);config.preSharedKey=quote(password);if(security.equals("WPA3"))WifiConfiguration.class.getField("requirePmf").setBoolean(config,true);}
            WifiManager.AddNetworkResult result=wifi.addNetworkPrivileged(config);
            if(result.statusCode!=WifiManager.AddNetworkResult.STATUS_SUCCESS||!wifi.enableNetwork(result.networkId,true)){system();return;}
            Ui.message(activity,I18n.t(activity,"Подключение…","Connecting…"));
        }catch(ReflectiveOperationException|RuntimeException e){android.util.Log.w("FlixToneHome","Native Wi-Fi unavailable");system();}
    }
    boolean connected(){ConnectivityManager cm=(ConnectivityManager)activity.getSystemService(Context.CONNECTIVITY_SERVICE);NetworkCapabilities n=cm.getNetworkCapabilities(cm.getActiveNetwork());return n!=null&&(n.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)||n.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET));}
    String status(){return connected()?I18n.t(activity,"Сеть подключена","Network connected"):I18n.t(activity,"Выберите сеть и дождитесь подключения","Choose a network and wait for connection");}
    void system(){Ui.start(activity,new Intent(Settings.ACTION_WIFI_SETTINGS));}
}
