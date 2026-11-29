package com.simpletoob.app;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.time.format.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.*;
import java.util.regex.*;
import java.util.zip.GZIPInputStream;
import org.json.*;
import org.jsoup.Jsoup;
import org.jsoup.nodes.*;
import org.jsoup.parser.Parser;

// -----------------------------------------------------------------------------
// ChannelUploads
// -----------------------------------------------------------------------------
/** Extract the channel's selected Videos page, not RSS or the developer API. */
final class ChannelUploads {
    static final class Page {
        final String channelId,name;final List<UploadFeed.Entry> entries;
        Page(String channelId,String name,List<UploadFeed.Entry> entries){this.channelId=channelId;this.name=name;this.entries=Collections.unmodifiableList(entries);}
    }
    static String address(String channel,String region){String url=ChannelUrls.parse(channel);if(url==null)throw new IllegalArgumentException("Invalid channel");String country=region!=null&&region.matches("[A-Za-z]{2}")?region.toUpperCase(Locale.ROOT):"US";return url+"/videos?view=0&sort=dd&flow=grid&hl=en&gl="+country;}
    static Page fetch(String channel,String previousMetadata,long previousTime,String region)throws Exception {
        Page page=parse(WebsitePage.get(address(channel,region)),channel,System.currentTimeMillis());
        if(page.entries.isEmpty())return page;
        List<UploadFeed.Entry> entries=new ArrayList<>(page.entries);UploadFeed.Entry first=entries.get(0);long exact=0;boolean precise=false;
        try{Video saved=Video.fromJson(new JSONObject(previousMetadata));if(previousTime>0&&saved.id.equals(first.video.id)){exact=previousTime;precise=!saved.uploadDate.isEmpty();}}catch(Exception ignored){}
        // Only a changed newest video needs a watch-page date; unchanged channels use their cached date.
        if(exact==0)try{exact=watchDate(WebsitePage.get("https://www.youtube.com/watch?v="+first.video.id+"&hl=en"),first.video.id);precise=exact>0;}catch(IOException|JSONException unavailable){if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();}
        if(exact>0&&exact<=System.currentTimeMillis()){
            String day=Instant.ofEpochMilli(exact).atOffset(ZoneOffset.UTC).toLocalDate().toString();
            Video video=first.video.withStats(first.video.viewCount,first.video.viewText,precise?day:"");
            entries.set(0,new UploadFeed.Entry(video,exact));
        }
        return new Page(page.channelId,page.name,entries);
    }
    static Page parse(String html,String requested,long now)throws IOException,JSONException {
        JSONObject data;
        try{data=WebJson.initialData(html);}catch(JSONException missing){throw new WebsitePage.Failure("YouTube returned a consent, verification or unsupported channel page.");}
        String id="",name="";
        for(JSONObject channel:WebJson.objects(data.opt("metadata"),"channelMetadataRenderer")){id=channel.optString("externalId");name=channel.optString("title");break;}
        if(!id.matches("UC[A-Za-z0-9_-]{22}"))for(JSONObject micro:WebJson.objects(data.opt("microformat"),"microformatDataRenderer")){id=UploadFeed.uc(micro.optString("urlCanonical"));name=micro.optString("title");break;}
        if(!id.matches("UC[A-Za-z0-9_-]{22}"))throw new WebsitePage.Failure("The channel page did not identify its channel.");
        String expected=UploadFeed.uc(requested);if(!expected.isEmpty()&&!expected.equals(id))throw new WebsitePage.Failure("YouTube returned a different channel page.");
        boolean videosTab=false,selectedVideos=false;
        for(JSONObject tab:WebJson.objects(data.opt("contents"),"tabRenderer")){
            String url=WebJson.first(tab.opt("endpoint"),"url");boolean videos=url.matches(".*?/videos(?:[?].*)?$")||"Videos".equals(WebJson.text(tab.opt("title")));
            if(videos){videosTab=true;if(tab.optBoolean("selected"))selectedVideos=true;}
        }
        if(!selectedVideos){if(!videosTab)return new Page(id,name,new ArrayList<>());throw new WebsitePage.Failure("YouTube did not open the channel's Videos tab.");}
        for(JSONObject chip:WebJson.objects(data.opt("contents"),"chipCloudChipRenderer"))if(chip.optBoolean("isSelected")&&Arrays.asList("Popular","Oldest").contains(WebJson.text(chip.opt("text"))))throw new WebsitePage.Failure("YouTube did not return newest uploads first.");
        HomeFeedParser.Result parsed=HomeFeedParser.parseChannel(data);if(!parsed.recognized)throw new WebsitePage.Failure("The channel upload layout was not recognized.");
        List<UploadFeed.Entry> entries=new ArrayList<>();
        for(Video row:parsed.videos){String age=row.published==null?"":row.published;String lower=age.toLowerCase(Locale.ROOT);if(lower.contains("premieres in")||lower.contains("scheduled for"))continue;long time=published(age,now);if(time>now)continue;
            Video video=new Video(row.id,row.title,name,ChannelUrls.parse(id),row.thumbnail,row.description,age,row.duration).withAvatar(row.channelAvatar).withStats(row.viewCount,row.viewText,row.uploadDate);
            entries.add(new UploadFeed.Entry(video,time));if(entries.size()==100)break;
        }
        if(!parsed.videos.isEmpty()&&entries.isEmpty())return new Page(id,name,entries);
        return new Page(id,name,entries);
    }
    /** ISO dates in player microformats can include a precise offset and time. */
    static long watchDate(String html,String expected)throws JSONException {
        Matcher assignment=Pattern.compile("(?:\\bytInitialPlayerResponse|window\\s*\\[\\s*['\"]ytInitialPlayerResponse['\"]\\s*\\])\\s*=").matcher(html);if(!assignment.find())throw new JSONException("Missing player page data");JSONObject player=WebJson.objectAfter(html.substring(assignment.end()),"");
        JSONObject details=player.optJSONObject("videoDetails");if(details==null||!expected.equals(details.optString("videoId")))throw new JSONException("Watch page mismatch");
        JSONObject micro=player.optJSONObject("microformat");micro=micro==null?null:micro.optJSONObject("playerMicroformatRenderer");if(micro==null)return 0;
        long time=absolute(micro.optString("publishDate"));if(time==0)time=absolute(micro.optString("uploadDate"));return time;
    }
    static long absolute(String value){try{return OffsetDateTime.parse(value).toInstant().toEpochMilli();}catch(Exception ignored){}try{return LocalDate.parse(value).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli();}catch(Exception ignored){}return 0;}
    private static final Pattern AGE=Pattern.compile("(?i)(\\d+)\\s*(seconds?|secs?|s|minutes?|mins?|m|hours?|hrs?|h|days?|d|weeks?|wks?|w|months?|mos?|mo|years?|yrs?|y)\\s*(?:ago|$)");
    static long published(String text,long now){if(text==null||text.length()>200)return 0;long exact=absolute(text);if(exact>0)return exact;String clean=text.replace('\u00a0',' ').trim();Matcher m=AGE.matcher(clean);if(!m.find())return 0;try{long n=Long.parseLong(m.group(1));if(n>100000)return 0;String unit=m.group(2).toLowerCase(Locale.ROOT);ZonedDateTime date=Instant.ofEpochMilli(now).atZone(ZoneOffset.UTC);if(unit.startsWith("mo"))date=date.minusMonths(n);else switch(unit.charAt(0)){case 's':date=date.minusSeconds(n);break;case 'm':date=date.minusMinutes(n);break;case 'h':date=date.minusHours(n);break;case 'd':date=date.minusDays(n);break;case 'w':date=date.minusWeeks(n);break;case 'y':date=date.minusYears(n);break;default:return 0;}return Math.max(0,date.toInstant().toEpochMilli());}catch(Exception ignored){return 0;}}
}

// -----------------------------------------------------------------------------
// WebsitePage
// -----------------------------------------------------------------------------
/** Plain public HTML requests. Never sends account cookies or downloads page assets. */
final class WebsitePage {
    static final String AGENT="Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36";
    static final class Failure extends IOException {
        final String reason;
        Failure(String reason){super(reason);this.reason=reason;}
    }
    static boolean allowed(String url){try{URI u=URI.create(url);return "https".equals(u.getScheme())&&u.getUserInfo()==null&&(u.getPort()==-1||u.getPort()==443)&&Arrays.asList("www.youtube.com","youtube.com","m.youtube.com").contains(u.getHost());}catch(Exception e){return false;}}
    static boolean redirect(String from,String to){if(!allowed(to))return false;try{URI target=URI.create(to);String p=target.getPath();String video=VideoIds.parse(from);if(video!=null)return video.equals(VideoIds.parse(to));String base=p.replaceFirst("/(videos|featured|shorts|streams)/?$","");return ChannelUrls.parse("https://www.youtube.com"+base)!=null;}catch(Exception e){return false;}}
    static String get(String initial)throws IOException {
        if(!allowed(initial))throw new Failure("Invalid YouTube page address.");
        String target=initial;long deadline=System.nanoTime()+30_000_000_000L;
        for(int redirects=0;redirects<=3;redirects++){
            if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
            HttpURLConnection c=(HttpURLConnection)new URL(target).openConnection();
            c.setInstanceFollowRedirects(false);c.setConnectTimeout(8000);c.setReadTimeout(12000);
            c.setRequestProperty("User-Agent",AGENT);c.setRequestProperty("Accept","text/html");
            c.setRequestProperty("Accept-Language","en-US,en;q=0.9");c.setRequestProperty("Accept-Encoding","gzip");c.setRequestProperty("Cookie","");
            try{
                int code=c.getResponseCode();
                if(Arrays.asList(301,302,303,307,308).contains(code)){
                    String location=c.getHeaderField("Location");if(location==null||redirects==3)throw new Failure("YouTube redirected the channel page too many times.");
                    String next=new URL(new URL(target),location).toString();
                    if(!redirect(initial,next))throw new Failure("YouTube returned a consent or verification page.");target=next;continue;
                }
                if(code==429)throw new Failure("YouTube is limiting requests. Try again later.");
                if(code==403)throw new Failure("YouTube blocked this page request.");
                if(code==404)throw new Failure("This channel or video page is unavailable.");
                if(code!=200)throw new Failure("YouTube returned an unsuccessful page response.");
                try(InputStream raw=c.getInputStream();InputStream in="gzip".equalsIgnoreCase(c.getContentEncoding())?new GZIPInputStream(raw):raw;ByteArrayOutputStream out=new ByteArrayOutputStream()){
                    byte[] bytes=new byte[16384];int n;
                    while((n=in.read(bytes))!=-1){if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();if(System.nanoTime()>deadline)throw new SocketTimeoutException();if(out.size()+n>8*1024*1024)throw new Failure("YouTube returned a page that was too large.");out.write(bytes,0,n);}
                    return out.toString(StandardCharsets.UTF_8.name());
                }
            }catch(Failure e){throw e;}catch(InterruptedIOException e){if(Thread.currentThread().isInterrupted())throw e;throw new Failure("The channel page request timed out.");}catch(IOException e){throw new Failure("The channel page could not be loaded. Check the connection.");}finally{c.disconnect();}
        }
        throw new Failure("YouTube redirected the channel page too many times.");
    }
}

// -----------------------------------------------------------------------------
// ChannelScan
// -----------------------------------------------------------------------------
/** A bounded number of requests in flight; the list itself has no 64-channel ceiling. */
final class ChannelScan {
    interface Read<T,R>{R read(T item)throws Exception;}
    interface Receive<T,R>{void accept(T item,R result)throws Exception;}
    interface Guard{void check()throws Exception;}
    static <T,R> void run(List<T> items,IntSupplier parallel,ExecutorService executor,Read<T,R> reader,Receive<T,R> receiver,Guard guard,Set<Future<?>> tracked)throws Exception{
        for(int at=0;at<items.size();){
            guard.check();if(Thread.currentThread().isInterrupted())throw new InterruptedException();
            List<T> batch=new ArrayList<>();List<Future<R>> work=new ArrayList<>();
            try{
                int width=Math.max(1,Math.min(2,parallel.getAsInt()));
                while(at<items.size()&&work.size()<width){T item=items.get(at++);Future<R> task=executor.submit(()->reader.read(item));batch.add(item);work.add(task);tracked.add(task);}
                for(int i=0;i<work.size();i++){
                    R value;try{value=work.get(i).get();}catch(ExecutionException e){Throwable cause=e.getCause();if(cause instanceof Exception)throw (Exception)cause;throw e;}
                    guard.check();receiver.accept(batch.get(i),value);
                }
            }finally{for(Future<R> task:work){if(!task.isDone())task.cancel(true);tracked.remove(task);}}
        }
    }
}

// -----------------------------------------------------------------------------
// UpdatesSchedule
// -----------------------------------------------------------------------------
/** Common scheduling rules for both the job and the native settings screen. */
final class UpdatesSchedule {
    static final int DEFAULT_MINUTES=360;
    static final int[] MINUTES={15,30,60,120,360,720,1440};
    static int minutes(int value){for(int allowed:MINUTES)if(allowed==value)return value;return DEFAULT_MINUTES;}
    static boolean due(boolean force,long now,long checked,long attempted,int minutes){
        if(force)return true;
        if(checked>0&&now>=checked&&now-checked<minutes(minutes)*60000L)return false;
        return attempted<=checked||now<attempted||now-attempted>=5*60000L;
    }
}

// -----------------------------------------------------------------------------
// SubscriptionUpdates
// -----------------------------------------------------------------------------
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

// -----------------------------------------------------------------------------
// UploadFeed
// -----------------------------------------------------------------------------
/** Public Atom metadata. Jsoup's XML parser does not load DTDs or external entities. */
final class UploadFeed {
    static final class Entry {final Video video;final long published;Entry(Video video,long published){this.video=video;this.published=published;}}
    static String uc(String url){String normalized=ChannelUrls.parse(url);if(normalized==null||!normalized.contains("/channel/"))return "";return normalized.substring(normalized.lastIndexOf('/')+1);}
    static List<Entry> fetch(String channelId)throws Exception{
        if(!channelId.matches("UC[A-Za-z0-9_-]{22}"))throw new IOException("Channel identifier unavailable");
        String target="https://www.youtube.com/feeds/videos.xml?channel_id="+channelId;
        for(int redirects=0;redirects<=3;redirects++){
            HttpURLConnection c=(HttpURLConnection)new URL(target).openConnection();c.setInstanceFollowRedirects(false);c.setConnectTimeout(8000);c.setReadTimeout(10000);c.setRequestProperty("Accept","application/atom+xml");
            try{int code=c.getResponseCode();if(Arrays.asList(301,302,303,307,308).contains(code)){String location=c.getHeaderField("Location");if(location==null||redirects==3)throw new IOException("Upload feed redirect limit");target=new URL(new URL(target),location).toString();if(!validRedirect(target,channelId))throw new IOException("Unexpected upload feed redirect");continue;}if(code!=200)throw new IOException("Upload feed unavailable");try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();if(out.size()+n>2*1024*1024)throw new IOException("Feed too large");out.write(b,0,n);}return parse(out.toString(StandardCharsets.UTF_8.name()),channelId);}}finally{c.disconnect();}
        }throw new IOException("Upload feed redirect limit");
    }
    static boolean validRedirect(String target,String channelId){try{URI uri=URI.create(target);if(!"https".equals(uri.getScheme())||uri.getUserInfo()!=null||uri.getPort()!=-1&&uri.getPort()!=443||!Arrays.asList("www.youtube.com","youtube.com").contains(uri.getHost())||!Arrays.asList("/feeds/videos.xml","/xml/feeds/videos.xml").contains(uri.getPath()))return false;String query=uri.getRawQuery();if(query==null)return false;int ids=0;for(String part:query.split("&")){String[] pair=part.split("=",2);if(pair.length==2&&pair[0].equals("channel_id")){if(!URLDecoder.decode(pair[1],"UTF-8").equals(channelId))return false;ids++;}}return ids==1;}catch(Exception invalid){return false;}}
    private static String direct(Element node,String tag){for(Element child:node.children())if(child.tagName().equals(tag))return child.text();return "";}
    static List<Entry> parse(String xml,String expected)throws IOException{
        Document doc=Jsoup.parse(xml,"",Parser.xmlParser());Element feed=doc.getElementsByTag("feed").first();if(feed==null)throw new IOException("Unrecognized upload feed");String rootChannel=direct(feed,"yt:channelId");if(!rootChannel.isEmpty()&&!rootChannel.equals(expected))throw new IOException("Unrecognized upload feed");boolean confirmed=rootChannel.equals(expected);
        List<Entry> entries=new ArrayList<>();Set<String> ids=new HashSet<>();for(Element item:feed.children())if(item.tagName().equals("entry")){
            String entryChannel=direct(item,"yt:channelId");if(!entryChannel.isEmpty()&&!entryChannel.equals(expected))throw new IOException("Mismatched upload channel");if(entryChannel.equals(expected))confirmed=true;String id=direct(item,"yt:videoId"),title=direct(item,"title");if(!VideoIds.valid(id)||title.isEmpty()||!ids.add(id))continue;long time;try{time=OffsetDateTime.parse(direct(item,"published")).toInstant().toEpochMilli();}catch(Exception invalid){continue;}
            if(time<=0)continue;Element author=item.getElementsByTag("author").first();String name=author==null?"":direct(author,"name");Element stats=item.getElementsByTag("media:statistics").first();long views=-1;try{if(stats!=null)views=Long.parseLong(stats.attr("views"));}catch(Exception ignored){}
            Element thumb=item.getElementsByTag("media:thumbnail").first();String image=thumb==null?"":thumb.attr("url");if(!AccountCollections.imageUrl(image))image="https://i.ytimg.com/vi/"+id+"/mqdefault.jpg";
            String date=Instant.ofEpochMilli(time).atOffset(ZoneOffset.UTC).toLocalDate().toString();Video video=new Video(id,title,name,ChannelUrls.parse(expected),image,"",date,0).withStats(views,"",date);entries.add(new Entry(video,time));if(entries.size()==100)break;
        }if(!confirmed)throw new IOException("Upload channel could not be confirmed");entries.sort((a,b)->Long.compare(b.published,a.published));return Collections.unmodifiableList(entries);
    }
}

/** Local viewed state follows video IDs, independently of notification baselines. */
final class SubscriptionUnread {
    static String latest(String metadata){try{String id=new org.json.JSONObject(metadata).optString("id");return VideoIds.valid(id)?id:"";}catch(Exception invalid){return "";}}
    static boolean unread(String latest,java.util.Map<String,Boolean> markers,java.util.Set<String> history){return VideoIds.valid(latest)&&!(markers.containsKey(latest)?Boolean.TRUE.equals(markers.get(latest)):history.contains(latest));}
}
