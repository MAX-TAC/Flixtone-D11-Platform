package dev.lumatest.forecast;
import android.app.Instrumentation;
import android.os.Bundle;
import org.json.*;
/** Synthetic forecast for the disposable CI emulator only. */
public class ForecastFixture extends Instrumentation {
    @Override public void onCreate(Bundle b){super.onCreate(b);start();}
    @Override public void onStart(){
        try{
            JSONObject o=new JSONObject();o.put("city","Тестовый город");o.put("temp",10);o.put("code",2);
            o.put("feels",8);o.put("humidity",70);o.put("wind",3.2);
            JSONArray days=new JSONArray();
            for(int i=0;i<7;i++){JSONObject d=new JSONObject();d.put("label","2026-12-"+(14+i));d.put("code",i%4);d.put("tmax",12+i);d.put("tmin",5+i);d.put("rain",i*10);days.put(d);}
            o.put("days",days);
            getTargetContext().getSharedPreferences("weather",0).edit().putBoolean("disabled",false)
                .putString("city","Тестовый город").putString("lat","51.5").putString("lon","0")
                .putString("data",o.toString()).commit();
            finish(0,new Bundle());
        }catch(Exception e){throw new RuntimeException(e);}
    }
}
