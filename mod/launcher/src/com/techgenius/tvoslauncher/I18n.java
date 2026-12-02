package com.techgenius.tvoslauncher;

import android.content.Context;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.os.LocaleList;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;

final class I18n {
    static Locale locale(Context c) { String tag=Model.prefs(c).getString("locale",""); return tag.isEmpty()?Resources.getSystem().getConfiguration().getLocales().get(0):Locale.forLanguageTag(tag); }
    static String t(Context c,String ru,String en) { return "ru".equals(locale(c).getLanguage())?ru:en; }
    static Context wrap(Context c) { Configuration config=new Configuration(c.getResources().getConfiguration()); config.setLocales(new LocaleList(locale(c))); return c.createConfigurationContext(config); }
    static List<Locale> available() {
        LinkedHashMap<String,Locale> result=new LinkedHashMap<>();
        for(String tag:Resources.getSystem().getAssets().getLocales()) { Locale l=Locale.forLanguageTag(tag.replace('_','-')); if(!l.getLanguage().isEmpty()&&!tag.contains("XA")&&!tag.contains("XB"))result.put(l.toLanguageTag(),l); }
        if(result.size()<3)for(Locale l:Locale.getAvailableLocales())if(!l.getLanguage().isEmpty()&&l.getVariant().isEmpty())result.put(l.toLanguageTag(),l);
        List<Locale> locales=new ArrayList<>(result.values()); locales.sort((a,b)->a.getDisplayName(a).compareToIgnoreCase(b.getDisplayName(b))); return locales;
    }
    static String label(Locale l) { return l.getDisplayName(l)+" / "+l.getDisplayName(Locale.ENGLISH); }
    static boolean setLocale(Context c,Locale l) {
        // Android stores system_locales in Settings.System; a Global write is not a locale switch.
        // Use the same privileged persistent-configuration API as AOSP LocalePicker.
        boolean system=false;
        try {
            Object am=Class.forName("android.app.ActivityManager").getMethod("getService").invoke(null);
            Class<?> iface=Class.forName("android.app.IActivityManager");
            Configuration cfg=new Configuration((Configuration)iface.getMethod("getConfiguration").invoke(am));
            cfg.setLocales(new LocaleList(l)); Configuration.class.getField("userSetLocale").setBoolean(cfg,true);
            iface.getMethod("updatePersistentConfiguration",Configuration.class).invoke(am,cfg); system=true;
        } catch(ReflectiveOperationException|RuntimeException e) { android.util.Log.w("FlixToneHome","System locale unavailable",e); }
        Model.prefs(c).edit().putString("locale",l.toLanguageTag()).putBoolean("locale_system_applied",system).apply(); return system;
    }
}
