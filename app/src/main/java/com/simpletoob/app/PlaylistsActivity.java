package com.simpletoob.app;
import android.app.AlertDialog;
import android.content.*;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import org.json.JSONArray;
import java.net.URI;
import java.net.URLDecoder;
import java.util.*;
import java.util.concurrent.Future;
public final class PlaylistsActivity extends BaseActivity {
    private android.window.OnBackInvokedCallback systemBack;
    private String downloadLocal="",downloadRemote="";
    private Button playAllButton,loadMoreButton;
    private Future<?> remoteRequest;
    private boolean remoteLoading,preparingPlayback;
    private VideoGrid videoGrid;private String renderedPlaylist="";private boolean resumed;
    private LinearLayout root,body;private String local="",remote="",next="",title="Playlists";private List<Video> videos=new ArrayList<>();private LibraryStore library;private int generation;
    @Override public void onCreate(Bundle b){super.onCreate(b);if(b!=null){downloadLocal=b.getString("downloadLocal","");downloadRemote=b.getString("downloadRemote","");}if(android.os.Build.VERSION.SDK_INT>=33){systemBack=this::onBackPressed;getOnBackInvokedDispatcher().registerOnBackInvokedCallback(android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT,systemBack);}library=app.library;root=ui.column();ui.root(root);root.addView(ui.toolbar(tr(R.string.ui_playlists_77b69f),this::onBackPressed));body=ui.column();root.addView(body,new LinearLayout.LayoutParams(-1,0,1));Object retained=getLastNonConfigurationInstance();if(retained instanceof PlaylistSnapshot&&((PlaylistSnapshot)retained).scope.equals(app.home.scope())){PlaylistSnapshot saved=(PlaylistSnapshot)retained;local=saved.local;remote=saved.remote;next=saved.next;title=saved.title;videos=new ArrayList<>(saved.videos);render();videoGrid.position(saved.position,saved.offset);return;}String link=b==null?getIntent().getStringExtra("url"):b.getString("remote","");String restored=b==null?"":b.getString("local","");if(!restored.isEmpty())openLocal(restored,b.getString("title","Playlist"));else if(link!=null&&!link.isEmpty())openRemote(link,false);else list();}
    @Override protected void onImportsChanged(){if(body==null||!remote.isEmpty())return;if(local.isEmpty())list();else openLocal(local,title);}
    @Override protected void onResume(){super.onResume();if(recreationPending)return;if(library!=app.library){library=app.library;generation++;local="";remote="";list();}else if(resumed&&body!=null&&remote.isEmpty()){if(local.isEmpty())list();else openLocal(local,title);}resumed=true;}
    @Override public Object onRetainNonConfigurationInstance(){return videoGrid==null||videos.isEmpty()?null:new PlaylistSnapshot(app.home.scope(),local,remote,next,title,videos,videoGrid.anchorPosition(),videoGrid.anchorOffset());}
    private static final class PlaylistSnapshot {final String scope,local,remote,next,title;final List<Video> videos;final int position,offset;PlaylistSnapshot(String scope,String local,String remote,String next,String title,List<Video> videos,int position,int offset){this.scope=scope;this.local=local;this.remote=remote;this.next=next;this.title=title;this.videos=new ArrayList<>(videos);this.position=position;this.offset=offset;}}
    @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putString("downloadLocal",downloadLocal);b.putString("downloadRemote",downloadRemote);b.putString("local",local);b.putString("remote",remote);b.putString("title",title);}
    @Override public void onBackPressed(){if(!local.isEmpty()||!remote.isEmpty())list();else super.onBackPressed();}
    @Override protected void onDestroy(){if(android.os.Build.VERSION.SDK_INT>=33&&systemBack!=null)getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback(systemBack);super.onDestroy();}
    private void list(){cancelRemoteRequest();playAllButton=null;loadMoreButton=null;videoGrid=null;renderedPlaylist="";int token=++generation;local="";remote="";body.removeAllViews();LinearLayout actions=ui.column();ui.padded(actions);actions.addView(ui.chip("library",tr(R.string.ui_create_playlist_62c988),this::createPlaylist));ui.space(actions,12);actions.addView(ui.item("link",tr(R.string.ui_open_playlist_link_0e8cd6),tr(R.string.ui_browse_a_public_youtube_playlist_062db8),()->name(tr(R.string.ui_playlist_url_f6c539),u->openRemote(u,false))));actions.addView(ui.item("refresh",tr(R.string.ui_import_youtube_playlists_71d725),app.imports.status(),()->{if(app.sessions.present())app.imports.start(false,true,null);else WebSessionActivity.signIn(this);}));actions.addView(ui.item("settings",tr(R.string.ui_import_schedule_731452),tr(R.string.ui_automatic_refresh_and_import_behavior_5f222e),()->startActivity(new Intent(this,ImportSettingsActivity.class))));ui.divider(actions);actions.addView(ui.note(tr(R.string.ui_on_this_device_hold_a_playlist_to_edit_b152dc)));body.addView(actions);List<LibraryStore.LocalPlaylist> entries=new ArrayList<>();ListView list=ui.list();list.setDivider(null);BaseAdapter adapter=new BaseAdapter(){public int getCount(){return entries.size();}public Object getItem(int p){return entries.get(p);}public long getItemId(int p){return p;}public android.view.View getView(int p,android.view.View old,android.view.ViewGroup parent){TextView text=old instanceof TextView?(TextView)old:ui.text("",15,ui.text);LibraryStore.LocalPlaylist row=entries.get(p);text.setPadding(ui.dp(20),ui.dp(14),ui.dp(20),ui.dp(14));text.setText(tr(R.string.ui_1_s_2_s_videos_3_s_9f709d, row.name, row.size, (row.remote.isEmpty()?tr(R.string.ui_local_316699):tr(R.string.ui_youtube_1_s_fe214a, (row.edited?tr(R.string.ui_local_edits_kept_29e455):"")))));return text;}};list.setAdapter(adapter);list.setOnItemClickListener((parent,v,i,id)->openLocal(entries.get(i).id,entries.get(i).name));list.setOnItemLongClickListener((parent,v,i,id)->{edit(entries.get(i));return true;});body.addView(list,new LinearLayout.LayoutParams(-1,0,1));work(app.disk,()->library.playlists(app.imports.collectionOwner()),result->{if(token!=generation)return;entries.addAll(result);adapter.notifyDataSetChanged();if(result.isEmpty())actions.addView(ui.note(tr(R.string.ui_no_playlists_yet_create_one_or_import_from_youtu_ca4ae3)));},this::error);}
    private void edit(LibraryStore.LocalPlaylist p){ui.dialog().setTitle(p.name).setItems(p.remote.isEmpty()?new String[]{"Rename","Delete"}:new String[]{"Rename","Delete","Allow refresh from YouTube"},(d,i)->{if(i==0)name(tr(R.string.ui_new_name_9e627c),n->work(app.disk,()->{library.renamePlaylist(p.id,n);return true;},r->list(),this::error));else if(i==2)ui.dialog().setTitle(tr(R.string.ui_replace_local_edits_on_the_next_import_1d57a7)).setMessage(tr(R.string.ui_youtube_s_version_will_replace_the_edited_local__e7af6f)).setNegativeButton(tr(R.string.ui_cancel_77dfd2),null).setPositiveButton(tr(R.string.ui_allow_refresh_1f344b),(x,j)->work(app.disk,()->{library.allowRemoteRefresh(p.id);return true;},r->list(),this::error)).show();else ui.dialog().setTitle(tr(R.string.ui_delete_this_local_playlist_d9202d)).setNegativeButton(tr(R.string.ui_cancel_77dfd2),null).setPositiveButton(tr(R.string.ui_delete_f6fdbe),(x,j)->work(app.disk,()->{library.deletePlaylist(p.id);return true;},r->list(),this::error)).show();}).show();}
    private void openLocal(String id,String name){int token=++generation;local=id;remote="";title=name;work(app.disk,()->library.playlistVideos(id),rows->{if(token!=generation)return;videos=rows;render();},this::error);}
    public static String playlistUrl(String input){try{URI u=URI.create(input);String h=u.getHost();if(!WebJson.youtube(input)||h==null||u.getRawQuery()==null)return null;for(String p:u.getRawQuery().split("&")){String[] v=p.split("=",2);if(v.length==2&&v[0].equals("list")){String id=URLDecoder.decode(v[1],"UTF-8");if(YoutubeWebClient.validPlaylist(id))return "https://www.youtube.com/playlist?list="+id;}}}catch(Exception ignored){}return null;}
    private void openRemote(String link,boolean more){
        if(remoteLoading)return;
        String url=playlistUrl(link);
        if(url==null){error(tr(R.string.ui_enter_a_valid_youtube_playlist_url_512231));return;}
        remote=url;
        local="";
        String page=more?next:"";
        int token=++generation;
        YoutubeWebClient client=playlistClient();
        setRemoteLoading(true);
        remoteRequest=work(client==null?app.network:app.account,()->remotePage(url,page,client),result->{
            if(token!=generation)return;
            setRemoteLoading(false);
            if(!more)videos=new ArrayList<>();
            videos.addAll(result.page.videos);
            next=result.page.next;
            if(!more)title=result.title;
            render();
        },message->remoteError(token,message));
    }
    private YoutubeWebClient playlistClient(){
        return app.sessions.present()?new YoutubeWebClient(app.sessions,app.prefs)
                .pin(app.sessions.profile(),app.sessions.revision()):null;
    }
    private YoutubeRepository.PlaylistResult remotePage(String url,String page,YoutubeWebClient client)throws Exception{
        return client==null?app.youtube.playlist(url,page):client.playlist(url.substring(url.indexOf("list=")+5),page);
    }
    private void setRemoteLoading(boolean loading){
        remoteLoading=loading;
        if(!loading){
            remoteRequest=null;
            preparingPlayback=false;
        }
        updatePlaybackButtons();
    }
    private void updatePlaybackButtons(){
        if(playAllButton!=null){
            boolean hasVideos=!videos.isEmpty()||(!remote.isEmpty()&&!next.isEmpty());
            playAllButton.setEnabled(!remoteLoading&&hasVideos);
            playAllButton.setText(tr(remoteLoading?R.string.ui_loading_playlist_0f0b75:R.string.ui_play_all_ebb2ff));
        }
        if(loadMoreButton!=null)loadMoreButton.setEnabled(!remoteLoading);
    }
    private void cancelRemoteRequest(){
        if(remoteRequest!=null)remoteRequest.cancel(true);
        setRemoteLoading(false);
    }
    private void remoteError(int token,String message){
        if(token!=generation)return;
        setRemoteLoading(false);
        error(message);
    }
    @Override protected void onPause(){
        if(preparingPlayback){
            generation++;
            cancelRemoteRequest();
        }
        super.onPause();
    }
    private void render(){
        String identity=local+"|"+remote;
        boolean keepPosition=videoGrid!=null&&identity.equals(renderedPlaylist);
        int position=keepPosition?videoGrid.anchorPosition():0;
        int offset=keepPosition?videoGrid.anchorOffset():0;
        renderedPlaylist=identity;
        body.removeAllViews();
        LinearLayout head=ui.column();
        ui.padded(head);
        head.addView(ui.heading(title,24));
        LinearLayout buttons=ui.row();
        playAllButton=ui.chip("play",tr(R.string.ui_play_all_ebb2ff),()->play(0));
        ui.addChip(buttons,playAllButton);
        ui.addChip(buttons,ui.quiet(tr(R.string.ui_playlists_71f0f9),this::list));
        if(!local.isEmpty()){
            ui.addChip(buttons,ui.chip("music",tr(R.string.ui_audio_acdac2),
                    ()->startActivity(AudioPanel.intent(this).putExtra("local_playlist",local))));
        }
        if(!remote.isEmpty()){
            ui.addChip(buttons,ui.icon("save",tr(R.string.ui_save_loaded_videos_to_a_local_playlist_33e342),
                    ()->name(tr(R.string.ui_local_playlist_name_e2612f),n->{
                        List<Video> snapshot=new ArrayList<>(videos);
                        work(app.disk,()->{
                            String id=library.createPlaylist(n);
                            for(Video v:snapshot)library.addToPlaylist(id,v);
                            return id;
                        },id->toast(tr(R.string.ui_loaded_videos_copied_locally_17e660)),this::error);
                    })));
        }
        ui.addChip(buttons,ui.chip("download",tx("Download playlist"),this::downloadPlaylist));
        HorizontalScrollView actionsScroll=ui.horizontalScroll();
        actionsScroll.setHorizontalScrollBarEnabled(false);
        actionsScroll.addView(buttons);
        head.addView(actionsScroll);
        body.addView(head);

        VideoGrid list=new VideoGrid(this);
        videoGrid=list;
        list.setAdapter(new VideoCards(this,videos,this::videoOptions,true));
        list.position(position,offset);
        list.setOnItemClickListener((parent,view,index,id)->play(index));
        list.setOnItemLongClickListener((parent,view,index,id)->{videoOptions(videos.get(index));return true;});
        body.addView(list,new LinearLayout.LayoutParams(-1,0,1));
        loadMoreButton=null;
        if(!remote.isEmpty()&&!next.isEmpty()){
            loadMoreButton=ui.button(tr(R.string.ui_load_more_dfe60c),false,()->openRemote(remote,true));
            body.addView(loadMoreButton);
        }
        updatePlaybackButtons();
    }
    private void videoOptions(Video item){String selectedList=local,selectedTitle=title;String[] actions=local.isEmpty()?new String[]{"Add to queue"}:new String[]{"Add to queue","Move up","Move down","Remove"};
        ui.dialog().setTitle(item.title).setItems(I18n.labels(this,actions),(dialog,index)->{if(index==0){WatchQueueActivity.add(this,item);return;}work(app.disk,()->{if(index==3)library.removeFromPlaylist(selectedList,item.id);else library.movePlaylistItem(selectedList,item.id,index==1?-1:1);return true;},result->{if(local.equals(selectedList))openLocal(selectedList,selectedTitle);},this::error);}).show();
    }
    private void downloadPlaylist(){if(videos.isEmpty())return;ui.dialog().setTitle(tx("Download playlist")).setMessage(tx("Queue up to 500 videos as MP4 files in a folder you choose. Unavailable videos fail individually; other downloads continue.")).setNegativeButton(tx("Cancel"),null).setPositiveButton(tx("Choose folder"),(d,i)->{downloadLocal=local;downloadRemote=remote;Intent pick=new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);startActivityForResult(pick,42);}).show();}
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request!=42||result!=RESULT_OK||data==null||data.getData()==null)return;android.net.Uri tree=data.getData();try{getContentResolver().takePersistableUriPermission(tree,data.getFlags()&(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION));}catch(SecurityException e){error(tx("Persistent folder access is required to resume downloads."));return;}String list=downloadLocal,remoteUrl=downloadRemote,profile=app.sessions.profile(),revision=app.sessions.revision();LibraryStore source=library;YoutubeWebClient client=app.sessions.present()?new YoutubeWebClient(app.sessions,app.prefs).pin(profile,revision):null;
        work(app.importReads,()->{List<Video> rows;if(!list.isEmpty())rows=source.playlistVideos(list);else{rows=new ArrayList<>();String page="";int pages=0;Set<String> tokens=new HashSet<>();do{if(++pages>100)throw new java.io.IOException("Playlist page limit reached");if(Thread.currentThread().isInterrupted())throw new java.io.InterruptedIOException();YoutubeRepository.PlaylistResult response=client==null?app.youtube.playlist(remoteUrl,page):client.playlist(remoteUrl.substring(remoteUrl.indexOf("list=")+5),page);rows.addAll(response.page.videos);page=response.page.next;if(rows.size()>DownloadStore.LIMIT||!page.isEmpty()&&!tokens.add(page))throw new java.io.IOException("Playlist exceeds download limit or repeated a page");}while(!page.isEmpty());}if(!profile.equals(app.sessions.profile()))throw new java.io.IOException("Profile changed");try(DownloadStore store=new DownloadStore(this)){store.enqueue(profile,rows,"",tree.toString(),"","");}return true;},r->{startForegroundService(new Intent(this,DownloadService.class).setAction("enqueue_playlist").putExtra("profile",profile));startActivity(new Intent(this,DownloadsActivity.class));},this::error);
    }
    private void play(int index){
        if(remoteLoading)return;
        if(!local.isEmpty()){
            if(index<videos.size())startActivity(playlistPlayer(videos.get(index)).putExtra("local_playlist",local));
            return;
        }
        if(next.isEmpty()){
            playRemote(videos,index);
            return;
        }

        String url=remote,page=next,scope=app.home.scope();
        List<Video> loaded=new ArrayList<>(videos);
        YoutubeWebClient client=playlistClient();
        int token=++generation;
        preparingPlayback=true;
        setRemoteLoading(true);
        remoteRequest=work(client==null?app.network:app.account,()->{
            Set<String> requestedPages=new HashSet<>();
            String cursor=page;
            while(!cursor.isEmpty()){
                if(Thread.currentThread().isInterrupted())throw new java.io.InterruptedIOException();
                if(requestedPages.size()>=100||!requestedPages.add(cursor))
                    throw new YoutubeRepository.ApiException("Couldn't complete that action. Please retry.");
                YoutubeRepository.Page result=remotePage(url,cursor,client).page;
                loaded.addAll(result.videos);
                cursor=result.next;
            }
            return loaded;
        },rows->{
            if(token!=generation)return;
            setRemoteLoading(false);
            if(!scope.equals(app.home.scope()))return;
            videos=rows;
            next="";
            render();
            if(rows.isEmpty())toast(tr(R.string.ui_this_playlist_is_empty_4c4846));
            else playRemote(rows,index);
        },message->remoteError(token,message));
    }
    private Intent playlistPlayer(Video video){
        return new Intent(this,PlayerActivity.class).putExtra("video",video.json().toString())
                .putExtra("play_playlist",true);
    }
    private void playRemote(List<Video> rows,int index){
        if(index>=rows.size())return;
        JSONArray queue=new JSONArray();
        for(Video row:rows)queue.put(row.id);
        startActivity(playlistPlayer(rows.get(index)).putExtra("queue",queue.toString()).putExtra("queue_index",index));
    }
    private void createPlaylist(){if(!app.sessions.present()){name(tr(R.string.ui_playlist_name_544f75),n->work(app.disk,()->library.createPlaylist(n),id->list(),this::error));return;}ui.dialog().setTitle(tr(R.string.ui_create_playlist_62c988)).setItems(new String[]{tr(R.string.ui_on_this_device_a7f962),tr(R.string.ui_on_youtube_9114a8)},(d,i)->name(tr(R.string.ui_playlist_name_544f75),n->{if(i==0)work(app.disk,()->library.createPlaylist(n),id->list(),this::error);else{String profile=app.sessions.profile(),revision=app.sessions.revision();work(app.account,()->new YoutubeWebClient(app.sessions,app.prefs).pin(profile,revision).createPlaylist(n),entry->{toast(tr(R.string.ui_youtube_playlist_created_9d1e2a));if(profile.equals(app.sessions.profile())&&revision.equals(app.sessions.revision()))app.imports.start(false,true,null);},this::error);}})).show();}
    private void name(String title,java.util.function.Consumer<String> callback){EditText e=ui.input(title);AlertDialog d=ui.dialog().setTitle(title).setView(e).setNegativeButton(tr(R.string.ui_cancel_77dfd2),null).setPositiveButton(tr(R.string.ui_continue_2e0262),null).create();d.setOnShowListener(x->d.getButton(-1).setOnClickListener(v->{String value=e.getText().toString().trim();if(value.isEmpty()){e.setError(tr(R.string.ui_enter_a_value_cd8763));return;}d.dismiss();callback.accept(value);}));d.show();}
}
