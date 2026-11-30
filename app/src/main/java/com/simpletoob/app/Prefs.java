package com.simpletoob.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import java.util.*;
import java.util.Locale;
import org.json.*;

// -----------------------------------------------------------------------------
// Prefs
// -----------------------------------------------------------------------------
public final class Prefs {
    final SharedPreferences data;
    Prefs(Context c){data=c.getSharedPreferences("preferences",Context.MODE_PRIVATE);data.edit().remove("api_key").apply();}
    Prefs(SharedPreferences storage){data=storage;}
    public String text(String key,String fallback){return data.getString(key,fallback);}
    public int number(String key,int fallback){return data.getInt(key,fallback);}
    public boolean flag(String key,boolean fallback){return data.getBoolean(key,fallback);}
    public void put(String key,String value){data.edit().putString(key,value).apply();}
    public void put(String key,int value){data.edit().putInt(key,value).apply();}
    public void put(String key,boolean value){data.edit().putBoolean(key,value).apply();}
}

// -----------------------------------------------------------------------------
// Profiles
// -----------------------------------------------------------------------------
final class Profiles {
    static final class Profile {final String id,name;Profile(String id,String name){this.id=id;this.name=name;}}
    static List<Profile> list(Prefs prefs){
        List<Profile> rows=new ArrayList<>();rows.add(new Profile("default","Default"));
        try{JSONArray a=new JSONArray(prefs.text("profiles","[]"));for(int i=0;i<a.length();i++){JSONObject p=a.getJSONObject(i);String id=p.optString("id");if(id.matches("[a-f0-9-]{36}"))rows.add(new Profile(id,p.optString("name","Profile")));}}catch(Exception ignored){}return rows;
    }
    static String name(Prefs p){String id=p.text("profile","default");for(Profile row:list(p))if(row.id.equals(id))return row.name;return "Default";}
    static Profile create(Prefs p,String name)throws Exception{
        String id=UUID.randomUUID().toString();JSONArray a=new JSONArray(p.text("profiles","[]"));a.put(new JSONObject().put("id",id).put("name",name));p.put("profiles",a.toString());return new Profile(id,name);
    }
}

// -----------------------------------------------------------------------------
// AppVersion
// -----------------------------------------------------------------------------
final class AppVersion {
    private AppVersion(){}
    static String name(Context context){try{PackageInfo info=context.getPackageManager().getPackageInfo(context.getPackageName(),0);return info.versionName==null?"?":info.versionName;}catch(Exception error){return "?";}}
    static long code(Context context){try{PackageInfo info=context.getPackageManager().getPackageInfo(context.getPackageName(),0);return android.os.Build.VERSION.SDK_INT>=28?info.getLongVersionCode():info.versionCode;}catch(Exception error){return 0;}}
}

// -----------------------------------------------------------------------------
// Diagnostics
// -----------------------------------------------------------------------------
/** No request URLs, cookies, user text or headers are recorded. */
final class Diagnostics {
    private static android.content.SharedPreferences persistent;private static boolean handlerInstalled;
    private static final ArrayDeque<String> events=new ArrayDeque<>();
    public static synchronized void record(String event){if(events.size()>=120)events.removeFirst();events.addLast(new Date()+" ["+Thread.currentThread().getName()+"] "+event);}
    public static synchronized void clear(){events.clear();}
    private static String version="?";public static synchronized void initialize(android.content.Context context){version=AppVersion.name(context);persistent=context.getSharedPreferences("video_grid_diagnostics",android.content.Context.MODE_PRIVATE);if(persistent.getInt("selection_revision",0)<1)persistent.edit().putInt("selection_revision",1).putBoolean("simple_rows",false).apply();Thread.UncaughtExceptionHandler previous=Thread.getDefaultUncaughtExceptionHandler();if(!handlerInstalled&&previous!=null){handlerInstalled=true;android.content.Context app=context.getApplicationContext();Thread.setDefaultUncaughtExceptionHandler((thread,failure)->{if(GridFailureReport.related(failure))gridFailure(app,failure,"uncaught");previous.uncaughtException(thread,failure);});}}
    static boolean gridRecovery(android.content.Context context){return context.getSharedPreferences("video_grid_diagnostics",android.content.Context.MODE_PRIVATE).getBoolean("simple_rows",false);}
    static void retryGrid(android.content.Context context){context.getSharedPreferences("video_grid_diagnostics",android.content.Context.MODE_PRIVATE).edit().putBoolean("simple_rows",false).apply();}
    static synchronized void gridFailure(android.content.Context context,Throwable failure,String stage){try{persistent=context.getSharedPreferences("video_grid_diagnostics",android.content.Context.MODE_PRIVATE);String trace="Video grid failure: "+stage+"\nAndroid API "+android.os.Build.VERSION.SDK_INT+"\n"+GridFailureReport.trace(failure);persistent.edit().putString("last_failure",trace).putBoolean("simple_rows",true).commit();record("Video grid recovery: "+failure.getClass().getName());}catch(RuntimeException ignored){}}
    public static synchronized String report(){String grid=persistent==null?"":persistent.getString("last_failure","");return "SimpleToob "+version+" diagnostics\nAndroid "+android.os.Build.VERSION.RELEASE+" / "+android.os.Build.MODEL+"\n"+String.join("\n",events)+(grid.isEmpty()?"":"\n\n"+grid);}
}

/** Fixed diagnostic fields only: exception messages may contain account or page data. */
final class GridFailureReport {
    static boolean related(Throwable failure){Set<Throwable> seen=Collections.newSetFromMap(new IdentityHashMap<>());for(int depth=0;failure!=null&&depth<4&&seen.add(failure);depth++,failure=failure.getCause())for(StackTraceElement frame:failure.getStackTrace()){String name=frame.getClassName();if(name.startsWith("com.simpletoob.app.VideoGrid")||name.startsWith("com.simpletoob.app.VideoCards")||name.startsWith("com.simpletoob.app.MainActivity$VideoAdapter")||name.equals("android.widget.GridView"))return true;}return false;}
    static String trace(Throwable failure){StringBuilder text=new StringBuilder();Set<Throwable> seen=Collections.newSetFromMap(new IdentityHashMap<>());for(int depth=0;failure!=null&&depth<4&&seen.add(failure);depth++,failure=failure.getCause()){text.append(depth==0?"":"Caused by: ").append(failure.getClass().getName()).append('\n');int count=0;for(StackTraceElement frame:failure.getStackTrace()){if(count++>=30||text.length()>7500)break;text.append("  at ").append(frame.getClassName()).append('.').append(frame.getMethodName()).append('(').append(frame.getFileName()).append(':').append(frame.getLineNumber()).append(")\n");}}return text.substring(0,Math.min(text.length(),8192));}
}

// -----------------------------------------------------------------------------
// LanguagePolicy
// -----------------------------------------------------------------------------
/** UI locale policy only. Never changes extraction language, region, stored setting IDs or user text. */
final class LanguagePolicy {
    static final String[] TAGS={"en","zh-Hans","hi","es","ar","fr","bn"};
    static String supported(String tag){if(tag==null)return "";String language=Locale.forLanguageTag(tag.replace('_','-')).getLanguage();if(language.equals("zh"))return "zh-Hans";for(String supported:TAGS)if(supported.equals(language))return supported;return "";}
    static String device(String... tags){for(String tag:tags){String supported=supported(tag);if(!supported.isEmpty())return supported;}return "en";}
    static String resolve(String selected,String... deviceTags){if("system".equals(selected))return device(deviceTags);String supported=supported(selected);return supported.isEmpty()?"en":supported;}
}
