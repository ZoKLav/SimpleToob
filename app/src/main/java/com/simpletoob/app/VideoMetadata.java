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
        }catch(Exception ignored){}return null;
    }
}

// -----------------------------------------------------------------------------
// VideoChapters
// -----------------------------------------------------------------------------
final class VideoChapters {
    static final class Chapter {final String title;final long start;Chapter(String title,long start){this.title=title;this.start=start;}}
    static List<Chapter> from(List<StreamSegment> segments,long duration){
        TreeMap<Long,Chapter> rows=new TreeMap<>();if(segments!=null)for(StreamSegment s:segments){if(s==null)continue;long start=s.getStartTimeSeconds()*1000L;if(start<0||(duration>0&&start>=duration)||s.getTitle()==null||s.getTitle().trim().isEmpty())continue;rows.putIfAbsent(start,new Chapter(s.getTitle(),start));if(rows.size()>=500)break;}return new ArrayList<>(rows.values());
    }
}
