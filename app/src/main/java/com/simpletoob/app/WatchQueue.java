package com.simpletoob.app;

import java.util.*;

/** Bounded, memory-only queue. No database, preferences, or saved-state serialization. */
final class WatchQueue {
    static final int CAPACITY=200;
    enum Add { ADDED,ALREADY_QUEUED,FULL }
    private final List<Video> videos=new ArrayList<>();
    private String current="";
    synchronized Add add(Video video){
        if(index(video.id)>=0)return Add.ALREADY_QUEUED;
        if(videos.size()>=CAPACITY)return Add.FULL;
        videos.add(compact(video));return Add.ADDED;
    }
    /** Move an already-queued channel batch to the end so its upload order stays intact. */
    synchronized boolean appendChannel(List<Video> batch){
        LinkedHashMap<String,Video> unique=new LinkedHashMap<>();
        for(Video video:batch){if(video!=null)unique.putIfAbsent(video.id,video);if(unique.size()>=ChannelQueueLoader.LIMIT)break;}
        if(unique.isEmpty())return false;
        int extra=0;for(String id:unique.keySet())if(index(id)<0)extra++;
        if(videos.size()+extra>CAPACITY)return false;
        videos.removeIf(video->unique.containsKey(video.id));
        for(Video video:unique.values())videos.add(compact(video));return true;
    }
    synchronized List<Video> snapshot(){return new ArrayList<>(videos);}
    synchronized int size(){return videos.size();}
    synchronized boolean contains(String id){return index(id)>=0;}
    synchronized void update(Video video){int at=index(video.id);if(at>=0)videos.set(at,compact(video));}
    synchronized Video next(String id,int direction){int at=index(id),target=at<0?(direction>0?0:-1):at+(direction>0?1:-1);return target>=0&&target<videos.size()?videos.get(target):null;}
    synchronized void select(String id){current=index(id)>=0?id:"";}
    synchronized String current(){return current;}
    synchronized boolean remove(String id){int at=index(id);if(at<0)return false;videos.remove(at);if(current.equals(id))current="";return true;}
    synchronized boolean move(String id,int direction){int at=index(id),to=at+(direction>0?1:-1);if(at<0||to<0||to>=videos.size())return false;Collections.swap(videos,at,to);return true;}
    synchronized void clear(){videos.clear();current="";}
    private int index(String id){for(int at=0;at<videos.size();at++)if(videos.get(at).id.equals(id))return at;return -1;}
    private static Video compact(Video v){return new Video(v.id,v.title,v.channel,v.channelId,v.thumbnail,"",v.published,v.duration).withAvatar(v.channelAvatar).withStats(v.viewCount,v.viewText,v.uploadDate);}
}

/** Local profiles have separate queues; finishing or replacing the app task discards all of them. */
final class WatchQueues {
    private final Map<String,WatchQueue> profiles=new HashMap<>();
    private int task=-1;
    synchronized WatchQueue profile(String profile){return profiles.computeIfAbsent(profile,key->new WatchQueue());}
    synchronized void enterTask(int id){if(task!=-1&&task!=id)clear();task=id;}
    synchronized void finishTask(int id){if(task==id){clear();task=-1;}}
    synchronized void clear(){for(WatchQueue queue:profiles.values())queue.clear();profiles.clear();}
}

/** Fetch listing pages only, stopping at 50 unique videos or four pages, whichever comes first. */
final class ChannelQueueLoader {
    static final int LIMIT=50,MAX_PAGES=4;
    interface Source {Page load(String token)throws Exception;}
    static final class Page {final List<Video> videos;final String next;Page(List<Video> videos,String next){this.videos=videos;this.next=next==null?"":next;}}
    static List<Video> load(Source source)throws Exception{
        LinkedHashMap<String,Video> rows=new LinkedHashMap<>();Set<String> tokens=new HashSet<>();String token="";
        for(int page=0;page<MAX_PAGES&&rows.size()<LIMIT;page++){
            if(Thread.currentThread().isInterrupted())throw new InterruptedException();
            if(!tokens.add(token))break;Page result=source.load(token);
            if(Thread.currentThread().isInterrupted())throw new InterruptedException();
            for(Video video:result.videos){if(video!=null)rows.putIfAbsent(video.id,video);if(rows.size()>=LIMIT)break;}
            if(result.next.isEmpty())break;token=result.next;
        }
        return new ArrayList<>(rows.values());
    }
}
