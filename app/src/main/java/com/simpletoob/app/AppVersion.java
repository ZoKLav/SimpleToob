package com.simpletoob.app;
import android.content.Context;
import android.content.pm.PackageInfo;
final class AppVersion {
    private AppVersion(){}
    static String name(Context context){try{PackageInfo info=context.getPackageManager().getPackageInfo(context.getPackageName(),0);return info.versionName==null?"?":info.versionName;}catch(Exception error){return "?";}}
    static long code(Context context){try{PackageInfo info=context.getPackageManager().getPackageInfo(context.getPackageName(),0);return android.os.Build.VERSION.SDK_INT>=28?info.getLongVersionCode():info.versionCode;}catch(Exception error){return 0;}}
}
