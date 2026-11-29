package com.simpletoob.app;

import android.app.*;
import android.app.job.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;

/** Website upload checks and account bell reads, isolated from playback and account writes. */
final class UpdatesManager {
    static final int JOB=4110;
    static final String UPLOAD_CHANNEL="subscription_updates",ACCOUNT_CHANNEL="account_updates";
    final ExecutorService reads=WorkPools.create("simpletoob-updates-read",2,8,()->android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND));
    private final ExecutorService coordinator=WorkPools.create("simpletoob-updates",1,2,()->android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND));
    private final SimpleToobApp app;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final AtomicLong epoch=new AtomicLong(),inboxRequest=new AtomicLong();
    private volatile Future<?> active;
    private volatile String status="",lastFailure="",accountStatus="";
    private volatile int checkedCount,totalCount,failedCount;
    private long foregroundAt,lastAttempt,runSerial;
    private String lastScope="";
    private final CopyOnWriteArrayList<Runnable> listeners=new CopyOnWriteArrayList<>();
    private final Set<Future<?>> children=ConcurrentHashMap.newKeySet();

    UpdatesManager(SimpleToobApp app){this.app=app;}
    void listen(Runnable listener){listeners.addIfAbsent(listener);}
    void unlisten(Runnable listener){listeners.remove(listener);}
    private void changed(){main.post(()->{for(Runnable listener:listeners)listener.run();});}
    boolean running(){Future<?> task=active;return task!=null&&!task.isDone();}
    String status(){return status;}
    String displayStatus(Context context){
        if(status.equals("complete")||status.equals("progress"))return String.format(AppLanguage.locale(context),I18n.text(context,status.equals("progress")?"Checking %1$s of %2$s subscriptions · %3$s failed":"Checked %1$s of %2$s subscriptions · %3$s failed"),status.equals("progress")?checkedCount+failedCount:checkedCount,totalCount,failedCount);
        return I18n.text(context,status.isEmpty()?"No checks completed yet.":status);
    }
    String failureDetail(Context context){return lastFailure.isEmpty()?"":I18n.text(context,"Channel check failed")+": "+I18n.text(context,lastFailure);}
    String accountDetail(Context context){return accountStatus.isEmpty()?"":I18n.text(context,accountStatus);}
    String uploadKey(){return "subscription_notifications."+app.sessions.profile();}
    String accountKey(){return "account_notifications."+app.sessions.profile();}
    String sortKey(){return "subscriptions_recent."+app.sessions.profile();}
    boolean uploads(){return app.prefs.flag(uploadKey(),false);}
    String dotsKey(){return "subscription_dots."+app.sessions.profile();}
    boolean dots(){return app.prefs.flag(dotsKey(),true);}
    boolean accountAlerts(){return app.prefs.flag(accountKey(),false);}
    boolean recent(){return app.prefs.flag(sortKey(),false);}
    String owner(){return Objects.toString(app.imports.collectionOwner(),"*");}
    String scope(){return app.sessions.profile()+"\n"+app.sessions.revision()+"\n"+owner();}
    String uploadScope(){return "uploads\n"+app.sessions.profile()+"\n"+owner();}
    String accountScope(){return "inbox\n"+app.sessions.profile()+"\n"+app.sessions.revision()+"\n"+app.sessions.owner();}
    int minutes(){return UpdatesSchedule.minutes(app.prefs.number("updates_minutes."+app.sessions.profile(),UpdatesSchedule.DEFAULT_MINUTES));}
    boolean channelBlocked(String id){NotificationChannel channel=app.getSystemService(NotificationManager.class).getNotificationChannel(id);return channel!=null&&channel.getImportance()==NotificationManager.IMPORTANCE_NONE;}
    boolean permitted(){return (Build.VERSION.SDK_INT<33||app.checkSelfPermission("android.permission.POST_NOTIFICATIONS")==PackageManager.PERMISSION_GRANTED)&&app.getSystemService(NotificationManager.class).areNotificationsEnabled();}
    void configure(){
        JobScheduler jobs=app.getSystemService(JobScheduler.class);
        if(!uploads()&&!recent()&&!dots()&&(!accountAlerts()||!app.sessions.present())){jobs.cancel(JOB);return;}
        String selected=scope();JobInfo old=jobs.getPendingJob(JOB);long interval=minutes()*60000L;
        if(old!=null&&selected.equals(old.getExtras().getString("scope"))&&old.getIntervalMillis()==interval&&old.getExtras().getBoolean("web11"))return;
        PersistableBundle extras=new PersistableBundle();extras.putString("scope",selected);extras.putBoolean("web11",true);
        jobs.schedule(new JobInfo.Builder(JOB,new ComponentName(app,SubscriptionJobService.class)).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPersisted(true).setPeriodic(interval).setExtras(extras).build());
    }
    synchronized void sessionChanged(){
        epoch.incrementAndGet();inboxRequest.incrementAndGet();runSerial++;lastScope="";
        Future<?> work=active;if(work!=null)work.cancel(true);active=null;
        for(Future<?> child:children)child.cancel(true);children.clear();status="";lastFailure="";accountStatus="";
        configure();NotificationManager manager=app.getSystemService(NotificationManager.class);
        manager.cancel("simpletoob-uploads",4110);manager.cancel("simpletoob-account",4111);changed();
    }
    private void check(String selected,long generation)throws InterruptedException{
        if(Thread.currentThread().isInterrupted()||generation!=epoch.get()||!selected.equals(scope()))throw new InterruptedException("Account or profile changed");
    }
    private <T> T disk(Callable<T> call)throws Exception{return app.disk.submit(call).get();}
    void foreground(){configure();long now=SystemClock.elapsedRealtime();if((uploads()||recent()||dots()||accountAlerts())&&(foregroundAt==0||now-foregroundAt>60000)){foregroundAt=now;checkNow(false,false,null);}}
    synchronized Future<?> checkNow(boolean force,boolean sortUploads,Runnable done){
        if(running())return null;
        String currentScope=scope();long monotonic=SystemClock.elapsedRealtime();
        if(!force&&lastScope.equals(currentScope)&&monotonic-lastAttempt<60000)return null;
        lastScope=currentScope;lastAttempt=monotonic;
        String selected=currentScope,profile=app.sessions.profile(),revision=app.sessions.revision(),source=uploadScope(),inbox=accountScope(),owner=app.imports.collectionOwner(),region=app.prefs.text("region","US");
        long generation=epoch.get(),serial=++runSerial;
        boolean publicReads=uploads()||recent()||dots()||sortUploads,privateReads=accountAlerts()&&app.sessions.present();
        LibraryStore library=app.library;status="Checking updates…";lastFailure="";accountStatus="";checkedCount=failedCount=totalCount=0;changed();
        try{
            active=coordinator.submit(()->{
                List<Video> newUploads=new ArrayList<>();List<AccountNotice> newNotices=new ArrayList<>();
                try{
                    check(selected,generation);
                    if(publicReads){
                        List<LibraryStore.Subscription> channels=disk(()->{check(selected,generation);if(library!=app.library)throw new InterruptedException("Profile changed");return library.subscriptions(owner);});
                        Map<String,UpdatesStore.Channel> states=disk(()->{try(UpdatesStore store=new UpdatesStore(app)){return store.channels(source);}});
                        totalCount=channels.size();status="progress";changed();
                        channels.sort((a,b)->Long.compare(states.containsKey(a.url)?states.get(a.url).attempted:0,states.containsKey(b.url)?states.get(b.url).attempted:0));
                        List<LibraryStore.Subscription> due=new ArrayList<>();long now=System.currentTimeMillis();
                        for(LibraryStore.Subscription channel:channels){
                            UpdatesStore.Channel old=states.get(channel.url);
                            if(old==null||UpdatesSchedule.due(force,now,old.checked,old.attempted,minutes()))due.add(channel);
                            else if(old.checked>0)checkedCount++;
                            else{failedCount++;lastFailure="Recently failed channel pages will be retried. Check now retries immediately.";}
                        }
                        ChannelScan.run(due,()->app.videoActive||app.audioActive?1:2,reads,channel->{
                            check(selected,generation);UpdatesStore.Channel old=states.get(channel.url);
                            try{
                                ChannelUploads.Page page=ChannelUploads.fetch(channel.url,old==null?"":old.metadata,old==null?0:old.latest,region);
                                return new Feed(channel.url,page.channelId,SubscriptionUpdates.website(old==null?null:old.snapshot,page.entries,System.currentTimeMillis()),"");
                            }catch(Exception error){if(Thread.currentThread().isInterrupted())throw new InterruptedException();return new Feed(channel.url,"",null,error instanceof WebsitePage.Failure?((WebsitePage.Failure)error).reason:"The channel upload data could not be read.");}
                        },(channel,feed)->{
                            check(selected,generation);long checkedAt=System.currentTimeMillis();
                            disk(()->{check(selected,generation);try(UpdatesStore store=new UpdatesStore(app)){if(feed.update==null)store.failed(source,feed.url,checkedAt);else store.channel(source,feed.url,feed.ucid,feed.update,checkedAt);}return true;});
                            if(feed.update==null){failedCount++;if(lastFailure.isEmpty())lastFailure=feed.failure;Diagnostics.record("Subscription website check: "+feed.failure);}
                            else{checkedCount++;newUploads.addAll(feed.update.fresh);}
                            changed();
                        },()->check(selected,generation),children);
                        Set<String> keep=new HashSet<>();for(LibraryStore.Subscription channel:channels)keep.add(channel.url);
                        disk(()->{check(selected,generation);try(UpdatesStore store=new UpdatesStore(app)){store.prune(source,keep);}return true;});
                    }
                    if(privateReads){
                        check(selected,generation);
                        try{
                            UpdatesStore.Inbox previous=disk(()->{try(UpdatesStore store=new UpdatesStore(app)){return store.inbox(inbox);}});
                            if(force||previous==null||System.currentTimeMillis()-previous.checked>=minutes()*60000L){
                                long request=inboxRequest.incrementAndGet();
                                AccountNotice.Page page=new YoutubeWebClient(app.sessions,app.prefs).pin(profile,revision).notifications();check(selected,generation);
                                List<AccountNotice> fresh=disk(()->{check(selected,generation);if(request!=inboxRequest.get())return Collections.<AccountNotice>emptyList();try(UpdatesStore store=new UpdatesStore(app)){UpdatesStore.Inbox latest=store.inbox(inbox);NoticeLedger.Update update=NoticeLedger.compare(latest==null?null:latest.seen,page.rows);store.inbox(inbox,AccountNotice.serialize(page.rows),update.seen,System.currentTimeMillis());return update.fresh;}});
                                newNotices.addAll(fresh);
                            }
                            accountStatus="Account notifications checked.";
                        }catch(Exception error){check(selected,generation);accountStatus=error.getMessage()==null?"Account notifications could not be checked. Public subscriptions do not need sign-in.":error.getMessage();}
                    }
                    check(selected,generation);status=publicReads?"complete":accountStatus.isEmpty()?"Account notifications checked.":accountStatus;
                    app.prefs.data.edit().putLong("updates_last."+profile,System.currentTimeMillis()).apply();
                }catch(InterruptedException interrupted){Thread.currentThread().interrupt();if(selected.equals(scope())&&generation==epoch.get())status="Check paused. Completed channels were saved; remaining channels resume on the next check.";}
                catch(Exception failure){if(selected.equals(scope()))status="Couldn't check updates. Previous data was kept.";}
                finally{
                    synchronized(this){
                        // Deliver completed results even if Android stops a long background job.
                        if(selected.equals(scope())&&generation==epoch.get()){
                            if(uploads()&&!newUploads.isEmpty())notifyUploads(newUploads,profile);
                            if(accountAlerts()&&!newNotices.isEmpty())notifyAccount(newNotices,profile,revision);
                        }
                        if(serial==runSerial){lastAttempt=SystemClock.elapsedRealtime();active=null;}
                    }
                    if(selected.equals(scope()))changed();if(done!=null)main.post(done);
                }
            });
            return active;
        }catch(RejectedExecutionException busy){status="Update workers are busy. Try again shortly.";changed();return null;}
    }
    private static final class Feed {
        final String url,ucid,failure;final SubscriptionUpdates.FeedUpdate update;
        Feed(String url,String ucid,SubscriptionUpdates.FeedUpdate update,String failure){this.url=url;this.ucid=ucid;this.update=update;this.failure=failure;}
    }
    List<AccountNotice> refreshInbox()throws Exception{
        String selected=scope(),profile=app.sessions.profile(),revision=app.sessions.revision(),inbox=accountScope();long generation=epoch.get();
        if(!app.sessions.present())throw new YoutubeRepository.ApiException("Sign in to view account notifications.");
        long request=inboxRequest.incrementAndGet();AccountNotice.Page page=new YoutubeWebClient(app.sessions,app.prefs).pin(profile,revision).notifications();check(selected,generation);
        disk(()->{check(selected,generation);if(request!=inboxRequest.get())throw new InterruptedException("A newer inbox request replaced this one");try(UpdatesStore store=new UpdatesStore(app)){UpdatesStore.Inbox old=store.inbox(inbox);NoticeLedger.Update update=NoticeLedger.compare(old==null?null:old.seen,page.rows);store.inbox(inbox,AccountNotice.serialize(page.rows),update.seen,System.currentTimeMillis());}return true;});return page.rows;
    }
    List<AccountNotice> cachedInbox()throws Exception{try(UpdatesStore store=new UpdatesStore(app)){UpdatesStore.Inbox saved=store.inbox(accountScope());return saved==null?Collections.emptyList():AccountNotice.stored(saved.metadata);}}
    void markViewed(String profile,String video){
        if(!VideoIds.valid(video)||!profile.equals(app.sessions.profile())||!dots())return;
        try{app.disk.submit(()->{if(!profile.equals(app.sessions.profile()))return;try(UpdatesStore store=new UpdatesStore(app)){store.markViewed(profile,Collections.singleton(video),true,System.currentTimeMillis());}changed();});}catch(RejectedExecutionException busy){Diagnostics.record("Viewed marker not queued: library worker busy");}
    }
    void setViewed(String profile,String video,boolean viewed)throws Exception{
        if(!profile.equals(app.sessions.profile()))throw new InterruptedException("Profile changed");
        try(UpdatesStore store=new UpdatesStore(app)){store.markViewed(profile,Collections.singleton(video),viewed,System.currentTimeMillis());}changed();
    }
    Map<String,Boolean> unread(String profile,Map<String,UpdatesStore.Channel> channels,LibraryStore library){
        Set<String> ids=new HashSet<>();for(UpdatesStore.Channel row:channels.values()){String id=SubscriptionUnread.latest(row.metadata);if(!id.isEmpty())ids.add(id);}
        Set<String> history=library.watchedVideos(ids);Map<String,Boolean> viewed;try(UpdatesStore store=new UpdatesStore(app)){viewed=store.viewed(profile,ids);}
        Map<String,Boolean> out=new HashMap<>();for(UpdatesStore.Channel row:channels.values())out.put(row.url,SubscriptionUnread.unread(SubscriptionUnread.latest(row.metadata),viewed,history));return out;
    }
    void markAllViewed(String selected,String profile,String source)throws Exception{
        if(!selected.equals(scope())||!profile.equals(app.sessions.profile()))throw new InterruptedException("Account or profile changed");
        try(UpdatesStore store=new UpdatesStore(app)){Set<String> ids=new HashSet<>();for(UpdatesStore.Channel row:store.channels(source).values()){String id=SubscriptionUnread.latest(row.metadata);if(!id.isEmpty())ids.add(id);}store.markViewed(profile,ids,true,System.currentTimeMillis());}changed();
    }
    Map<String,UpdatesStore.Channel> latest(String source){try(UpdatesStore store=new UpdatesStore(app)){return store.channels(source);}}
    void sort(List<LibraryStore.Subscription> subscriptions,Map<String,UpdatesStore.Channel> latest){if(!recent())return;subscriptions.sort((a,b)->{long at=latest.containsKey(a.url)?latest.get(a.url).latest:0,bt=latest.containsKey(b.url)?latest.get(b.url).latest:0;int comparison=Long.compare(bt,at);return comparison!=0?comparison:a.name.compareToIgnoreCase(b.name);});}
    private void notifyUploads(List<Video> rows,String profile){
        if(!permitted())return;NotificationManager manager=app.getSystemService(NotificationManager.class);manager.createNotificationChannel(new NotificationChannel(UPLOAD_CHANNEL,I18n.text(app,"Subscription notifications"),NotificationManager.IMPORTANCE_DEFAULT));
        Intent intent=new Intent(app,UpdatesActivity.class).putExtra("profile",profile).putExtra("upload",rows.get(0).json().toString());PendingIntent open=PendingIntent.getActivity(app,4110,intent,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        manager.notify("simpletoob-uploads",4110,new Notification.Builder(app,UPLOAD_CHANNEL).setSmallIcon(R.drawable.ic_notification_upload).setContentTitle(I18n.text(app,"New subscription videos")).setContentText(rows.get(0).title).setVisibility(Notification.VISIBILITY_PRIVATE).setNumber(rows.size()).setContentIntent(open).setAutoCancel(true).build());
    }
    private void notifyAccount(List<AccountNotice> rows,String profile,String revision){
        if(!permitted())return;NotificationManager manager=app.getSystemService(NotificationManager.class);manager.createNotificationChannel(new NotificationChannel(ACCOUNT_CHANNEL,I18n.text(app,"Account notifications"),NotificationManager.IMPORTANCE_DEFAULT));
        Intent intent=new Intent(app,UpdatesActivity.class).putExtra("profile",profile).putExtra("owner",app.sessions.owner()).putExtra("revision",revision).putExtra("notice",rows.get(0).id);PendingIntent open=PendingIntent.getActivity(app,4111,intent,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        manager.notify("simpletoob-account",4111,new Notification.Builder(app,ACCOUNT_CHANNEL).setSmallIcon(R.drawable.ic_notification_account).setContentTitle(I18n.text(app,"YouTube notifications")).setContentText(rows.get(0).title).setStyle(new Notification.BigTextStyle().bigText(rows.get(0).title)).setVisibility(Notification.VISIBILITY_PRIVATE).setNumber(rows.size()).setContentIntent(open).setAutoCancel(true).build());
    }
}
