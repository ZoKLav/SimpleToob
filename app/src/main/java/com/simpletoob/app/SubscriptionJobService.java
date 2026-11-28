package com.simpletoob.app;
import android.app.job.*;
import java.util.concurrent.Future;
/** One persisted job for public uploads and the selected account's bell inbox. */
public final class SubscriptionJobService extends JobService {
    private Future<?> task;private JobParameters active;
    static String key(SimpleToobApp app){return "subscription_notifications."+app.sessions.profile();}
    static void configure(SimpleToobApp app){if(app.updates!=null)app.updates.configure();}
    @Override public boolean onStartJob(JobParameters job){SimpleToobApp app=(SimpleToobApp)getApplication();if(!app.updates.scope().equals(job.getExtras().getString("scope"))){app.updates.configure();return false;}active=job;task=app.updates.checkNow(false,false,()->{if(active==job){active=null;jobFinished(job,false);}});if(task==null){active=null;return false;}return true;}
    @Override public boolean onStopJob(JobParameters job){if(active==job){active=null;if(task!=null)task.cancel(true);}return true;}
    @Override public void onDestroy(){active=null;if(task!=null)task.cancel(true);super.onDestroy();}
}
