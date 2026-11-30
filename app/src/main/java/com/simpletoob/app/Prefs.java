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
    private static final ArrayDeque<String> events=new ArrayDeque<>();
    public static synchronized void record(String event){if(events.size()>=120)events.removeFirst();events.addLast(new Date()+" ["+Thread.currentThread().getName()+"] "+event);}
    public static synchronized void clear(){events.clear();}
    private static String version="?";public static synchronized void initialize(android.content.Context context){version=AppVersion.name(context);}
    public static synchronized String report(){return "SimpleToob "+version+" diagnostics\nAndroid "+android.os.Build.VERSION.RELEASE+" / "+android.os.Build.MODEL+"\n"+String.join("\n",events);}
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
