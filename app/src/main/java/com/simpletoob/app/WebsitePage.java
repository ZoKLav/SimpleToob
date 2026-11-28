package com.simpletoob.app;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.GZIPInputStream;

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
