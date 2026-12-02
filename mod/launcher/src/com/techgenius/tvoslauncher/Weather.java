package com.techgenius.tvoslauncher;

import android.content.Context;
import android.content.SharedPreferences;
import android.location.Address;
import android.location.Geocoder;
import android.location.Location;
import android.location.LocationManager;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;

/** Open-Meteo only. Coordinates come from Android or an explicit city choice, never IP tracking. */
final class Weather {
    static final long INTERVAL=30*60*1000L;
    private static final AtomicBoolean LOADING=new AtomicBoolean();
    static final class Place { final String name; final double lat,lon; Place(String n,double a,double o){name=n;lat=a;lon=o;} }
    static final class Data { int temp,code; boolean day; long at; String city; }
    static boolean enabled(Context c) { return Model.prefs(c).getBoolean("weather_enabled",false)&&Model.prefs(c).contains("weather_lat"); }
    static void setPlace(Context c,Place p) {
        Model.prefs(c).edit().putString("weather_city",p.name).putString("weather_lat",Double.toString(p.lat)).putString("weather_lon",Double.toString(p.lon)).putBoolean("weather_enabled",true).remove("weather_cache").apply();
    }
    static Data cached(Context c) {
        try { JSONObject j=new JSONObject(Model.prefs(c).getString("weather_cache","")); Data d=new Data(); d.temp=j.getInt("temp");d.code=j.getInt("code");d.day=j.getBoolean("day");d.at=j.getLong("at");d.city=j.getString("city");return d; }
        catch(Exception e){return null;}
    }
    static void refresh(Context context,Runnable done) {
        Context c=context.getApplicationContext(); Data old=cached(c);
        if(!enabled(c)||(old!=null&&System.currentTimeMillis()-old.at<INTERVAL)||!LOADING.compareAndSet(false,true)){Ui.MAIN.post(done);return;}
        String lat=Model.prefs(c).getString("weather_lat",""),lon=Model.prefs(c).getString("weather_lon",""),city=Model.prefs(c).getString("weather_city","");
        Ui.work(()->{
            try {
                double la=Double.parseDouble(lat),lo=Double.parseDouble(lon); if(!Double.isFinite(la)||!Double.isFinite(lo)||Math.abs(la)>90||Math.abs(lo)>180)throw new IllegalArgumentException("coordinates");
                JSONObject j=get("https://api.open-meteo.com/v1/forecast?latitude="+la+"&longitude="+lo+"&current=temperature_2m,weather_code,is_day&timezone=auto").getJSONObject("current");
                JSONObject cache=new JSONObject().put("temp",Math.round(j.getDouble("temperature_2m"))).put("code",j.getInt("weather_code")).put("day",j.getInt("is_day")==1).put("at",System.currentTimeMillis()).put("city",city);
                if(lat.equals(Model.prefs(c).getString("weather_lat",""))&&lon.equals(Model.prefs(c).getString("weather_lon","")))Model.prefs(c).edit().putString("weather_cache",cache.toString()).apply();
            } catch(Exception e){android.util.Log.w("FlixToneHome","Weather unavailable: "+e.getClass().getSimpleName());}
            finally {LOADING.set(false);Ui.MAIN.post(done);}
        });
    }
    static List<Place> search(Context c,String query) throws Exception {
        List<Place> places=new ArrayList<>(); if(query.trim().length()<2)return places;
        JSONObject j=get("https://geocoding-api.open-meteo.com/v1/search?count=12&format=json&language="+I18n.locale(c).getLanguage()+"&name="+URLEncoder.encode(query,"UTF-8"));
        JSONArray a=j.optJSONArray("results"); if(a!=null)for(int n=0;n<a.length();n++){JSONObject p=a.getJSONObject(n);places.add(new Place(p.getString("name")+", "+p.optString("admin1",p.optString("country")),p.getDouble("latitude"),p.getDouble("longitude")));}return places;
    }
    @SuppressWarnings("deprecation") static Place locate(Context c) throws Exception {
        LocationManager lm=(LocationManager)c.getSystemService(Context.LOCATION_SERVICE); Location best=null;
        for(String provider:lm.getProviders(true)) { Location l=lm.getLastKnownLocation(provider);if(l!=null&&(best==null||l.getTime()>best.getTime()))best=l; }
        if(best==null||System.currentTimeMillis()-best.getTime()>24*60*60*1000L)throw new IllegalStateException("No recent Android location");
        String name=String.format(Locale.ROOT,"%.2f, %.2f",best.getLatitude(),best.getLongitude());
        if(Geocoder.isPresent()) { List<Address> list=new Geocoder(c,I18n.locale(c)).getFromLocation(best.getLatitude(),best.getLongitude(),1);if(list!=null&&!list.isEmpty()&&list.get(0).getLocality()!=null)name=list.get(0).getLocality(); }
        return new Place(name,best.getLatitude(),best.getLongitude());
    }
    static JSONObject get(String address) throws Exception {
        HttpURLConnection conn=(HttpURLConnection)new URL(address).openConnection();conn.setConnectTimeout(8000);conn.setReadTimeout(8000);conn.setRequestProperty("User-Agent","FlixToneHome/8054.0.1");
        try {if(conn.getResponseCode()!=200)throw new java.io.IOException("HTTP "+conn.getResponseCode());
            try(InputStream in=conn.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1){if(out.size()+n>1024*1024)throw new java.io.IOException("Response too large");out.write(b,0,n);}return new JSONObject(out.toString("UTF-8"));}
        } finally {conn.disconnect();}
    }
}
