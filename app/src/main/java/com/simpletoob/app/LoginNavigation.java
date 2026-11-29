package com.simpletoob.app;

import android.view.View;
import android.webkit.*;
import java.net.URI;
import java.util.*;
import org.json.*;

// -----------------------------------------------------------------------------
// LoginNavigation
// -----------------------------------------------------------------------------
/** In-memory redirect budget. No query strings or page content are retained or logged. */
public final class LoginNavigation {
    private static final long WINDOW_MS=15000;
    private static final class Visit {final String route;final long at;Visit(String r,long t){route=r;at=t;}}
    private final ArrayDeque<Visit> visits=new ArrayDeque<>();private final Map<String,Integer> chain=new HashMap<>();private int chainLength;private boolean stopped;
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
    public void reset(){visits.clear();chain.clear();chainLength=0;stopped=false;}
    public static boolean landing(String url){if(!WebJson.youtube(url))return false;try{String p=Objects.toString(URI.create(url).getPath(),"/").toLowerCase(Locale.ROOT);return !p.startsWith("/signin")&&!p.startsWith("/logout")&&!p.startsWith("/channel_switcher")&&!p.startsWith("/select_site")&&!p.startsWith("/oops");}catch(Exception ignored){return false;}}
}

// -----------------------------------------------------------------------------
// AccountBootstrap
// -----------------------------------------------------------------------------
/** Pure extraction of page-owned request context, never credentials or form inputs. */
final class AccountBootstrap {
    static JSONObject config(String html)throws JSONException{JSONObject result=new JSONObject();int at=0;for(int n=0;n<60;n++){int i=html.indexOf("ytcfg.set(",at);if(i<0)break;try{JSONObject part=WebJson.objectAfter(html.substring(i),"ytcfg.set(");Iterator<String> keys=part.keys();while(keys.hasNext()){String key=keys.next();result.put(key,part.get(key));}}catch(JSONException ignored){}at=i+10;}if(!result.has("INNERTUBE_CONTEXT"))throw new JSONException("No account request context");return result;}
    static YoutubeAccountProtocol.Session selection(String cookies,JSONObject config)throws JSONException{if(config.has("LOGGED_IN")&&!config.optBoolean("LOGGED_IN"))throw new JSONException("Signed out");return new YoutubeAccountProtocol.Session(cookies,YoutubeAccountProtocol.accountIndex(config.opt("SESSION_INDEX")),YoutubeAccountProtocol.delegated(config.opt("DELEGATED_SESSION_ID")),true);}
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
}

// -----------------------------------------------------------------------------
// LoginHandoff
// -----------------------------------------------------------------------------
/** A stopped/native state cannot be overwritten by a callback from an older document or attempt. */
final class LoginHandoff {
    private int generation;private boolean verifying,ready;
    int begin(){if(verifying||ready)return -1;verifying=true;return ++generation;}
    boolean current(int token){return token==generation&&verifying;}
    boolean prepared(int token){if(!current(token))return false;verifying=false;ready=true;return true;}
    void failed(int token){if(current(token))verifying=false;}
    boolean busy(){return verifying;}boolean ready(){return ready;}
    void reset(){generation++;verifying=false;ready=false;}
}

// -----------------------------------------------------------------------------
// LoginWebSettings
// -----------------------------------------------------------------------------
/** Scoped login rendering; this never changes the native video player's acceleration. */
final class LoginWebSettings {
    private LoginWebSettings(){}
    static void apply(WebView web,int textZoom){apply(web,textZoom,false);}
    static void apply(WebView web,int textZoom,boolean compatibility){WebSettings s=web.getSettings();s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);s.setAllowFileAccess(false);s.setAllowContentAccess(false);s.setMediaPlaybackRequiresUserGesture(true);s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);s.setUseWideViewPort(true);s.setLoadWithOverviewMode(false);s.setTextZoom(Math.max(75,Math.min(200,textZoom)));s.setSupportZoom(true);s.setBuiltInZoomControls(true);s.setDisplayZoomControls(false);web.setInitialScale(0);renderer(web,compatibility);CookieManager cm=CookieManager.getInstance();cm.setAcceptCookie(true);cm.setAcceptThirdPartyCookies(web,true);}
    static void renderer(WebView web,boolean compatibility){web.setLayerType(compatibility?View.LAYER_TYPE_SOFTWARE:View.LAYER_TYPE_NONE,null);web.invalidate();}
}
