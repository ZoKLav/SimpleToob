package com.simpletoob.app;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.GZIPInputStream;
import org.json.*;

/** Shared, bounded HTTP transport. A caller supplies its session; there is no global CookieHandler. */
final class WebTransport {
    interface Policy { boolean allows(String url); }
    interface Guard { void check() throws Exception; }
    interface Headers { Map<String,String> forRequest(String url,String cookies) throws Exception; }
    interface Observer { void response(String url,int code); }
    enum Fault { DESTINATION, REDIRECT_LIMIT, WRITE_REDIRECT, EMPTY_REDIRECT, RESPONSE_LIMIT }
    static final class Failure extends IOException {final Fault fault;Failure(Fault fault,String message){super(message);this.fault=fault;}}
    static final class StatusFailure extends IOException {final int code;StatusFailure(int code){super("HTTP response rejected");this.code=code>=100&&code<=599?code:0;}}
    interface Cookies {
        String get(String url) throws Exception;
        void receive(String url,Map<String,List<String>> headers) throws Exception;
    }
    static final class Response {
        final int code;final String message,text,url;final Map<String,List<String>> headers;
        Response(int c,String m,Map<String,List<String>> h,String t,String u){code=c;message=m;headers=h;text=t;url=u;}
    }
    static final Policy ACCOUNT=url->{
        try{URI u=URI.create(url);return "https".equals(u.getScheme())&&u.getUserInfo()==null&&(u.getPort()==-1||u.getPort()==443)&&Arrays.asList("www.youtube.com","m.youtube.com","youtube.com").contains(u.getHost());}
        catch(Exception e){return false;}
    };
    static Response execute(String initial,String method,Map<String,List<String>> supplied,byte[] body,
                            Policy policy,Cookies cookies,Headers dynamic,Guard guard)throws Exception{
        return execute(initial,method,supplied,body,policy,cookies,dynamic,guard,5,null);
    }
    /** Longer read-only login journeys retain every normal cookie-origin boundary. Writes never replay. */
    static Response execute(String initial,String method,Map<String,List<String>> supplied,byte[] body,
                            Policy policy,Cookies cookies,Headers dynamic,Guard guard,int redirectLimit,Observer observer)throws Exception{
        if(redirectLimit<0||redirectLimit>20)throw new IllegalArgumentException("Invalid redirect budget");
        long deadline=redirectLimit>5?System.nanoTime()+java.util.concurrent.TimeUnit.SECONDS.toNanos(60):Long.MAX_VALUE;
        String url=initial;Map<String,List<String>> headers=new LinkedHashMap<>(supplied);
        for(int redirects=0;redirects<=redirectLimit;redirects++){
            interrupted();guard.check();if(!policy.allows(url))throw new Failure(Fault.DESTINATION,"Request destination is not allowed");
            HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();
            c.setInstanceFollowRedirects(false);c.setConnectTimeout(timeout(deadline,15000));c.setReadTimeout(timeout(deadline,25000));c.setRequestMethod(method);
            // Explicit lengths prevent HttpURLConnection from silently replaying account POSTs.
            if(body!=null&&!method.equals("GET")&&!method.equals("HEAD")){c.setDoOutput(true);c.setFixedLengthStreamingMode(body.length);}
            c.setRequestProperty("Accept-Encoding","gzip");
            for(Map.Entry<String,List<String>> h:headers.entrySet()){
                if(h.getKey()==null)continue;boolean first=true;
                for(String value:h.getValue()){validHeader(h.getKey(),value);if(first)c.setRequestProperty(h.getKey(),value);else c.addRequestProperty(h.getKey(),value);first=false;}
            }
            String scoped=cookies==null?"":cookies.get(url);
            if(cookies!=null&&!scoped.isEmpty())c.setRequestProperty("Cookie",scoped);
            if(dynamic!=null)for(Map.Entry<String,String> h:dynamic.forRequest(url,scoped).entrySet()){validHeader(h.getKey(),h.getValue());c.setRequestProperty(h.getKey(),h.getValue());}
            try{
                interrupted();guard.check();
                if(body!=null&&!method.equals("GET")&&!method.equals("HEAD"))try(OutputStream out=c.getOutputStream()){out.write(body);}
                int code=c.getResponseCode();Map<String,List<String>> received=c.getHeaderFields();
                if(observer!=null)observer.response(url,code);
                guard.check();if(cookies!=null)cookies.receive(url,received);
                if(Arrays.asList(301,302,303,307,308).contains(code)){
                    // Reads may follow a redirect; a write is never automatically repeated, even for 307/308.
                    if(!method.equals("GET")&&!method.equals("HEAD"))throw new Failure(Fault.WRITE_REDIRECT,"Account action redirected; no automatic retry");
                    String location=c.getHeaderField("Location");if(location==null)throw new Failure(Fault.EMPTY_REDIRECT,"Unfinished redirect");if(redirects==redirectLimit)throw new Failure(Fault.REDIRECT_LIMIT,"Too many redirects");
                    String next=new URL(new URL(url),location).toString();
                    if(!policy.allows(next))throw new Failure(Fault.DESTINATION,"Finish the account check in the sign-in window");
                    if(!sameOrigin(url,next))headers.entrySet().removeIf(h->sensitive(h.getKey()));
                    url=next;continue;
                }
                String text="";InputStream raw=code<400?c.getInputStream():c.getErrorStream();
                if(raw!=null)try(InputStream in="gzip".equalsIgnoreCase(c.getContentEncoding())?new GZIPInputStream(raw):raw;ByteArrayOutputStream out=new ByteArrayOutputStream()){
                    byte[] buffer=new byte[16384];int n;
                    while((n=in.read(buffer))!=-1){interrupted();timeout(deadline,25000);if(out.size()+n>16*1024*1024)throw new Failure(Fault.RESPONSE_LIMIT,"Response too large");out.write(buffer,0,n);}
                    text=out.toString(StandardCharsets.UTF_8.name());
                }
                interrupted();guard.check();return new Response(code,c.getResponseMessage(),received,text,url);
            }finally{c.disconnect();}
        }
        throw new Failure(Fault.REDIRECT_LIMIT,"Too many redirects");
    }
    private static int timeout(long deadline,int maximum)throws SocketTimeoutException{if(deadline==Long.MAX_VALUE)return maximum;long left=java.util.concurrent.TimeUnit.NANOSECONDS.toMillis(deadline-System.nanoTime());if(left<=0)throw new SocketTimeoutException("Login request timed out");return (int)Math.max(1,Math.min(maximum,left));}
    private static void validHeader(String key,String value)throws IOException{if(key==null||value==null||key.contains("\r")||key.contains("\n")||value.contains("\r")||value.contains("\n"))throw new IOException("Invalid request header");}
    private static boolean sensitive(String key){return key!=null&&Arrays.asList("authorization","cookie","origin","referer","x-origin","x-goog-authuser","x-goog-pageid","x-youtube-identity-token").contains(key.toLowerCase(Locale.ROOT));}
    private static boolean sameOrigin(String a,String b){try{URI x=URI.create(a),y=URI.create(b);return Objects.equals(x.getScheme(),y.getScheme())&&Objects.equals(x.getHost(),y.getHost())&&x.getPort()==y.getPort();}catch(Exception e){return false;}}
    private static void interrupted()throws InterruptedIOException{if(Thread.currentThread().isInterrupted())throw new InterruptedIOException("Request cancelled");}

    /** Compatibility jar for old WebViews. Retains host, path, secure flag and expiry per cookie. */
    static final class CookieJar implements Cookies {
        private final LinkedHashMap<String,JSONObject> records=new LinkedHashMap<>();
        CookieJar(){}
        CookieJar(String saved)throws Exception{
            if(saved==null||saved.isEmpty())return;JSONArray data=new JSONArray(saved);if(data.length()>512)throw new IOException("Cookie store too large");
            for(int i=0;i<data.length();i++){
                JSONObject row=data.getJSONObject(i);String value=row.getString("value");long elapsed=Math.max(0,(System.currentTimeMillis()-row.getLong("at"))/1000);
                List<HttpCookie> parsed=HttpCookie.parse(value);if(parsed.size()!=1)continue;HttpCookie cookie=parsed.get(0);long age=cookie.getMaxAge();
                if(row.has("expiry")){long expiry=row.getLong("expiry");if(expiry>=0){if(expiry<=System.currentTimeMillis())continue;age=Math.max(1,(expiry-System.currentTimeMillis()+999)/1000);value=value.replaceAll("(?i);\\s*(?:max-age|expires)\\s*=[^;]*","")+"; Max-Age="+age;}}
                else if(age>=0&&value.matches("(?is).*;\\s*max-age\\s*=.*")){if(age<=elapsed)continue;value=value.replaceAll("(?i);\\s*max-age\\s*=[^;]*","")+"; Max-Age="+(age-elapsed);}
                put(row.getString("url"),value);
            }
        }
        synchronized void put(String url,String value)throws Exception{
            if(!LoginNavigation.cookiePage(url)||value==null||value.length()>16384||value.contains("\r")||value.contains("\n"))return;
            List<HttpCookie> parsed;try{parsed=HttpCookie.parse(value);}catch(IllegalArgumentException invalid){return;}
            if(parsed.size()!=1)return;HttpCookie c=parsed.get(0);URI uri=URI.create(url);String host=uri.getHost();
            if(c.getName().startsWith("__Secure-")&&!c.getSecure()||c.getName().startsWith("__Host-")&&(!c.getSecure()||c.getDomain()!=null||!"/".equals(c.getPath())))return;
            String domain=c.getDomain()==null?host:c.getDomain().replaceFirst("^\\.","").toLowerCase(Locale.ROOT);
            if(!host.equals(domain)&&!host.endsWith("."+domain))return;
            // Only the Google/YouTube login family is stored, never a public media or arbitrary host.
            if(!LoginNavigation.cookiePage("https://"+domain+"/"))return;
            String path=c.getPath()==null||!c.getPath().startsWith("/")?defaultPath(uri.getPath()):c.getPath();String id=c.getName()+"|"+domain+"|"+path;
            if(c.getMaxAge()==0){records.remove(id);return;}
            if(records.size()>=512&&!records.containsKey(id))records.remove(records.keySet().iterator().next());
            long at=System.currentTimeMillis(),age=c.getMaxAge(),expiry=age<0?-1:at+Math.min(age,315360000L)*1000;
            records.put(id,new JSONObject().put("url",url).put("value",value).put("at",at).put("expiry",expiry));
        }
        @Override public synchronized String get(String url)throws Exception{
            if(!LoginNavigation.cookiePage(url))return "";URI target=URI.create(url);String host=target.getHost(),path=target.getPath();if(path==null||path.isEmpty())path="/";
            List<String[]> matches=new ArrayList<>();Iterator<JSONObject> rows=records.values().iterator();
            while(rows.hasNext()){
                JSONObject row=rows.next();long expiry=row.getLong("expiry");if(expiry>=0&&expiry<=System.currentTimeMillis()){rows.remove();continue;}
                String value=row.getString("value");HttpCookie c=HttpCookie.parse(value).get(0);URI source=URI.create(row.getString("url"));String domain=c.getDomain()==null?source.getHost():c.getDomain().replaceFirst("^\\.","").toLowerCase(Locale.ROOT);
                if(c.getDomain()==null?!host.equals(domain):!host.equals(domain)&&!host.endsWith("."+domain))continue;
                String cookiePath=c.getPath()==null||!c.getPath().startsWith("/")?defaultPath(source.getPath()):c.getPath();
                if(!path.equals(cookiePath)&&!(path.startsWith(cookiePath)&&(cookiePath.endsWith("/")||path.length()>cookiePath.length()&&path.charAt(cookiePath.length())=='/')))continue;
                matches.add(new String[]{cookiePath,value.split(";",2)[0].trim()});
            }
            matches.sort((a,b)->Integer.compare(b[0].length(),a[0].length()));List<String> values=new ArrayList<>();for(String[] match:matches)values.add(match[1]);String result=String.join("; ",values);if(result.length()>65536)throw new IOException("Cookie header too large");return result;
        }
        @Override public synchronized void receive(String url,Map<String,List<String>> headers)throws Exception{for(Map.Entry<String,List<String>> h:headers.entrySet())if("Set-Cookie".equalsIgnoreCase(h.getKey()))for(String value:h.getValue())put(url,value);}
        /** Fill only cookies missing from a browser's attribute export. Never invent a shared domain. */
        synchronized void fillMissing(String url,String raw)throws Exception{
            if(raw==null||!LoginNavigation.cookiePage(url))return;Set<String> present=new HashSet<>();for(String pair:get(url).split(";")){int at=pair.indexOf('=');if(at>0)present.add(pair.substring(0,at).trim());}
            for(String pair:raw.split(";")){pair=pair.trim();int at=pair.indexOf('=');if(at<=0||!present.add(pair.substring(0,at).trim()))continue;put(url,pair+"; Path=/; Secure"+(pair.matches("(?:SID|HSID|SSID|__Secure-[13]PSID)=.*")?"; HttpOnly":""));}
        }
        synchronized String snapshot(){return new JSONArray(records.values()).toString();}
        private static String defaultPath(String path){if(path==null||!path.startsWith("/")||path.lastIndexOf('/')==0)return "/";return path.substring(0,path.lastIndexOf('/'));}
    }
}
