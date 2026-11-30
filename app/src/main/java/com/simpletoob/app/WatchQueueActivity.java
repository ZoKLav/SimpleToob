package com.simpletoob.app;

import android.content.Intent;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import java.util.*;

/** Small native queue editor. Metadata and artwork are read only for visible rows. */
public final class WatchQueueActivity extends BaseActivity {
    private final List<Video> videos=new ArrayList<>();
    private WatchQueue queue;private String profile;
    private VideoCards rows;private VideoGrid list;private Button play,clear;private TextView status;
    static void open(BaseActivity activity){activity.startActivity(new Intent(activity,WatchQueueActivity.class));}
    static void add(BaseActivity activity,Video video){
        WatchQueue.Add result=activity.app.watchQueues.profile(activity.app.sessions.profile()).add(video);
        activity.toast(result==WatchQueue.Add.ADDED?"Added to watch queue":result==WatchQueue.Add.ALREADY_QUEUED?"Already in watch queue":"Watch queue is full (200 videos). Remove some videos first.");
    }
    static void play(BaseActivity activity,Video video){activity.startActivity(new Intent(activity,PlayerActivity.class).putExtra("video",video.json().toString()).putExtra("watch_queue",true).putExtra("play_queue",true).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP));}
    @Override public void onCreate(Bundle state){
        super.onCreate(state);profile=app.sessions.profile();queue=app.watchQueues.profile(profile);
        LinearLayout root=ui.column();ui.root(root);root.addView(ui.toolbar(tx("Watch queue"),this::finish));
        LinearLayout head=ui.column();ui.padded(head);head.addView(ui.note(tx("Temporary queue. Cleared when you close SimpleToob.")));
        LinearLayout actions=ui.row();play=ui.chip("play",tx("Play queue"),()->{if(!videos.isEmpty())play(this,videos.get(0));});clear=ui.chip("trash",tx("Clear queue"),()->{queue.clear();refresh();});actions.addView(play,new LinearLayout.LayoutParams(0,-2,1));actions.addView(clear,new LinearLayout.LayoutParams(0,-2,1));head.addView(actions);status=ui.note("");head.addView(status);root.addView(head);
        list=new VideoGrid(this);rows=new VideoCards(this,videos,this::options,false);rows.numbered=true;rows.current=queue::current;list.setAdapter(rows);list.setOnItemClickListener((parent,view,position,id)->play(this,videos.get(position)));list.setOnItemLongClickListener((parent,view,position,id)->{options(videos.get(position));return true;});root.addView(list,new LinearLayout.LayoutParams(-1,0,1));refresh();if(state!=null)list.position(state.getInt("queuePosition",0),state.getInt("queueOffset",0));
    }
    @Override protected void onResume(){super.onResume();if(recreationPending)return;if(!profile.equals(app.sessions.profile())){finish();return;}refresh();}
    @Override protected void onSaveInstanceState(Bundle state){super.onSaveInstanceState(state);state.putInt("queuePosition",list.anchorPosition());state.putInt("queueOffset",list.anchorOffset());}
    private void refresh(){int position=list.anchorPosition(),offset=list.anchorOffset();videos.clear();videos.addAll(queue.snapshot());rows.notifyDataSetChanged();list.position(position,offset);play.setEnabled(!videos.isEmpty());clear.setEnabled(!videos.isEmpty());status.setText(videos.isEmpty()?tx("Your watch queue is empty. Add videos from their three-dot menu."):String.format(AppLanguage.locale(this),tx("%1$s videos in watch queue"),videos.size()));}
    private void options(Video video){
        int position=-1;for(int i=0;i<videos.size();i++)if(videos.get(i).id.equals(video.id))position=i;
        List<String> actions=new ArrayList<>();actions.add("Play");if(position>0)actions.add("Move up");if(position>=0&&position+1<videos.size())actions.add("Move down");actions.add("Remove from queue");
        ui.dialog().setTitle(video.title).setItems(I18n.labels(this,actions.toArray(new String[0])),(dialog,which)->{if(!profile.equals(app.sessions.profile()))return;String action=actions.get(which);if(action.equals("Play"))play(this,video);else{if(action.equals("Move up"))queue.move(video.id,-1);else if(action.equals("Move down"))queue.move(video.id,1);else queue.remove(video.id);refresh();}}).show();
    }
}
