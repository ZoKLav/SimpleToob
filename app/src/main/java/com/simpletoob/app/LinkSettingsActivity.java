package com.simpletoob.app;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.verify.domain.DomainVerificationManager;
import android.content.pm.verify.domain.DomainVerificationUserState;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.LinkedHashMap;
import java.util.Map;

/** Android owns link approval; this screen reports its real state and opens its controls. */
public final class LinkSettingsActivity extends BaseActivity {
    private final Map<String,TextView> domains=new LinkedHashMap<>();
    private TextView status;
    private ScrollView scroll;
    private int generation;

    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        LinearLayout root=ui.column();ui.root(root);root.addView(ui.toolbar(tx("Open YouTube links"),this::finish));
        scroll=new ScrollView(this);LinearLayout panel=ui.column();panel.setPadding(ui.dp(20),ui.dp(12),ui.dp(20),ui.dp(20));scroll.addView(panel);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        panel.addView(ui.note(tx("Choose which YouTube links open in SimpleToob.")));
        panel.addView(ui.note(tx("Android requires your approval before SimpleToob can open these website links.")));
        panel.addView(ui.actionButton("link",tx("Android link settings"),true,this::openAndroidSettings));
        panel.addView(ui.note(tx(Build.VERSION.SDK_INT>=31?"Enable Open supported links, then select the YouTube domains.":"Clear any existing YouTube default, then choose SimpleToob when opening a link.")));
        status=ui.note("");status.setAccessibilityLiveRegion(android.view.View.ACCESSIBILITY_LIVE_REGION_POLITE);panel.addView(status);
        for(String host:YoutubeLinks.HOSTS){
            panel.addView(ui.heading(host,16));TextView label=ui.note("");label.setTag(host);panel.addView(label);domains.put(host,label);ui.divider(panel);
        }
        panel.addView(ui.note(tx("If links still open in YouTube, turn off Open supported links for the YouTube app.")));
        panel.addView(ui.note(tx("An app's built-in browser may keep links inside that app. Use its Open in browser or Share action to hand the link to Android.")));
        if(state!=null)ui.restoreScroll(scroll,state.getInt("linkScroll",0));
    }
    @Override protected void onResume(){
        super.onResume();if(recreationPending)return;int request=++generation;
        if(Build.VERSION.SDK_INT<31){show(null);return;}
        work(app.disk,()->Api31.read(this),snapshot->{if(request==generation)show(snapshot);},failure->{if(request==generation)show(null);});
    }
    @Override protected void onPause(){generation++;super.onPause();}
    @Override protected void onSaveInstanceState(Bundle state){super.onSaveInstanceState(state);state.putInt("linkScroll",scroll.getScrollY());}
    private void show(Snapshot snapshot){
        status.setText(tx(snapshot==null?Build.VERSION.SDK_INT<31?"Check link defaults in Android settings.":"Couldn't read Android link settings.":snapshot.allowed?"Choose which YouTube links open in SimpleToob.":"Link opening disabled"));
        for(Map.Entry<String,TextView> row:domains.entrySet()){
            String label=snapshot==null?"Check link defaults in Android settings.":!snapshot.allowed?"Link opening disabled":Boolean.TRUE.equals(snapshot.selected.get(row.getKey()))?"Opens in SimpleToob":"Not selected";
            row.getValue().setText(tx(label));
        }
    }
    private void openAndroidSettings(){
        Uri appUri=Uri.parse("package:"+getPackageName());
        if(Build.VERSION.SDK_INT>=31)try{startActivity(new Intent(Settings.ACTION_APP_OPEN_BY_DEFAULT_SETTINGS,appUri));return;}catch(ActivityNotFoundException|SecurityException ignored){}
        try{startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,appUri));}catch(ActivityNotFoundException|SecurityException unavailable){toast("Couldn't open Android settings.");}
    }
    private static final class Snapshot {
        final boolean allowed;final Map<String,Boolean> selected;
        Snapshot(boolean allowed,Map<String,Boolean> selected){this.allowed=allowed;this.selected=selected;}
    }
    @android.annotation.TargetApi(31)
    private static final class Api31 {
        static Snapshot read(Context context)throws Exception{
            DomainVerificationManager manager=context.getSystemService(DomainVerificationManager.class);
            DomainVerificationUserState state=manager==null?null:manager.getDomainVerificationUserState(context.getPackageName());
            if(state==null)return null;
            Map<String,Boolean> selected=new LinkedHashMap<>();
            for(Map.Entry<String,Integer> host:state.getHostToStateMap().entrySet())selected.put(host.getKey(),host.getValue()==DomainVerificationUserState.DOMAIN_STATE_SELECTED||host.getValue()==DomainVerificationUserState.DOMAIN_STATE_VERIFIED);
            return new Snapshot(state.isLinkHandlingAllowed(),selected);
        }
    }
}
