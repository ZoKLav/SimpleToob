package com.simpletoob.app;
import android.app.*;
import android.content.*;
import android.os.Bundle;
import android.widget.*;
import android.content.pm.PackageManager;
import java.util.*;
public final class UpdatesSettingsActivity extends BaseActivity {
    private LinearLayout panel;private String permissionKey="";private final Runnable listener=this::show;
    @Override public void onCreate(Bundle state){super.onCreate(state);if(state!=null)permissionKey=state.getString("permissionKey","");LinearLayout root=ui.column();ui.root(root);root.addView(ui.toolbar(tx("Notifications and updates"),this::finish));ScrollView scroll=new ScrollView(this);panel=ui.column();ui.padded(panel);scroll.addView(panel);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));show();}
    @Override protected void onResume(){super.onResume();app.updates.listen(listener);show();}
    @Override protected void onPause(){app.updates.unlisten(listener);super.onPause();}
    @Override protected void onSaveInstanceState(Bundle state){super.onSaveInstanceState(state);state.putString("permissionKey",permissionKey);}
    private void show(){if(panel==null||isFinishing())return;panel.removeAllViews();panel.addView(ui.heading(tx("Notifications and updates"),23));panel.addView(ui.note(tx("Upload alerts work without an account. Account alerts include comments and replies supplied by your YouTube notification inbox.")));
        toggle(tx("New upload notifications"),tx("Read subscription channel pages in the background. No account is needed; the first successful check establishes a quiet baseline."),app.updates.uploadKey(),true);
        toggle(tx("Comment and account notifications"),tx("Requires sign-in. Includes replies, comments and other alerts YouTube supplies."),app.updates.accountKey(),true);
        toggle(tx("Sort subscriptions by latest upload"),tx("Newest known upload first. Channels without cached dates stay at the bottom."),app.updates.sortKey(),false);
        String[] intervals={"15 minutes","30 minutes","60 minutes","120 minutes","6 hours","12 hours","24 hours"};int selected=0;for(int i=0;i<UpdatesSchedule.MINUTES.length;i++)if(UpdatesSchedule.MINUTES[i]==app.updates.minutes())selected=i;
        ui.space(panel,14);Button interval=ui.quiet(tx("Check interval")+": "+tx(intervals[selected]),()->new AlertDialog.Builder(this).setTitle(tx("Check interval")).setItems(I18n.labels(this,intervals),(dialog,index)->{app.prefs.put("updates_minutes."+app.sessions.profile(),UpdatesSchedule.MINUTES[index]);app.updates.configure();show();}).show());panel.addView(interval);
        panel.addView(ui.note(tx("The default is every 6 hours. Check now checks the full list immediately.")));
        if(!app.updates.permitted())panel.addView(ui.note(tx("Android notifications are blocked. Enable permission in Android settings to receive alerts.")));
        if(app.updates.uploads()&&app.updates.channelBlocked(UpdatesManager.UPLOAD_CHANNEL)||app.updates.accountAlerts()&&app.updates.channelBlocked(UpdatesManager.ACCOUNT_CHANNEL))panel.addView(ui.note(tx("A notification channel is blocked in Android settings.")));
        panel.addView(ui.quiet(tx("Android notification settings"),()->startActivity(new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,getPackageName()))));
        panel.addView(ui.quiet(tx("Open notification inbox"),()->startActivity(new Intent(this,UpdatesActivity.class))));
        Button check=ui.button(tx("Check now"),true,()->{app.updates.checkNow(true,true,null);show();});check.setEnabled(!app.updates.running());panel.addView(check);panel.addView(ui.note(app.updates.displayStatus(this)));String failure=app.updates.failureDetail(this);if(!failure.isEmpty())panel.addView(ui.note(failure));String account=app.updates.accountDetail(this);if(!account.isEmpty())panel.addView(ui.note(account));
        long last=app.prefs.data.getLong("updates_last."+app.sessions.profile(),0);if(last>0)panel.addView(ui.note(tx("Last attempt")+": "+java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT,java.text.DateFormat.SHORT,AppLanguage.locale(this)).format(new Date(last))));
        panel.addView(ui.note(tx("All subscription channels are checked with at most two page requests at a time. Completed results are saved if Android pauses the job. Background delivery can be delayed by Android or the connection.")));
        if(!app.sessions.present())panel.addView(ui.quiet(tx("Sign in to YouTube"),()->WebSessionActivity.signIn(this)));
    }
    private void toggle(String title,String note,String key,boolean permission){LinearLayout row=ui.row(),labels=ui.column();labels.addView(ui.heading(title,16));labels.addView(ui.note(note));row.addView(labels,new LinearLayout.LayoutParams(0,-2,1));Switch control=new Switch(this);control.setContentDescription(title);control.setChecked(app.prefs.flag(key,false));row.addView(control);control.setOnCheckedChangeListener((view,on)->{app.prefs.put(key,on);if(on&&permission&&android.os.Build.VERSION.SDK_INT>=33&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=PackageManager.PERMISSION_GRANTED){permissionKey=key;requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},55);}else{app.updates.configure();if(on)app.updates.checkNow(true,true,null);}show();});panel.addView(row);ui.divider(panel);}
    @Override public void onRequestPermissionsResult(int code,String[] permissions,int[] grants){super.onRequestPermissionsResult(code,permissions,grants);if(code==55){if(grants.length==0||grants[0]!=PackageManager.PERMISSION_GRANTED){if(!permissionKey.isEmpty())app.prefs.put(permissionKey,false);}permissionKey="";app.updates.configure();if(app.updates.permitted())app.updates.checkNow(true,true,null);show();}}
}
