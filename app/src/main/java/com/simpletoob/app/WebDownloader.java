package com.simpletoob.app;

import org.schabi.newpipe.extractor.downloader.*;
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.GZIPInputStream;

/** Public extraction requests only. No Google account cookies or password handling. */
public final class WebDownloader extends Downloader {
    public static final String USER_AGENT="Mozilla/5.0 (X11; Linux x86_64; rv:153.0) Gecko/20100101 Firefox/153.0";
    public static boolean mediaUrl(String value) {
        try { URI u=URI.create(value);String h=u.getHost();return "https".equals(u.getScheme()) && u.getUserInfo()==null && h!=null && (h.equals("googlevideo.com")||h.endsWith(".googlevideo.com")); }
        catch(Exception e){return false;}
    }
    public static String mediaUserAgent(String url) {
        return org.schabi.newpipe.extractor.services.youtube.YoutubeParsingHelper.isVisionOsStreamingUrl(url)
            ?org.schabi.newpipe.extractor.services.youtube.YoutubeParsingHelper.getVisionOsUserAgent(null):USER_AGENT;
    }
    private static boolean allowed(String value) {
        try {URI u=URI.create(value);String h=u.getHost();if(!"https".equals(u.getScheme())||h==null||u.getUserInfo()!=null)return false;
            for(String d:new String[]{"youtube.com","youtu.be","google.com","googlevideo.com","ytimg.com","googleapis.com","ggpht.com","googleusercontent.com"})if(h.equals(d)||h.endsWith("."+d))return true;
        }catch(Exception ignored){}return false;
    }
    @Override public Response execute(Request request) throws IOException,ReCaptchaException {
        Map<String,List<String>> headers=new LinkedHashMap<>(request.headers());
        if(headers.keySet().stream().noneMatch(key->key.equalsIgnoreCase("User-Agent")))headers.put("User-Agent",Collections.singletonList(USER_AGENT));
        try {
            WebTransport.Response result=WebTransport.execute(request.url(),request.httpMethod(),headers,request.dataToSend(),WebDownloader::allowed,null,null,()->{});
            return new Response(result.code,result.message,result.headers,result.text,result.url);
        }catch(IOException error){throw error;}catch(Exception error){throw new IOException("Public web request failed",error);}
    }
}
