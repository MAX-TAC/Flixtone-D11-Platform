package com.projectorlauncher;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;

/** Погода: Open-Meteo (без ключа) + определение города по IP (ipwho.is). */
final class Weather {

    static final class Day {
        String label;
        int code;
        double tmax;
        double tmin;
        double rain=Double.NaN;
    }

    static final class Data {
        String city = "Москва";
        double temp;
        double feels=Double.NaN,humidity=Double.NaN,wind=Double.NaN;
        int code;
        final List<Day> days = new ArrayList<>();
    }

    private Weather() {
    }

    static String describe(int code) {
        if (code == 0) return "ясно";
        if (code == 1) return "малооблачно";
        if (code == 2) return "облачно";
        if (code == 3) return "пасмурно";
        if (code >= 45 && code <= 48) return "туман";
        if (code >= 51 && code <= 57) return "морось";
        if (code >= 61 && code <= 67) return "дождь";
        if (code >= 71 && code <= 77) return "снег";
        if (code >= 80 && code <= 82) return "ливень";
        if (code >= 95) return "гроза";
        return "";
    }

    static String tempStr(double t) {
        return Math.round(t) + "°";
    }

    static final class Place {
        String name;
        String detail;
        double lat;
        double lon;
    }

    /** Поиск города по названию (Open-Meteo geocoding). Вызывать вне основного потока. */
    static List<Place> search(String q) throws Exception {
        String url = "https://geocoding-api.open-meteo.com/v1/search?count=8&language=ru&name="
                + URLEncoder.encode(q, "UTF-8");
        String body = httpGet(url);
        List<Place> out = new ArrayList<>();
        if (body == null) return out;
        JSONObject root = new JSONObject(body);
        JSONArray results = root.optJSONArray("results");
        if (results == null) return out;
        for (int i = 0; i < results.length(); i++) {
            JSONObject o = results.optJSONObject(i);
            if (o == null) continue;
            Place p = new Place();
            p.name = o.optString("name", "");
            p.lat = o.optDouble("latitude", 0);
            p.lon = o.optDouble("longitude", 0);
            String country = o.optString("country", "");
            String admin1 = o.optString("admin1", "");
            p.detail = (admin1.isEmpty() ? "" : admin1 + (country.isEmpty() ? "" : ", ")) + country;
            out.add(p);
        }
        return out;
    }

    static Data cached(Context c) {
        String s = c.getSharedPreferences("weather", Context.MODE_PRIVATE).getString("data", null);
        if (s == null) return null;
        try {
            return parseData(new JSONObject(s));
        } catch (Exception e) {
            return null;
        }
    }

    static Data fetch(Context c) {
        SharedPreferences sp = c.getSharedPreferences("weather", Context.MODE_PRIVATE);
        if(sp.getBoolean("disabled",false))return null;
        long change=sp.getLong("generation",0);
        double lat = 0, lon = 0;
        String city = sp.getString("city", null);
        String latS = sp.getString("lat", null);
        String lonS = sp.getString("lon", null);
        if (latS != null && lonS != null) {
            try { lat = Double.parseDouble(latS); lon = Double.parseDouble(lonS); } catch (Exception ignored) { }
        }
        if (lat == 0 && lon == 0) {
            Place place=locate();
            if(place!=null){
                lat=place.lat;lon=place.lon;city=place.name;
                if(sp.getBoolean("disabled",false)||sp.getLong("generation",0)!=change)return null;
                sp.edit().putString("lat",""+lat).putString("lon",""+lon).putString("city",city).apply();
            }
        }
        if (lat == 0 && lon == 0) return null;

        String url = "https://api.open-meteo.com/v1/forecast?latitude=" + lat + "&longitude=" + lon
                + "&current=temperature_2m,weather_code,relative_humidity_2m,apparent_temperature,wind_speed_10m"
                + "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max"
                + "&timezone=auto&forecast_days=7&wind_speed_unit=ms";
        String body = httpGet(url);
        if (body == null) return null;

        try {
            JSONObject root = new JSONObject(body);
            Data d = new Data();
            d.city = (city == null || city.isEmpty()) ? "Москва" : city;
            JSONObject cur = root.optJSONObject("current");
            if (cur != null) {
                d.temp = cur.optDouble("temperature_2m", 0);
                d.code = cur.optInt("weather_code", 0);
                d.feels=cur.optDouble("apparent_temperature",Double.NaN);d.humidity=cur.optDouble("relative_humidity_2m",Double.NaN);d.wind=cur.optDouble("wind_speed_10m",Double.NaN);
            }
            JSONObject daily = root.optJSONObject("daily");
            if (daily != null) {
                JSONArray time = daily.optJSONArray("time");
                JSONArray codes = daily.optJSONArray("weather_code");
                JSONArray tmax = daily.optJSONArray("temperature_2m_max");
                JSONArray tmin = daily.optJSONArray("temperature_2m_min");
                JSONArray rain=daily.optJSONArray("precipitation_probability_max");
                int n = time != null ? time.length() : 0;
                for (int i = 0; i < n; i++) {
                    Day day = new Day();
                    day.label = time.optString(i);
                    day.rain=rain==null?Double.NaN:rain.optDouble(i,Double.NaN);
                    day.code = codes != null ? codes.optInt(i) : 0;
                    day.tmax = tmax != null ? tmax.optDouble(i) : 0;
                    day.tmin = tmin != null ? tmin.optDouble(i) : 0;
                    d.days.add(day);
                }
            }
            if(sp.getBoolean("disabled",false)||sp.getLong("generation",0)!=change)return null;
            save(c, d);
            return d;
        } catch (Exception e) {
            return null;
        }
    }

    private static void save(Context c, Data d) {
        try {
            JSONObject o = new JSONObject();
            o.put("city", d.city);
            o.put("temp", d.temp);
            o.put("code", d.code);
            if(!Double.isNaN(d.feels))o.put("feels",d.feels);
            if(!Double.isNaN(d.humidity))o.put("humidity",d.humidity);
            if(!Double.isNaN(d.wind))o.put("wind",d.wind);
            JSONArray arr = new JSONArray();
            for (Day day : d.days) {
                JSONObject dd = new JSONObject();
                dd.put("label", day.label);
                dd.put("code", day.code);
                dd.put("tmax", day.tmax);
                dd.put("tmin", day.tmin);
                if(!Double.isNaN(day.rain))dd.put("rain",day.rain);
                arr.put(dd);
            }
            o.put("days", arr);
            c.getSharedPreferences("weather", Context.MODE_PRIVATE)
                    .edit().putString("data", o.toString()).apply();
        } catch (Exception ignored) {
        }
    }

    private static Data parseData(JSONObject o) {
        Data d = new Data();
        d.city = o.optString("city", "Москва");
        d.temp = o.optDouble("temp", 0);
        d.code = o.optInt("code", 0);
        d.feels=o.optDouble("feels",Double.NaN);d.humidity=o.optDouble("humidity",Double.NaN);d.wind=o.optDouble("wind",Double.NaN);
        JSONArray arr = o.optJSONArray("days");
        if (arr != null) {
            for (int i = 0; i < arr.length(); i++) {
                JSONObject dd = arr.optJSONObject(i);
                if (dd == null) continue;
                Day day = new Day();
                day.label = dd.optString("label");
                day.code = dd.optInt("code");
                day.tmax = dd.optDouble("tmax");
                day.tmin = dd.optDouble("tmin");
                day.rain=dd.optDouble("rain",Double.NaN);
                d.days.add(day);
            }
        }
        return d;
    }

    static Place locate(){
        String body=httpGet("https://ipwho.is/");
        try{
            JSONObject o=new JSONObject(body);
            if(!o.optBoolean("success",false))return null;
            Place p=new Place();p.name=o.optString("city","");
            p.lat=o.getDouble("latitude");p.lon=o.getDouble("longitude");
            return p.name.isEmpty()?null:p;
        }catch(Exception e){return null;}
    }
    private static String httpGet(String url) {
        HttpURLConnection con = null;
        try {
            con = (HttpURLConnection) new URL(url).openConnection();
            con.setConnectTimeout(6000);
            con.setReadTimeout(6000);
            con.setRequestMethod("GET");
            int code = con.getResponseCode();
            if (code != 200) return null;
            BufferedReader r = new BufferedReader(new InputStreamReader(con.getInputStream(), "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = r.readLine()) != null) sb.append(line);
            r.close();
            return sb.toString();
        } catch (Throwable t) {
            return null;
        } finally {
            if (con != null) con.disconnect();
        }
    }
}
