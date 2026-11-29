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
    private BaseAdapter rows;private Button play,clear;private TextView status;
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
        ListView list=ui.list();list.setDivider(null);rows=new BaseAdapter(){
            public int getCount(){return videos.size();}public Video getItem(int position){return videos.get(position);}public long getItemId(int position){return position;}
            public View getView(int position,View recycled,ViewGroup parent){
                LinearLayout row;Holder holder;
                if(recycled==null){row=ui.row();row.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);row.setPadding(ui.dp(16),ui.dp(8),ui.dp(8),ui.dp(8));ui.cardRow(row);holder=new Holder();holder.art=new ImageView(WatchQueueActivity.this);holder.art.setScaleType(ImageView.ScaleType.CENTER_CROP);ui.artwork(holder.art,ui.square?0:8);row.addView(holder.art,new LinearLayout.LayoutParams(ui.dp(96),ui.dp(54)));LinearLayout labels=ui.column();labels.setPadding(ui.dp(12),0,ui.dp(4),0);holder.title=ui.text("",14,ui.text);holder.title.setMaxLines(2);holder.title.setEllipsize(android.text.TextUtils.TruncateAt.END);labels.addView(holder.title);holder.channel=ui.text("",12,ui.muted);holder.channel.setMaxLines(1);holder.channel.setEllipsize(android.text.TextUtils.TruncateAt.END);labels.addView(holder.channel);row.addView(labels,new LinearLayout.LayoutParams(0,-2,1));holder.menu=ui.icon("more",tx("Video options"),()->{});row.addView(holder.menu);row.setTag(holder);}else{row=(LinearLayout)recycled;holder=(Holder)row.getTag();}
                Video video=getItem(position);holder.title.setText((position+1)+". "+video.title);holder.channel.setText(video.channel);ui.leadingIcon(holder.title,video.id.equals(queue.current())?"play":null,ui.accent,14);holder.menu.setOnClickListener(view->options(video));app.thumbnails.load(video.thumbnail,holder.art);return row;
            }
        };list.setAdapter(rows);list.setOnItemClickListener((parent,view,position,id)->play(this,videos.get(position)));list.setOnItemLongClickListener((parent,view,position,id)->{options(videos.get(position));return true;});root.addView(list,new LinearLayout.LayoutParams(-1,0,1));refresh();
    }
    @Override protected void onResume(){super.onResume();if(!profile.equals(app.sessions.profile())){finish();return;}refresh();}
    private void refresh(){videos.clear();videos.addAll(queue.snapshot());rows.notifyDataSetChanged();play.setEnabled(!videos.isEmpty());clear.setEnabled(!videos.isEmpty());status.setText(videos.isEmpty()?tx("Your watch queue is empty. Add videos from their three-dot menu."):String.format(AppLanguage.locale(this),tx("%1$s videos in watch queue"),videos.size()));}
    private void options(Video video){
        int position=-1;for(int i=0;i<videos.size();i++)if(videos.get(i).id.equals(video.id))position=i;
        List<String> actions=new ArrayList<>();actions.add("Play");if(position>0)actions.add("Move up");if(position>=0&&position+1<videos.size())actions.add("Move down");actions.add("Remove from queue");
        ui.dialog().setTitle(video.title).setItems(I18n.labels(this,actions.toArray(new String[0])),(dialog,which)->{if(!profile.equals(app.sessions.profile()))return;String action=actions.get(which);if(action.equals("Play"))play(this,video);else{if(action.equals("Move up"))queue.move(video.id,-1);else if(action.equals("Move down"))queue.move(video.id,1);else queue.remove(video.id);refresh();}}).show();
    }
    private static final class Holder {ImageView art;TextView title,channel;ImageButton menu;}
}
