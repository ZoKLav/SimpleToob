package com.simpletoob.app;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.text.NumberFormat;
import java.time.*;
import java.time.format.*;
import java.util.*;
import java.util.Locale;
import java.util.regex.Pattern;
import org.json.*;
import org.schabi.newpipe.extractor.localization.DateWrapper;
import org.schabi.newpipe.extractor.stream.*;
import org.schabi.newpipe.extractor.stream.StreamSegment;

// -----------------------------------------------------------------------------
// VideoMetadata
// -----------------------------------------------------------------------------
/** Reuse metadata already fetched with a feed/player response. No per-card network requests. */
final class VideoMetadata {
    private VideoMetadata(){}
    static String isoDate(String value){try{return LocalDate.parse(value).toString();}catch(Exception ignored){return "";}}
    private static String exact(DateWrapper date){return date==null||date.isApproximation()?"":date.getInstant().atOffset(ZoneOffset.UTC).toLocalDate().toString();}
    static Video item(Video video,StreamInfoItem item){return video.withStats(item.getStreamType()==StreamType.LIVE_STREAM?-1:item.getViewCount(),"",exact(item.getUploadDate()));}
    static Video info(Video video,StreamInfo info){return video.withStats(info.getStreamType()==StreamType.LIVE_STREAM?-1:info.getViewCount(),"",exact(info.getUploadDate()));}
    static Video classic(Video video,JSONObject card){String views=WebJson.text(card.opt("viewCountText"));if(views.isEmpty())views=WebJson.text(card.opt("shortViewCountText"));return video.withPublished(WebJson.text(card.opt("publishedTimeText"))).withStats(-1,views,"");}
    static Video lockup(Video video,JSONObject metadata){JSONObject wrapper=metadata==null?null:metadata.optJSONObject("metadata");if(wrapper!=null&&wrapper.optJSONObject("contentMetadataViewModel")!=null)wrapper=wrapper.optJSONObject("contentMetadataViewModel");JSONArray rows=wrapper==null?null:wrapper.optJSONArray("metadataRows");String views="",date="";
        // Home lockups use an author row followed by views/date. Do not label the author as a view count.
        if(rows!=null&&rows.length()>1){for(int n=rows.length()-1;n>0;n--){JSONObject row=rows.optJSONObject(n);JSONArray parts=row==null?null:row.optJSONArray("metadataParts");if(parts==null||parts.length()==0)continue;JSONObject last=parts.optJSONObject(parts.length()-1);date=last==null?"":WebJson.text(last.opt("text"));if(parts.length()>1){JSONObject first=parts.optJSONObject(0);views=first==null?"":WebJson.text(first.opt("text"));}break;}}
        return video.withPublished(date).withStats(-1,views,"");
    }
    /** Channel cards have no author row, and may abbreviate ages to e.g. 6h. */
    static Video channelLockup(Video video,JSONObject metadata){JSONObject wrapper=metadata==null?null:metadata.optJSONObject("metadata");if(wrapper!=null&&wrapper.optJSONObject("contentMetadataViewModel")!=null)wrapper=wrapper.optJSONObject("contentMetadataViewModel");JSONArray rows=wrapper==null?null:wrapper.optJSONArray("metadataRows");String views="",date="";
        if(rows!=null)for(int n=rows.length()-1;n>=0;n--){JSONObject row=rows.optJSONObject(n);JSONArray parts=row==null?null:row.optJSONArray("metadataParts");if(parts==null||parts.length()==0)continue;JSONObject last=parts.optJSONObject(parts.length()-1);String age=last==null?"":last.optString("accessibilityLabel");if(age.isEmpty()&&last!=null)age=WebJson.text(last.opt("text"));if(ChannelUploads.published(age,System.currentTimeMillis())<=0)continue;date=age;if(parts.length()>1){JSONObject first=parts.optJSONObject(0);views=first==null?"":first.optString("accessibilityLabel");if(views.isEmpty()&&first!=null)views=WebJson.text(first.opt("text"));}break;}
        return video.withPublished(date).withStats(-1,views,"");
    }
    static String summary(Video video,Locale locale,boolean views,boolean date,String viewsPattern){List<String> parts=new ArrayList<>();if(views){if(video.viewCount>=0)parts.add(String.format(locale,viewsPattern,NumberFormat.getIntegerInstance(locale).format(video.viewCount)));else if(!video.viewText.isEmpty())parts.add(video.viewText);}if(date){String published=video.published;if(!video.uploadDate.isEmpty())published=LocalDate.parse(video.uploadDate).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale));if(published!=null&&!published.isEmpty())parts.add(published);}return String.join(" · ",parts);}
}

// -----------------------------------------------------------------------------
// VideoIds
// -----------------------------------------------------------------------------
/** Strict parsing shared by the search box, paste dialog and Android share target. */
final class VideoIds {
    private static final Pattern ID = Pattern.compile("[A-Za-z0-9_-]{11}");
    private VideoIds() {}
    public static boolean valid(String id) { return id != null && ID.matcher(id).matches(); }
    public static String parse(String input) {
        if (input == null) return null;
        String s = input.trim();
        if (valid(s)) return s;
        if (s.length() > 4096) return null;
        // Extract the URL from pasted embed markup without ever rendering or executing it.
        java.util.regex.Matcher embedded=Pattern.compile("\\bsrc\\s*=\\s*['\"]([^'\"]+)['\"]",Pattern.CASE_INSENSITIVE).matcher(s);
        while(embedded.find()) {
            String id=parseUrl(embedded.group(1).replace("&amp;","&"));
            if(id!=null)return id;
        }
        // Shared text can contain a caption followed by a URL.
        for (String word : s.split("\\s+")) {
            String result = parseUrl(word);
            if (result != null) return result;
        }
        return null;
    }
    private static String parseUrl(String s) {
        try {
            if (!s.contains("://")) s = "https://" + s;
            URI uri = URI.create(s);
            if (!"https".equalsIgnoreCase(uri.getScheme()) && !"http".equalsIgnoreCase(uri.getScheme())) return null;
            if (uri.getUserInfo() != null || uri.getHost() == null) return null;
            String host = uri.getHost().toLowerCase(Locale.ROOT);
            String path = uri.getPath() == null ? "" : uri.getPath();
            String id = null;
            if (host.equals("youtu.be")) id = path.startsWith("/") ? path.substring(1) : path;
            else if (host.equals("youtube.com") || host.equals("www.youtube.com") || host.equals("m.youtube.com")
                    || host.equals("music.youtube.com") || host.equals("www.youtube-nocookie.com")) {
                if (path.equals("/watch") && uri.getRawQuery() != null) {
                    for (String pair : uri.getRawQuery().split("&")) {
                        String[] kv = pair.split("=", 2);
                        if (kv.length == 2 && kv[0].equals("v")) id = URLDecoder.decode(kv[1], StandardCharsets.UTF_8.name());
                    }
                } else {
                    String[] segments = path.split("/");
                    if (segments.length == 3 && (segments[1].equals("shorts") || segments[1].equals("embed")
                            || segments[1].equals("live"))) id = segments[2];
                }
            }
            return valid(id) ? id : null;
        } catch (Exception ignored) { return null; }
    }
}

// -----------------------------------------------------------------------------
// ChannelUrls
// -----------------------------------------------------------------------------
final class ChannelUrls {
    private ChannelUrls(){}
    public static String parse(String s){
        if(s==null)return null;s=s.trim();if(s.matches("UC[A-Za-z0-9_-]{22}"))return "https://www.youtube.com/channel/"+s;
        try{URI u=URI.create(s);String h=u.getHost(),p=u.getPath();if(!"https".equalsIgnoreCase(u.getScheme())||u.getUserInfo()!=null||h==null||!(h.equals("youtube.com")||h.equals("www.youtube.com")||h.equals("m.youtube.com")))return null;
            if(p.matches("/channel/UC[A-Za-z0-9_-]{22}/?"))return "https://www.youtube.com"+p.replaceAll("/$","");
            if(p.matches("/@[\\p{L}\\p{N}_.%~-]{1,100}/?"))return "https://www.youtube.com"+p.replaceAll("/$","");
            if(p.matches("/(c|user)/[\\p{L}\\p{N}_.%~-]{1,100}/?"))return "https://www.youtube.com"+p.replaceAll("/$","");
        }catch(Exception ignored){}return null;
    }
}

// -----------------------------------------------------------------------------
// YoutubeLinks
// -----------------------------------------------------------------------------
final class YoutubeLinks {
    static final List<String> HOSTS=Collections.unmodifiableList(Arrays.asList("youtube.com","www.youtube.com","m.youtube.com","music.youtube.com","youtu.be","www.youtu.be","youtube-nocookie.com","www.youtube-nocookie.com"));
    static final class Target {
        final String video,playlist,channel,screen,query;
        final long position;
        Target(String video,String playlist,String channel,String screen,String query,long position){this.video=video;this.playlist=playlist;this.channel=channel;this.screen=screen;this.query=query;this.position=position;}
    }
    private YoutubeLinks(){}
    static Target parse(String input){return parse(input,0);}
    private static Target parse(String input,int depth){
        if(input==null||input.length()>8192||depth>4)return null;
        try{
            String text=input.trim();
            if(text.startsWith("intent:")){
                int marker=text.indexOf("#Intent;");if(marker<0||!text.endsWith(";end"))return null;
                String scheme="",fallback="";
                for(String part:text.substring(marker+8,text.length()-4).split(";")){
                    if(part.startsWith("scheme="))scheme=part.substring(7);
                    else if(part.startsWith("S.browser_fallback_url="))fallback=URLDecoder.decode(part.substring(23),"UTF-8");
                }
                if(Arrays.asList("http","https","youtube","vnd.youtube").contains(scheme)){
                    Target target=parse(scheme+":"+text.substring(7,marker),depth+1);if(target!=null)return target;
                }
                return fallback.isEmpty()?null:parse(fallback,depth+1);
            }
            URI uri=URI.create(text);String scheme=Objects.toString(uri.getScheme(),"").toLowerCase(Locale.ROOT);
            if(scheme.equals("youtube")||scheme.equals("vnd.youtube")){
                String rest=uri.getRawSchemeSpecificPart();while(rest.startsWith("/"))rest=rest.substring(1);
                String id=rest.split("[?&#/]",2)[0];
                if(VideoIds.valid(id))text="https://www.youtube.com/watch?v="+id+(rest.contains("?")?"&"+rest.substring(rest.indexOf('?')+1):"");
                else if(rest.startsWith("www.youtube.com/")||rest.startsWith("m.youtube.com/")||rest.startsWith("youtube.com/")||rest.startsWith("music.youtube.com/")||rest.startsWith("youtu.be/"))text="https://"+rest;
                else text="https://www.youtube.com/"+rest;
                if(uri.getRawFragment()!=null)text+="#"+uri.getRawFragment();
                uri=URI.create(text);scheme="https";
            }
            if(!(scheme.equals("https")||scheme.equals("http"))||uri.getUserInfo()!=null||uri.getHost()==null||uri.getPort()!=-1&&uri.getPort()!=80&&uri.getPort()!=443)return null;
            String host=uri.getHost().toLowerCase(Locale.ROOT);
            if(!HOSTS.contains(host))return null;
            Map<String,String> params=params(uri.getRawQuery());String path=Objects.toString(uri.getPath(),"");
            if(path.equals("/attribution_link")||path.equals("/redirect")){
                String destination=params.getOrDefault(path.equals("/attribution_link")?"u":"q",params.getOrDefault("url",""));
                if(destination.startsWith("/")&&!destination.startsWith("//"))destination="https://www.youtube.com"+destination;
                return parse(destination,depth+1);
            }
            // Normalize only recognized YouTube hosts. Never send an intent to a package supplied by a link.
            String normalized="https://"+(host.equals("www.youtu.be")?"youtu.be":host.equals("youtube-nocookie.com")?"www.youtube-nocookie.com":host)+Objects.toString(uri.getRawPath(),"")+(uri.getRawQuery()==null?"":"?"+uri.getRawQuery());
            String video=VideoIds.parse(normalized);
            if(video!=null)return new Target(video,"","","","",position(uri));
            if(params.containsKey("list")&&params.get("list").matches("[A-Za-z0-9_-]{2,160}"))return new Target("","https://www.youtube.com/playlist?list="+params.get("list"),"","","",0);
            String channel=ChannelUrls.parse("https://www.youtube.com"+path.replaceFirst("/(videos|shorts|streams|featured|playlists|community|about|releases)/?$",""));
            if(channel!=null)return new Target("","",channel,"Search","",0);
            if(path.equals("/results")&&params.containsKey("search_query"))return new Target("","","","Search",params.get("search_query"),0);
            String screen=path.equals("/feed/subscriptions")?"Subs":path.equals("/feed/library")||path.equals("/feed/you")?"Library":path.isEmpty()||path.equals("/")||path.equals("/feed/trending")?"Home":"";
            return screen.isEmpty()?null:new Target("","","",screen,"",0);
        }catch(Exception invalid){return null;}
    }
    static Target shared(String text){
        if(text==null||text.length()>8192)return null;text=text.replace("&amp;","&");
        Target direct=parse(text.trim().replaceAll("[).,;!?]+$",""));if(direct!=null)return direct;
        java.util.regex.Matcher urls=Pattern.compile("(?i)(?:https?://|vnd\\.youtube:|youtube:)[^\\s<>\\\"']+").matcher(text);
        for(int n=0;n<16&&urls.find();n++){String url=urls.group().replace("&amp;","&").replaceAll("[).,;!?]+$","");Target target=parse(url);if(target!=null)return target;}
        String id=VideoIds.parse(text);return id==null?null:new Target(id,"","","","",0);
    }
    private static Map<String,String> params(String query)throws Exception{
        Map<String,String> values=new LinkedHashMap<>();if(query!=null)for(String pair:query.split("&")){String[] parts=pair.split("=",2);if(parts.length==2)values.put(URLDecoder.decode(parts[0],"UTF-8"),URLDecoder.decode(parts[1],"UTF-8"));}return values;
    }
    private static long position(URI uri)throws Exception{
        Map<String,String> values=params(uri.getRawQuery());if(uri.getRawFragment()!=null)for(Map.Entry<String,String> entry:params(uri.getRawFragment()).entrySet())values.putIfAbsent(entry.getKey(),entry.getValue());
        String value=values.getOrDefault("t",values.getOrDefault("start",values.getOrDefault("time_continue","")));if(value.isEmpty())return 0;
        long seconds=0;if(value.matches("[0-9]{1,7}"))seconds=Long.parseLong(value);
        else if(value.matches("(?i)(?:[0-9]{1,4}h)?(?:[0-9]{1,4}m)?(?:[0-9]{1,4}s)?")){
            java.util.regex.Matcher part=Pattern.compile("([0-9]+)([hms])",Pattern.CASE_INSENSITIVE).matcher(value);
            while(part.find())seconds+=Long.parseLong(part.group(1))*(part.group(2).equalsIgnoreCase("h")?3600:part.group(2).equalsIgnoreCase("m")?60:1);
        }
        return Math.min(7L*86400,seconds)*1000;
    }
}

/** Viewport-based video density. Pure arithmetic keeps fold/resize behavior testable. */
final class VideoLayoutPolicy {
    static final String AUTO="Automatic",SINGLE="Single column",COMPACT="Compact rows";
    static String mode(String value,boolean legacyCompact,boolean legacyGrid){if(AUTO.equals(value)||SINGLE.equals(value)||COMPACT.equals(value))return value;return legacyCompact?COMPACT:legacyGrid?AUTO:SINGLE;}
    static String mode(Prefs prefs){return mode(prefs.text("video_layout",""),prefs.flag("compact",false),prefs.flag("home_grid",true));}
    static int clamp(int n,int min,int max){return Math.max(min,Math.min(max,n));}
    static int columns(int widthDp,String mode,int phone,int wide,int minimum,int spacing){
        int width=Math.max(1,widthDp),gap=clamp(spacing,0,24),available=Math.max(1,width-24);boolean compact=COMPACT.equals(mode);
        if(SINGLE.equals(mode))return 1;
        int requested=clamp(width>=600?wide:phone,0,6),readable=compact?264:156;
        if(requested>0)return requested;
        if(requested==0){if(width<600)return 1;int target=Math.max(compact?320:180,clamp(minimum,180,480));requested=Math.max(1,(available+gap)/(target+gap));}
        return clamp(requested,1,Math.max(1,Math.min(6,(available+gap)/(readable+gap))));
    }
    static int rowHeight(int heightDp,int rows,int spacing){return rowHeightPixels(heightDp,rows,clamp(spacing,0,24));}
    static int rowHeightPixels(int height,int rows,int gap){if(rows<=0||height<=0)return 0;int count=clamp(rows,1,6),available=height-(count-1)*Math.max(0,gap);return Math.max(1,(available+count-1)/count);}
    static int thumbnailHeight(int widthDp,int rowHeightDp,int metadataDp){int natural=Math.max(1,widthDp)*9/16;return rowHeightDp<=0?natural:Math.min(natural,Math.max(72,rowHeightDp-Math.max(0,metadataDp)));}
    static String signature(Prefs p){return mode(p)+"|"+p.number("video_phone_columns",0)+"|"+p.number("video_wide_columns",0)+"|"+p.number("video_visible_rows",0)+"|"+p.number("video_card_width",260)+"|"+p.number("video_spacing",12)+"|"+p.number("video_title_lines",2);}
}

final class VideoChapters {
    static final class Chapter {final String title;final long start;Chapter(String title,long start){this.title=title;this.start=start;}}
    static List<Chapter> from(List<StreamSegment> segments,long duration){
        TreeMap<Long,Chapter> rows=new TreeMap<>();if(segments!=null)for(StreamSegment s:segments){if(s==null)continue;long start=s.getStartTimeSeconds()*1000L;if(start<0||(duration>0&&start>=duration)||s.getTitle()==null||s.getTitle().trim().isEmpty())continue;rows.putIfAbsent(start,new Chapter(s.getTitle(),start));if(rows.size()>=500)break;}return new ArrayList<>(rows.values());
    }
}
