package com.simpletoob.app;
import java.util.*;
import java.time.*;
import java.net.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import org.jsoup.Jsoup;
import org.jsoup.parser.Parser;
import org.jsoup.nodes.*;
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
