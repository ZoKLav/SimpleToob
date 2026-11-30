package com.simpletoob.app;

import android.view.View;
import android.webkit.*;
import java.net.URI;
import java.util.*;
import org.json.*;

// -----------------------------------------------------------------------------
// LoginNavigation
// -----------------------------------------------------------------------------
/** Browser navigation and app-generated redirects. Cookie export has a separate scope. */
public final class LoginNavigation {
    // Legacy stored-cookie migration scope only. This list MUST NOT gate browser navigation.
    private static final Set<String> GOOGLE_DOMAINS=new HashSet<>(Arrays.asList((
        "google.com google.ad google.ae google.com.af google.com.ag google.al google.am google.co.ao google.com.ar google.as google.at google.com.au google.az google.ba google.com.bd google.be google.bf google.bg google.com.bh google.bi google.bj google.com.bn google.com.bo google.com.br google.bs google.bt google.co.bw google.by google.com.bz google.ca google.cd google.cf google.cg google.ch google.ci google.co.ck google.cl google.cm google.cn google.com.co google.co.cr google.com.cu google.cv google.com.cy google.cz google.de google.dj google.dk google.dm google.com.do google.dz google.com.ec google.ee google.com.eg google.es google.com.et google.fi google.com.fj google.fm google.fr google.ga google.ge google.gg google.com.gh google.com.gi google.gl google.gm google.gr google.com.gt google.gy google.com.hk google.hn google.hr google.ht google.hu google.co.id google.ie google.co.il google.im google.co.in google.iq google.is google.it google.je google.com.jm google.jo google.co.jp google.co.ke google.com.kh google.ki google.kg google.co.kr google.com.kw google.kz google.la google.com.lb google.li google.lk google.co.ls google.lt google.lu google.lv google.com.ly google.co.ma google.md google.me google.mg google.mk google.ml google.com.mm google.mn google.com.mt google.mu google.mv google.mw google.com.mx google.com.my google.co.mz google.com.na google.com.ng google.com.ni google.ne google.nl google.no google.com.np google.nr google.nu google.co.nz google.com.om google.com.pa google.com.pe google.com.pg google.com.ph google.com.pk google.pl google.pn google.com.pr google.ps google.pt google.com.py google.com.qa google.ro google.ru google.rw google.com.sa google.com.sb google.sc google.se google.com.sg google.sh google.si google.sk google.com.sl google.sn google.so google.sm google.sr google.st google.com.sv google.td google.tg google.co.th google.com.tj google.tl google.tm google.tn google.to google.com.tr google.tt google.com.tw google.co.tz google.com.ua google.co.ug google.co.uk google.com.uy google.co.uz google.com.vc google.co.ve google.co.vi google.com.vn google.vu google.ws google.rs google.co.za google.co.zm google.co.zw google.cat"
    ).split(" ")));
    private static final Set<String> GOOGLE_ACCOUNT_HOSTS=new HashSet<>(Arrays.asList("www","accounts","myaccount","consent","passwords"));
    enum Action { CONTINUE, IGNORE, REWRITE, BLOCK }
    static final class Decision {
        final Action action;final String target;
        Decision(Action action,String target){this.action=action;this.target=target;}
    }
    /** Google's sign-in can visit GDS, CAPTCHA providers, regional hosts and organization-owned IdPs.
     * A finite provider-host list cannot cover those routes. Let the browser handle normal HTTPS.
     * Sources: https://knowledge.workspace.google.com/admin/apps/setting-up-sso
     * https://developers.google.com/recaptcha/docs/faq
     * https://chromium.googlesource.com/crossbench/+/HEAD/crossbench/benchmarks/loading/config/login/google.py */
    static boolean allowedPage(String url){
        try{URI uri=URI.create(url);int port=uri.getPort();return "https".equalsIgnoreCase(uri.getScheme())&&uri.getUserInfo()==null
            &&uri.getHost()!=null&&!uri.getHost().isEmpty()&&(port==-1||port>0&&port<=65535);
        }catch(Exception invalid){return false;}
    }
    /** Existing credential storage rules, independent of which HTTPS pages the browser visits. */
    static boolean cookiePage(String url){
        try{URI uri=URI.create(url);String host=uri.getHost();if(!"https".equalsIgnoreCase(uri.getScheme())||uri.getUserInfo()!=null||host==null||uri.getPort()!=-1&&uri.getPort()!=443)return false;
            host=host.toLowerCase(Locale.ROOT);if(host.equals("youtube.com")||host.endsWith(".youtube.com")||GOOGLE_DOMAINS.contains(host))return true;
            int dot=host.indexOf('.');return dot>0&&GOOGLE_ACCOUNT_HOSTS.contains(host.substring(0,dot))&&GOOGLE_DOMAINS.contains(host.substring(dot+1));
        }catch(Exception invalid){return false;}
    }
    static boolean helperPage(String url){try{String scheme=URI.create(url).getScheme();return scheme!=null&&Arrays.asList("about","javascript","blob","data").contains(scheme.toLowerCase(Locale.ROOT));}catch(Exception invalid){return false;}}
    /** Automatic checks never interrupt a live challenge just because old cookies exist. */
    static boolean canInspect(boolean signedCookies,boolean requested){
        return signedCookies&&requested;
    }
    static Decision decision(String requested,String current,boolean mainFrame){
        if(!mainFrame){try{String scheme=URI.create(requested).getScheme();if("https".equalsIgnoreCase(scheme)||"http".equalsIgnoreCase(scheme)||helperPage(requested))return new Decision(Action.CONTINUE,"");}catch(Exception invalid){}return new Decision(Action.IGNORE,"");}
        if(allowedPage(requested))return new Decision(Action.CONTINUE,"");
        if(helperPage(requested))return new Decision(Action.IGNORE,"");
        String target=AccountRoutes.browserTarget(requested);
        if(target!=null){if(samePage(target,current))return new Decision(Action.IGNORE,"");return new Decision(Action.REWRITE,target);}
        return new Decision(Action.BLOCK,"");
    }
    static boolean samePage(String first,String second){try{URI a=URI.create(first).normalize(),b=URI.create(second).normalize();return Objects.toString(a.getScheme(),"").equalsIgnoreCase(Objects.toString(b.getScheme(),""))&&Objects.toString(a.getHost(),"").equalsIgnoreCase(Objects.toString(b.getHost(),""))&&(a.getPort()==-1?443:a.getPort())==(b.getPort()==-1?443:b.getPort())&&Objects.toString(a.getRawPath(),"").replaceAll("^$","/").equals(Objects.toString(b.getRawPath(),"").replaceAll("^$","/"))&&Objects.toString(a.getRawQuery(),"").equals(Objects.toString(b.getRawQuery(),""))&&Objects.toString(a.getRawFragment(),"").equals(Objects.toString(b.getRawFragment(),""));}catch(Exception invalid){return false;}}
    /** Deliberately omit userinfo, paths, queries and fragments from all navigation diagnostics. */
    static String origin(String url){
        try{URI uri=URI.create(url);String scheme=Objects.toString(uri.getScheme(),"unknown").toLowerCase(Locale.ROOT);if(!scheme.matches("[a-z][a-z0-9+.-]{0,31}"))return "unknown";
            String host=uri.getHost();if(host==null)return scheme+":";host=host.toLowerCase(Locale.ROOT);if(host.length()>253)return scheme+"://invalid-host";
            return scheme+"://"+host+(uri.getPort()==-1?"":":"+uri.getPort());
        }catch(Exception invalid){return "invalid address";}
    }
    private static final long WINDOW_MS=15000;
    private static final class Visit {final String route;final long at;Visit(String r,long t){route=r;at=t;}}
    private final ArrayDeque<Visit> visits=new ArrayDeque<>();private final Map<String,Integer> chain=new HashMap<>();private int chainLength,appRedirects;private boolean stopped;
    public boolean start(String url,long now){
        if(stopped)return false;
        String route;try{URI u=URI.create(url);route=u.getHost()+Objects.toString(u.getPath(),"/");}catch(Exception e){route="invalid";}
        while(!visits.isEmpty()&&now-visits.peekFirst().at>=WINDOW_MS)visits.removeFirst();
        int repeats=0;for(Visit v:visits)if(v.route.equals(route))repeats++;
        // A slow redirect loop can evade a sliding window forever. Only a real user action resets this chain.
        int total=chain.getOrDefault(route,0);if(repeats>=5||visits.size()>=16||total>=8||chainLength>=48){stopped=true;return false;}
        chain.put(route,total+1);chainLength++;
        visits.addLast(new Visit(route,now));return true;
    }
    public boolean stopped(){return stopped;}
    boolean followAppRedirect(){if(stopped||appRedirects>=1)return false;appRedirects++;return true;}
    public void reset(){visits.clear();chain.clear();chainLength=0;appRedirects=0;stopped=false;}
    static boolean selectionContext(String url){if(!WebJson.youtube(url))return false;try{URI uri=URI.create(url);String path=Objects.toString(uri.getPath(),"/").toLowerCase(Locale.ROOT);return !"consent.youtube.com".equals(uri.getHost())&&!path.startsWith("/signin")&&!path.startsWith("/logout")&&!path.startsWith("/oops");}catch(Exception invalid){return false;}}
    public static boolean choosing(String url){
        if(!allowedPage(url))return false;
        try{URI uri=URI.create(url);if(!WebJson.youtube(url)||"consent.youtube.com".equals(uri.getHost()))return true;
            String path=Objects.toString(uri.getPath(),"/").toLowerCase(Locale.ROOT);
            for(String chooser:new String[]{"/channel_switcher","/account_switcher","/select_site","/selectaccount","/select_account","/selectchannel","/select_channel","/accounts","/feed/account"})if(path.equals(chooser)||path.startsWith(chooser+"/"))return true;
        }catch(Exception ignored){}return false;
    }
    public static boolean landing(String url){if(!WebJson.youtube(url)||choosing(url))return false;try{String p=Objects.toString(URI.create(url).getPath(),"/").toLowerCase(Locale.ROOT);return !p.startsWith("/signin")&&!p.startsWith("/logout")&&!p.startsWith("/oops");}catch(Exception ignored){return false;}}
}

// -----------------------------------------------------------------------------
// AccountBootstrap
// -----------------------------------------------------------------------------
/** Pure extraction of page-owned request context, never credentials or form inputs. */
final class AccountBootstrap {
    enum Fault { CONTEXT_MISSING, SIGNED_OUT, ACCOUNT_INDEX_MISSING, INVALID_SELECTION }
    static final class Failure extends JSONException {final Fault fault;Failure(Fault fault){super(fault.name());this.fault=fault;}}
    static JSONObject config(String html)throws JSONException{JSONObject result=new JSONObject();int at=0;for(int n=0;n<60;n++){int i=html.indexOf("ytcfg.set(",at);if(i<0)break;try{JSONObject part=WebJson.objectAfter(html.substring(i),"ytcfg.set(");Iterator<String> keys=part.keys();while(keys.hasNext()){String key=keys.next();result.put(key,part.get(key));}}catch(JSONException ignored){}at=i+10;}if(!result.has("INNERTUBE_CONTEXT"))throw new Failure(Fault.CONTEXT_MISSING);return result;}
    static YoutubeAccountProtocol.Session selection(String cookies,JSONObject config)throws JSONException{
        if(config.has("LOGGED_IN")&&!config.optBoolean("LOGGED_IN"))throw new Failure(Fault.SIGNED_OUT);
        if(!config.has("SESSION_INDEX")||config.isNull("SESSION_INDEX"))throw new Failure(Fault.ACCOUNT_INDEX_MISSING);
        try{JSONObject context=config.optJSONObject("INNERTUBE_CONTEXT"),user=context==null?null:context.optJSONObject("user");String delegated=config.optString("DELEGATED_SESSION_ID","");if(delegated.isEmpty()&&user!=null)delegated=user.optString("onBehalfOfUser","");return new YoutubeAccountProtocol.Session(cookies,YoutubeAccountProtocol.accountIndex(config.opt("SESSION_INDEX")),YoutubeAccountProtocol.delegated(delegated),true);}catch(JSONException invalid){throw new Failure(Fault.INVALID_SELECTION);}
    }
    static JSONObject browserConfig(JSONObject metadata,String page)throws Exception{
        if(!LoginNavigation.selectionContext(page))throw new Failure(Fault.CONTEXT_MISSING);
        JSONObject context=metadata.optJSONObject("context");if(context==null)throw new Failure(Fault.CONTEXT_MISSING);
        YoutubeAccountProtocol.clientHeaders(context);JSONObject config=new JSONObject().put("INNERTUBE_CONTEXT",new JSONObject(context.toString()));
        Object account=metadata.opt("account");if(account==null||account==JSONObject.NULL)account=YoutubeAccountProtocol.urlAccount(page);
        if(account!=null)config.put("SESSION_INDEX",account);
        if(metadata.has("loggedIn")&&!metadata.isNull("loggedIn"))config.put("LOGGED_IN",metadata.opt("loggedIn"));
        config.put("DELEGATED_SESSION_ID",metadata.optString("delegated","")).put("VISITOR_DATA",metadata.optString("visitor","")).put("ID_TOKEN",metadata.optString("identity",""));return config;
    }
    /** Change only page-client capabilities; keep the authenticated user/channel and visitor. */
    static JSONObject desktopContext(JSONObject current,JSONObject desktop)throws Exception{
        JSONObject source=desktop.getJSONObject("INNERTUBE_CONTEXT"),client=source.getJSONObject("client");
        if(!"WEB".equals(client.optString("clientName")))throw new Failure(Fault.CONTEXT_MISSING);YoutubeAccountProtocol.clientHeaders(source);
        JSONObject result=new JSONObject(current.toString()),replacement=new JSONObject(client.toString()),old=result.optJSONObject("client");
        replacement.remove("visitorData");if(old!=null&&old.has("visitorData"))replacement.put("visitorData",old.opt("visitorData"));result.put("client",replacement);return result;
    }
}

// -----------------------------------------------------------------------------
// AccountRoutes
// -----------------------------------------------------------------------------
/** Authentication entry points must never be confused with YouTube's legacy channel routes. */
final class AccountRoutes {
    public static final String SIGN_IN="https://www.youtube.com/signin";
    private AccountRoutes(){}
    public static String entry(String requested){
        if(!WebJson.loginHost(requested)||channel(requested))return SIGN_IN;
        try{URI u=URI.create(requested);String path=u.getPath();if(WebJson.youtube(requested)&&(path==null||path.isEmpty()||path.equals("/")||path.equals("/account")||path.equals("/account/")))return SIGN_IN;return requested;}catch(Exception e){return SIGN_IN;}
    }
    public static boolean channel(String url){if(!WebJson.youtube(url))return false;try{String p=URI.create(url).getPath();return p!=null&&(p.equals("/account")||p.equals("/account/")||p.startsWith("/@")||p.startsWith("/channel/")||p.startsWith("/user/")||p.startsWith("/c/"));}catch(Exception e){return false;}}
    /** Web-only destinations for an app-opening redirect received during sign-in. */
    static String browserTarget(String url){return browserTarget(url,0);}
    private static String browserTarget(String url,int depth){
        if(url==null||url.length()>16384||depth>2)return null;
        if(LoginNavigation.allowedPage(url))return url;
        try{
            if(url.startsWith("intent:")){
                int end=url.indexOf("#Intent;");if(end<0||!url.endsWith(";end"))return null;String scheme="",fallback="";
                for(String part:url.substring(end+8,url.length()-4).split(";")){if(part.startsWith("scheme="))scheme=part.substring(7);else if(part.startsWith("S.browser_fallback_url="))fallback=java.net.URLDecoder.decode(part.substring(23),"UTF-8");}
                String target=browserTarget(fallback,depth+1);if(target!=null)return target;
                if(Arrays.asList("https","youtube","vnd.youtube").contains(scheme))return browserTarget(scheme+":"+url.substring(7,end),depth+1);
                return null;
            }
            URI uri=URI.create(url);if(!"youtube".equals(uri.getScheme())&&!"vnd.youtube".equals(uri.getScheme()))return null;
            if(uri.getUserInfo()!=null)return null;String rest=uri.getRawSchemeSpecificPart();while(rest.startsWith("/"))rest=rest.substring(1);
            String first=rest.split("[?&#/]",2)[0],target;
            if(first.equals("select_site"))target="https://www.youtube.com/"+rest;
            else if(VideoIds.valid(first))target="https://www.youtube.com/watch?v="+first+(rest.contains("?")?"&"+rest.substring(rest.indexOf('?')+1):"");
            else if(first.equals("youtube.com")||first.endsWith(".youtube.com"))target="https://"+rest;
            else if(first.isEmpty()||Arrays.asList("watch","playlist","shorts","live","embed","feed","signin","channel_switcher","account_switcher","select_site","selectaccount","select_account","selectchannel","select_channel","accounts","account","channel","user","c").contains(first)||first.startsWith("@"))target="https://www.youtube.com/"+rest;
            else return null;
            if(uri.getRawFragment()!=null)target+="#"+uri.getRawFragment();return WebJson.youtube(target)?target:null;
        }catch(Exception invalid){return null;}
    }
}

// -----------------------------------------------------------------------------
// LoginWebSettings
// -----------------------------------------------------------------------------
/** Scoped login rendering; this never changes the native video player's acceleration. */
final class LoginWebSettings {
    private LoginWebSettings(){}
    static void apply(WebView web,int textZoom){WebSettings s=web.getSettings();s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);s.setAllowFileAccess(false);s.setAllowContentAccess(false);s.setMediaPlaybackRequiresUserGesture(true);s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);s.setUseWideViewPort(true);s.setLoadWithOverviewMode(false);s.setTextZoom(Math.max(75,Math.min(200,textZoom)));s.setSupportZoom(true);s.setBuiltInZoomControls(true);s.setDisplayZoomControls(false);web.setInitialScale(0);web.setLayerType(View.LAYER_TYPE_NONE,null);}
}
