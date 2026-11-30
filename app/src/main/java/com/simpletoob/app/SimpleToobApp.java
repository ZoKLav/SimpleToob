package com.simpletoob.app;

import android.app.Application;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

public final class SimpleToobApp extends Application {
    public ExecutorService network, disk, images, media, account,login, ratings,importReads,importControl,recommendations;
    public final Object downloadLock=new Object();
    public java.util.concurrent.Future<?> downloadRecovery;
    public ImportManager imports;UpdatesManager updates;
    public SessionVault sessions;
    BrowserEngine browserEngine;
    public YoutubeWebClient web;
    public RatingsRepository votes;
    public Prefs prefs;
    public LibraryStore library;
    public YoutubeRepository youtube;
    public ImageLoader thumbnails;
    final WatchQueues watchQueues=new WatchQueues();
    HomeRecommendations home;
    Avatars avatars;
    public volatile boolean videoActive,audioActive;
    @Override protected void attachBaseContext(android.content.Context base){super.attachBaseContext(AppLanguage.wrap(base));}
    @Override public void onCreate() {
        super.onCreate();Diagnostics.initialize(this);
        importReads=pool(3,12,"simpletoob-import-read");importControl=pool(1,4,"simpletoob-import-control");network=pool(3,48,"simpletoob-network");
        recommendations=pool(2,8,"simpletoob-recommendations");media=pool(2,8,"simpletoob-media");account=pool(1,16,"simpletoob-account");login=pool(1,4,"simpletoob-login");ratings=pool(2,16,"simpletoob-ratings");
        disk=pool(1,256,"simpletoob-disk");
        images=pool(2,32,"simpletoob-images");
        prefs=new Prefs(this); library=new LibraryStore(this,prefs.text("profile","default"));
        sessions=new SessionVault(this,prefs);browserEngine=new BrowserEngine(this,sessions);web=new YoutubeWebClient(sessions,prefs);votes=new RatingsRepository(prefs);
        youtube=new YoutubeRepository(this,prefs);home=new HomeRecommendations(()->new HomeRecommendations.Session(sessions.profile(),sessions.revision(),prefs.number("auth_user",0),prefs.text("language","en"),prefs.text("region","US"),sessions.present()),(profile,revision)->{YoutubeWebClient client=new YoutubeWebClient(sessions,prefs).pin(profile,revision);return client::homeData;});
        thumbnails=new ImageLoader(images);avatars=new Avatars(this);imports=new ImportManager(this);updates=new UpdatesManager(this);sessions.onChanged(()->{home.clear();imports.sessionChanged();updates.sessionChanged();});imports.configure();registerActivityLifecycleCallbacks(new android.app.Application.ActivityLifecycleCallbacks(){
            int count;long lastForeground;
            final java.util.IdentityHashMap<android.app.Activity,Integer> roots=new java.util.IdentityHashMap<>();
            public void onActivityCreated(android.app.Activity activity,android.os.Bundle state){if(activity.isTaskRoot()){int task=activity.getTaskId();roots.put(activity,task);watchQueues.enterTask(task);}}
            public void onActivityStarted(android.app.Activity activity){if(count++==0&&(lastForeground==0||android.os.SystemClock.elapsedRealtime()-lastForeground>30000)){lastForeground=android.os.SystemClock.elapsedRealtime();imports.foreground();updates.foreground();}}
            public void onActivityStopped(android.app.Activity activity){count=Math.max(0,count-1);}
            public void onActivityDestroyed(android.app.Activity activity){Integer task=roots.remove(activity);if(task!=null&&activity.isFinishing())watchQueues.finishTask(task);}
            public void onActivityResumed(android.app.Activity activity){}public void onActivityPaused(android.app.Activity activity){}public void onActivitySaveInstanceState(android.app.Activity activity,android.os.Bundle state){}
        });
        // SQLite initialization and metadata expiry never run on the UI thread.
        downloadRecovery=disk.submit(() -> {try(DownloadStore downloads=new DownloadStore(this)){downloads.recover();}library.expireMetadata();});SubscriptionJobService.configure(this);
    }
    private ExecutorService pool(int size,int capacity,String name) {
        return WorkPools.create(name,size,capacity,()->android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND));
    }
}
