package com.simpletoob.app;
import java.util.*;
import org.json.*;

/** Bounded first-page history; the first successful check seeds without notifying. */
final class SubscriptionUpdates {
    static final class Update {final String snapshot;final List<Video> fresh;Update(String snapshot,List<Video> fresh){this.snapshot=snapshot;this.fresh=fresh;}}
    static Update compare(String previous,List<Video> videos)throws JSONException{
        LinkedHashSet<String> seen=new LinkedHashSet<>();if(previous!=null){JSONArray old=new JSONArray(previous);for(int i=0;i<old.length();i++)if(VideoIds.valid(old.optString(i)))seen.add(old.getString(i));}
        List<Video> fresh=new ArrayList<>();LinkedHashSet<String> merged=new LinkedHashSet<>();
        // Only the prefix before a known upload is new; reordered older entries stay silent.
        boolean prefix=true;for(Video v:videos){if(seen.contains(v.id))prefix=false;if(previous!=null&&prefix&&merged.add(v.id))fresh.add(v);else merged.add(v.id);}
        merged.addAll(seen);JSONArray out=new JSONArray();for(String id:merged){if(out.length()==256)break;out.put(id);}return new Update(out.toString(),fresh);
    }
    static final class FeedUpdate {final String snapshot;final List<Video> fresh;final UploadFeed.Entry latest;FeedUpdate(String snapshot,List<Video> fresh,UploadFeed.Entry latest){this.snapshot=snapshot;this.fresh=fresh;this.latest=latest;}}
    static FeedUpdate feed(String previous,List<UploadFeed.Entry> entries,long now)throws JSONException{Set<String> old=new HashSet<>();long watermark=0;if(previous!=null){JSONObject state=new JSONObject(previous);watermark=state.optLong("latest");JSONArray ids=state.optJSONArray("seen");if(ids!=null)for(int n=0;n<ids.length();n++)old.add(ids.optString(n));}LinkedHashSet<String> merged=new LinkedHashSet<>();List<Video> fresh=new ArrayList<>();UploadFeed.Entry latest=null;long high=watermark;
        for(UploadFeed.Entry entry:entries){if(entry.published>now||entry.published<=0)continue;if(latest==null||entry.published>latest.published)latest=entry;high=Math.max(high,entry.published);if(merged.add(entry.video.id)&&previous!=null&&!old.contains(entry.video.id)&&entry.published>=watermark)fresh.add(entry.video);}merged.addAll(old);JSONArray ids=new JSONArray();for(String id:merged){if(ids.length()==256)break;ids.put(id);}return new FeedUpdate(new JSONObject().put("seen",ids).put("latest",high).toString(),Collections.unmodifiableList(fresh),latest);
    }

    /** Newest-first website cards use IDs, not drifting relative ages, to detect new uploads. */
    static FeedUpdate website(String previous,List<UploadFeed.Entry> entries,long now)throws JSONException{
        LinkedHashSet<String> old=new LinkedHashSet<>();if(previous!=null){JSONObject state=new JSONObject(previous);JSONArray seen=state.optJSONArray("seen");if(seen!=null)for(int i=0;i<seen.length();i++)if(VideoIds.valid(seen.optString(i)))old.add(seen.optString(i));}
        List<Video> fresh=new ArrayList<>();LinkedHashSet<String> merged=new LinkedHashSet<>();boolean prefix=true;UploadFeed.Entry latest=null;
        for(UploadFeed.Entry entry:entries){if(entry.published>now)continue;if(latest==null)latest=entry;if(old.contains(entry.video.id))prefix=false;if(merged.add(entry.video.id)&&previous!=null&&prefix)fresh.add(entry.video);}
        merged.addAll(old);JSONArray seen=new JSONArray();for(String id:merged){if(seen.length()==256)break;seen.put(id);}
        return new FeedUpdate(new JSONObject().put("web",1).put("seen",seen).put("latest",latest==null?0:latest.published).toString(),Collections.unmodifiableList(fresh),latest);
    }

}
