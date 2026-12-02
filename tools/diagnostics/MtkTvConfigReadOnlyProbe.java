package dev.projectorsoft.diagnostics;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** APK-side diagnostic helper. Call off the UI thread with context.getClassLoader().
 * No setter, Settings write, property write, RPC-init guess or ClassLoader creation.
 * Native getters may block or fail: use a separate private diagnostic process.
 * This source is not integrated into, or installed as part of, Settings 2.40.
 */
public final class MtkTvConfigReadOnlyProbe {
    private static final String PREFIX="com.mediatek.twoworlds.tv.";
    private static final String[] KEYS={
        "g_video__vid_deblocking", "g_fusion_picture__mpeg_art_reduction",
        "g_video__vid_de_contour", "g_video__vid_di_edge", "g_video__vid_di_ma",
        "g_video__vid_gamut_mapping_mode", "g_video__vid_xvycc",
        "g_video__vid_vibrant_color", "g_video__vid_dynamic_range_expansion"};
    private MtkTvConfigReadOnlyProbe() {}
    private static String error(Throwable problem) {
        while(problem.getCause()!=null && problem.getCause()!=problem)problem=problem.getCause();
        return problem.getClass().getName()+": "+String.valueOf(problem.getMessage());
    }
    private static Object invoke(Class<?> type,Object target,String method,String key) {
        try{return type.getMethod(method,String.class).invoke(target,key);}
        catch(ReflectiveOperationException | LinkageError | SecurityException problem){
            return error(problem);
        }
    }
    public static Map<String,Object> inspect(ClassLoader apkLoader) {
        Map<String,Object> report=new LinkedHashMap<>();
        report.put("writes",0);
        if(apkLoader==null){report.put("error","APK ClassLoader required");return report;}
        try {
            Class<?> type=Class.forName(PREFIX+"MtkTvConfig",true,apkLoader);
            report.put("sdkLoader",String.valueOf(type.getClassLoader()));
            report.put("sdkResource",String.valueOf(type.getResource("MtkTvConfig.class")));
            Class<?> constants=Class.forName(PREFIX+"common.MtkTvConfigType",false,apkLoader);
            int strings=0,integers=0;
            for(Field field:constants.getFields()) {
                if(field.getType()==String.class)strings++;
                if(field.getType()==Integer.TYPE)integers++;
            }
            report.put("stringFields",strings);report.put("intFields",integers);
            Class<?> wrapper=Class.forName(PREFIX+"TVNativeWrapper",true,apkLoader);
            Method emulator=wrapper.getDeclaredMethod("is_emulator");
            emulator.setAccessible(true);
            Object emulated=emulator.invoke(null);
            report.put("emulatorRoute",emulated);
            if(!Boolean.FALSE.equals(emulated)) {
                report.put("error","Emulator route cannot establish native support");return report;
            }
            Object cfg=type.getMethod("getInstance").invoke(null);
            List<Map<String,Object>> rows=new ArrayList<>();
            for(String key:KEYS) {
                Map<String,Object> row=new LinkedHashMap<>();row.put("key",key);
                row.put("enabledRaw",invoke(type,cfg,"isConfigEnabled",key));
                Object packed=invoke(type,cfg,"getMinMaxConfigValue",key);
                row.put("minMaxRaw",packed);
                if(packed instanceof Integer && (Integer)packed>=0) {
                    row.put("minimum",(int)(short)((Integer)packed&0xffff));
                    row.put("maximum",(int)(short)((Integer)packed>>>16));
                }
                row.put("valueRaw",invoke(type,cfg,"getConfigValue",key));
                row.put("supportConfirmed",false); // A getter is not an apply/visual test.
                rows.add(row);
            }
            report.put("config",rows);
        }catch(ReflectiveOperationException | LinkageError | SecurityException problem){
            report.put("error",error(problem));
        }
        return report;
    }
}
