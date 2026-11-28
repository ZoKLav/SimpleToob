package com.simpletoob.app;

import java.io.*;
import java.time.*;
import java.time.format.*;
import java.util.*;
import java.util.regex.*;
import org.json.*;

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
