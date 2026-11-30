package com.simpletoob.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.webkit.CookieManager;
import android.webkit.WebSettings;
import android.webkit.WebView;
import androidx.webkit.CookieManagerCompat;
import androidx.webkit.ProfileStore;
import androidx.webkit.WebViewCompat;
import androidx.webkit.WebViewFeature;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.json.*;

/** Owns browser profiles, login transactions and the cookie stores used by Java HTTP workers. */
final class BrowserEngine {
    private static final String[] ORIGINS={"https://www.youtube.com/","https://m.youtube.com/","https://youtube.com/",
        "https://accounts.google.com/","https://www.google.com/","https://google.com/","https://consent.google.com/","https://myaccount.google.com/"};
    private final Context context;private final SessionVault vault;private final SharedPreferences storage;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final Map<String,BrowserSession> committed=new ConcurrentHashMap<>();
    private volatile Login login;private boolean initialized,multi,attributes;private String agent;

    BrowserEngine(Context c,SessionVault v){context=c.getApplicationContext();vault=v;storage=c.getSharedPreferences("browser_engine",Context.MODE_PRIVATE);v.browser(this);}
    void invalidate(){committed.clear();}
    String desktopAgent()throws Exception{initialize();return agent;}
    static final class BrowserSession {
        final String name,agent;final WebTransport.Cookies cookies;final NativeCookies nativeCookies;
        BrowserSession(String n,String a,WebTransport.Cookies c){name=n;agent=a;cookies=c;nativeCookies=c instanceof NativeCookies?(NativeCookies)c:null;}
        YoutubeAccountProtocol.Session describe(YoutubeAccountProtocol.Session selection)throws Exception{
            String state=nativeCookies==null?((WebTransport.CookieJar)cookies).snapshot():nativeCookies.snapshot();
            return new YoutubeAccountProtocol.Session(cookies.get(ORIGINS[0]),selection.account,selection.delegated,selection.selection,name,agent,state);
        }
    }
    static final class Login {
        final String profile,revision;final BrowserSession browser;volatile boolean committed;
        Login(String p,String r,BrowserSession b){profile=p;revision=r;browser=b;}
    }
    private <T>T onMain(Callable<T> work)throws Exception{
        if(Looper.myLooper()==Looper.getMainLooper())return work.call();
        FutureTask<T> task=new FutureTask<>(work);main.post(task);
        try{return task.get(20,TimeUnit.SECONDS);}catch(InterruptedException e){task.cancel(false);Thread.currentThread().interrupt();throw new java.io.InterruptedIOException("Browser operation cancelled");}
        catch(ExecutionException e){if(e.getCause() instanceof Exception)throw (Exception)e.getCause();throw new IOException("Browser runtime failed",e.getCause());}
        catch(TimeoutException e){task.cancel(false);throw new IOException("Browser runtime didn't respond",e);}
    }
    private void initialize()throws Exception{onMain(()->{
        if(initialized)return null;
        // Never restore a pending rejection document created with the old desktop login identity.
        if(storage.getInt("interactive_browser_revision",0)!=2){retire(storage.getString("pending_name",""));storage.edit().remove("pending_profile").remove("pending_revision").remove("pending_name").putInt("interactive_browser_revision",2).commit();}
        multi=WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE);attributes=WebViewFeature.isFeatureSupported(WebViewFeature.GET_COOKIE_INFO);
        String version="";android.content.pm.PackageInfo provider=WebView.getCurrentWebViewPackage();
        if(provider!=null&&provider.versionName!=null&&provider.versionName.matches("[0-9.]+"))version=provider.versionName;
        if(version.isEmpty()){
            java.util.regex.Matcher match=java.util.regex.Pattern.compile("Chrome/([0-9.]+)").matcher(WebSettings.getDefaultUserAgent(context));if(match.find())version=match.group(1);
        }
        if(version.isEmpty())throw new IOException("Android's browser runtime is unavailable");
        agent="Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/"+version+" Safari/537.36";
        // Chromium forbids deleting a profile after it has been loaded. Retire it on the next process start.
        Set<String> retired=new HashSet<>(storage.getStringSet("retired",Collections.emptySet()));
        if(multi)for(String name:new HashSet<>(retired))try{ProfileStore.getInstance().deleteProfile(name);retired.remove(name);}catch(IllegalStateException inUse){}
        storage.edit().putStringSet("retired",retired).apply();initialized=true;return null;
    });}
    private void check(String profile,String revision)throws IOException{if(!profile.equals(vault.profile())||!revision.equals(vault.revision()))throw new IOException("The selected account changed. Reopen sign-in.");}
    private BrowserSession nativeSession(String name,String userAgent)throws Exception{
        initialize();CookieManager cm=onMain(()->multi?ProfileStore.getInstance().getOrCreateProfile(name).getCookieManager():CookieManager.getInstance());
        return new BrowserSession(name,userAgent.isEmpty()?agent:userAgent,new NativeCookies(cm,attributes,main));
    }
    BrowserSession session(YoutubeAccountProtocol.Session saved,boolean candidate)throws Exception{
        initialize();Login current=login;
        if(candidate&&current!=null&&current.browser.name.equals(saved.browserProfile))return saved.userAgent.isEmpty()||saved.userAgent.equals(current.browser.agent)?current.browser:new BrowserSession(current.browser.name,saved.userAgent,current.browser.cookies);
        if(candidate){
            if(!saved.browserProfile.isEmpty())throw new IOException("That sign-in attempt has ended. Reopen the account window.");
            return new BrowserSession("stb-"+UUID.randomUUID(),saved.userAgent.isEmpty()?agent:saved.userAgent,new WebTransport.CookieJar(saved.cookieState.isEmpty()?legacyState(saved.cookies):saved.cookieState));
        }
        String profile=vault.profile(),revision=vault.revision(),key=profile+"|"+revision;BrowserSession cached=committed.get(key);if(cached!=null)return cached;
        // Only one worker migrates a legacy cookie snapshot into a scoped browser profile.
        synchronized(committed){
            cached=committed.get(key);if(cached!=null)return cached;check(profile,revision);
            String name=saved.browserProfile.isEmpty()?"stb-"+UUID.randomUUID():saved.browserProfile;
            BrowserSession result;
            if(multi){
                boolean exists=onMain(()->ProfileStore.getInstance().getProfile(name)!=null);
                result=nativeSession(name,saved.userAgent);
                if(!exists){String state=saved.cookieState.isEmpty()?legacyState(saved.cookies):saved.cookieState;result.nativeCookies.install(state);}
            }else{
                WebTransport.CookieJar jar=new WebTransport.CookieJar(saved.cookieState.isEmpty()?legacyState(saved.cookies):saved.cookieState);
                result=new BrowserSession(name,saved.userAgent.isEmpty()?agent:saved.userAgent,jar);
            }
            check(profile,revision);committed.put(key,result);
            if(vault.present())vault.updateBrowser(profile,revision,result.describe(saved));
            return result;
        }
    }
    void persist(BrowserSession browser,YoutubeAccountProtocol.Session selection,boolean candidate,String profile,String revision)throws Exception{
        if(candidate)return;check(profile,revision);if(vault.present())vault.updateBrowser(profile,revision,browser.describe(selection));
    }
    /** A pending login has a separate cookie store; cancelling cannot replace the working account. */
    Login beginLogin(String profile,String revision,String resume)throws Exception{return beginLogin(profile,revision,resume,false);}
    Login beginLogin(String profile,String revision,String resume,boolean clean)throws Exception{
        initialize();check(profile,revision);Login current=login;
        if(!clean&&current!=null&&current.profile.equals(profile)&&current.revision.equals(revision)){Login replacement=new Login(profile,revision,current.browser);login=replacement;return replacement;}
        YoutubeAccountProtocol.Session saved=vault.readSession();boolean restoring=false;String name=resume;
        if(name!=null&&name.matches("stb-[a-f0-9-]{36}")&&profile.equals(storage.getString("pending_profile",""))&&revision.equals(storage.getString("pending_revision",""))&&name.equals(storage.getString("pending_name",""))){
            restoring=multi&&onMain(()->ProfileStore.getInstance().getProfile(resume)!=null);
        }
        if(!restoring){retire(storage.getString("pending_name",""));name="stb-"+UUID.randomUUID();}
        BrowserSession staging=nativeSession(name,"");
        if(!restoring){
            String state=clean?"":saved.cookieState.isEmpty()?legacyState(saved.cookies):saved.cookieState;
            if(!clean&&vault.present())state=session(saved,false).describe(saved).cookieState;
            if(!multi)staging.nativeCookies.clear();
            staging.nativeCookies.install(state);
        }
        check(profile,revision);Login result=new Login(profile,revision,staging);login=result;
        storage.edit().putString("pending_profile",profile).putString("pending_revision",revision).putString("pending_name",name).commit();return result;
    }
    void attach(WebView web,Login owner){
        if(Looper.myLooper()!=Looper.getMainLooper())throw new IllegalStateException("Browser views belong to the UI thread");
        if(multi)WebViewCompat.setProfile(web,owner.browser.name);
        // Leave the installed browser identity and its client hints intact. The desktop agent is
        // used only by native YouTube WEB requests, never by Google's interactive sign-in pages.
        LoginWebSettings.apply(web,100);
        owner.browser.nativeCookies.manager.setAcceptCookie(true);owner.browser.nativeCookies.manager.setAcceptThirdPartyCookies(web,true);
        web.getSettings().setSupportMultipleWindows(true);web.getSettings().setJavaScriptCanOpenWindowsAutomatically(false);
        web.setImportantForAutofill(android.view.View.IMPORTANT_FOR_AUTOFILL_YES);
    }
    void remember(Login owner,String url){if(owner!=null&&owner.browser.nativeCookies!=null)owner.browser.nativeCookies.remember(url);}
    YoutubeAccountProtocol.Session candidate(Login owner,YoutubeAccountProtocol.Session selected)throws Exception{check(owner.profile,owner.revision);YoutubeAccountProtocol.Session snapshot=owner.browser.describe(selected);String selectedAgent=selected.userAgent.isEmpty()?snapshot.userAgent:selected.userAgent;if(selectedAgent.length()>512||selectedAgent.contains("\r")||selectedAgent.contains("\n"))throw new IOException("Invalid browser identity");return new YoutubeAccountProtocol.Session(snapshot.cookies,snapshot.account,snapshot.delegated,snapshot.selection,snapshot.browserProfile,selectedAgent,snapshot.cookieState);}
    void end(Login owner,boolean saved){
        if(owner==null)return;if(login!=null&&login!=owner&&login.browser.name.equals(owner.browser.name))return;owner.committed=saved;if(login==owner)login=null;
        if(owner.browser.name.equals(storage.getString("pending_name","")))storage.edit().remove("pending_profile").remove("pending_revision").remove("pending_name").apply();
        if(!saved)retire(owner.browser.name);
        if(owner.browser.nativeCookies!=null)owner.browser.nativeCookies.manager.flush();
    }
    void retire(String name){if(name==null||!name.matches("stb-[a-f0-9-]{36}"))return;synchronized(storage){Set<String> names=new HashSet<>(storage.getStringSet("retired",Collections.emptySet()));names.add(name);storage.edit().putStringSet("retired",names).apply();}}
    private static String legacyState(String raw)throws Exception{
        WebTransport.CookieJar jar=new WebTransport.CookieJar();
        if(raw!=null)for(String part:raw.split(";")){
            String pair=part.trim();if(pair.isEmpty()||pair.indexOf('=')<=0)continue;
            boolean hostOnly=pair.startsWith("__Host-");String attributes="; Path=/; Secure"+(hostOnly?"":"; Domain=.youtube.com")+(pair.matches("(?:SID|HSID|SSID|__Secure-[13]PSID)=.*")?"; HttpOnly":"");
            jar.put(ORIGINS[0],pair+attributes);if(hostOnly)jar.put(ORIGINS[1],pair+attributes);
        }
        return jar.snapshot();
    }

    private static final class NativeCookies implements WebTransport.Cookies {
        final CookieManager manager;private final boolean attributes;private final Handler main;
        private final Set<String> urls=Collections.synchronizedSet(new LinkedHashSet<>(Arrays.asList(ORIGINS)));
        NativeCookies(CookieManager m,boolean attrs,Handler h){manager=m;attributes=attrs;main=h;}
        void remember(String url){if(!LoginNavigation.cookiePage(url))return;try{java.net.URI u=java.net.URI.create(url);String path=u.getRawPath();String safe=u.getScheme()+"://"+u.getHost()+(path==null?"/":path);synchronized(urls){if(urls.size()<40)urls.add(safe);}}catch(Exception ignored){}}
        @Override public String get(String url)throws Exception{if(!LoginNavigation.cookiePage(url))return "";String value=manager.getCookie(url);if(value!=null&&value.length()>65536)throw new IOException("Cookie header too large");return value==null?"":value;}
        @Override public void receive(String url,Map<String,List<String>> headers)throws Exception{
            List<String[]> values=new ArrayList<>();for(Map.Entry<String,List<String>> h:headers.entrySet())if("Set-Cookie".equalsIgnoreCase(h.getKey()))for(String value:h.getValue())values.add(new String[]{url,value});
            if(!values.isEmpty()){remember(url);install(values);}
        }
        void clear()throws Exception{await(done->manager.removeAllCookies(ok->done.run()));}
        void install(String state)throws Exception{
            if(state==null||state.isEmpty())return;JSONArray records=new JSONArray(new WebTransport.CookieJar(state).snapshot());List<String[]> entries=new ArrayList<>();
            for(int i=0;i<records.length();i++){JSONObject record=records.getJSONObject(i);entries.add(new String[]{record.getString("url"),record.getString("value")});remember(record.getString("url"));}
            install(entries);
        }
        private void install(List<String[]> entries)throws Exception{
            if(entries.isEmpty())return;
            await(done->{AtomicInteger left=new AtomicInteger(entries.size());for(String[] entry:entries)manager.setCookie(entry[0],entry[1],ok->{if(left.decrementAndGet()==0)done.run();});});
            manager.flush();
        }
        private interface Operation {void run(Runnable done);}
        private void await(Operation action)throws Exception{
            if(Looper.myLooper()==Looper.getMainLooper())throw new IllegalStateException("Cookie persistence must run on a worker");
            CountDownLatch done=new CountDownLatch(1);java.util.concurrent.atomic.AtomicReference<RuntimeException> error=new java.util.concurrent.atomic.AtomicReference<>();
            main.post(()->{try{action.run(done::countDown);}catch(RuntimeException failed){error.set(failed);done.countDown();}});
            try{if(!done.await(15,TimeUnit.SECONDS))throw new IOException("Cookie store didn't respond");}catch(InterruptedException e){Thread.currentThread().interrupt();throw new java.io.InterruptedIOException("Browser operation cancelled");}
            if(error.get()!=null)throw new IOException("Cookie store unavailable",error.get());
        }
        String snapshot()throws Exception{
            WebTransport.CookieJar jar=new WebTransport.CookieJar();List<String> copy;synchronized(urls){copy=new ArrayList<>(urls);}
            for(String url:copy){
                if(attributes)try{for(String cookie:CookieManagerCompat.getCookieInfo(manager,url))jar.put(url,cookie);}catch(RuntimeException unavailable){/* Some providers cannot export attributes for every scoped profile. */}
                jar.fillMissing(url,get(url));
            }
            return jar.snapshot();
        }
    }
}
