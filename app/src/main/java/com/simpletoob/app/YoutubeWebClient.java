package com.simpletoob.app;
import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
/** Matched desktop/mobile page context + authenticated first-party requests. No personal API key. */
public final class YoutubeWebClient {
    private final SessionVault vault;private final Prefs prefs;private final YoutubeAccountProtocol.Session candidate;private String pinnedProfile="",pinnedRevision="";private boolean browserProbe;
    public YoutubeWebClient pin(String profile,String revision){pinnedProfile=profile;pinnedRevision=revision;return this;}
    YoutubeWebClient browserPin(String profile,String revision){browserProbe=true;return pin(profile,revision);}
    void pinCheck()throws Exception{if(!pinnedProfile.isEmpty()&&(!pinnedProfile.equals(vault.profile())||!pinnedRevision.equals(vault.revision())||candidate==null&&!browserProbe&&!vault.present()))throw problem("Account changed; import stopped.");}
    private JSONObject context;private String cookie="",visitor="",identity="",requestAgent="";private String activeProfile="",activeRevision="";
    private BrowserEngine.BrowserSession browser;private YoutubeAccountProtocol.Session browserSelection;
    private long bootstrapAt;private int accountIndex;private String delegated="";private boolean selectedContext;private JSONObject accountsData;
    public YoutubeWebClient(SessionVault vault,Prefs prefs){this(vault,prefs,null);}
    YoutubeWebClient(SessionVault vault,Prefs prefs,YoutubeAccountProtocol.Session candidate){this.vault=vault;this.prefs=prefs;this.candidate=candidate;}
    public static final class Entry{public final String id,title;public Entry(String id,String title){this.id=id;this.title=title;}}
    public synchronized void invalidate(){bootstrapAt=0;context=null;cookie="";identity="";visitor="";activeProfile="";delegated="";accountIndex=0;selectedContext=false;requestAgent="";}
    private void worker(){if(android.os.Looper.myLooper()==android.os.Looper.getMainLooper())throw new IllegalStateException("Web requests must run on a worker");}
    private JSONObject bootstrap(String video,boolean required)throws Exception{
        worker();pinCheck();String requestedProfile=vault.profile();activeRevision=vault.revision();YoutubeAccountProtocol.Session session=candidate==null?vault.readSession():candidate;browserSelection=session;browser=vault.browser().session(session,candidate!=null);cookie=browser.cookies.get("https://www.youtube.com/");accountIndex=session.account;delegated=session.delegated;selectedContext=session.selection;if(!requestedProfile.equals(vault.profile()))throw problem("Profile changed; retry in the selected profile.");activeProfile=requestedProfile;if(required&&cookie.isEmpty())throw problem("Sign in to YouTube inside SimpleToob first.");
        String url="https://www.youtube.com/"+(video.isEmpty()?"?authuser="+accountIndex:("watch?v="+video+"&authuser="+accountIndex));String html=request(url,null,required);
        JSONObject config=AccountBootstrap.config(html);
        applyContext(config);
        JSONObject data=null;try{data=WebJson.initialData(html);}catch(JSONException ignored){}
        return data==null?new JSONObject():data;
    }
    private void applyContext(JSONObject config)throws Exception{
        requestAgent="";
        context=config.optJSONObject("INNERTUBE_CONTEXT");if(context==null)throw problem("YouTube did not provide an account request context. Retry or choose the account again.");YoutubeAccountProtocol.clientHeaders(context);if(config.has("SESSION_INDEX")&&!config.isNull("SESSION_INDEX")&&YoutubeAccountProtocol.accountIndex(config.opt("SESSION_INDEX"))!=accountIndex)throw problem("YouTube returned a different account context. Choose the account again.");JSONObject user=context.optJSONObject("user");if(user==null){user=new JSONObject();context.put("user",user);}if(selectedContext){if(delegated.isEmpty())user.remove("onBehalfOfUser");else user.put("onBehalfOfUser",delegated);}else{Object selected=config.opt("DELEGATED_SESSION_ID");if(selected==null||selected==JSONObject.NULL||selected.toString().isEmpty())selected=user.opt("onBehalfOfUser");delegated=YoutubeAccountProtocol.delegated(selected);if(!delegated.isEmpty())user.put("onBehalfOfUser",delegated);}
        visitor=config.optString("VISITOR_DATA");identity=config.optString("ID_TOKEN");bootstrapAt=System.currentTimeMillis();
    }
    private void ready()throws Exception{if(context==null||!activeProfile.equals(vault.profile())||!activeRevision.equals(vault.revision())||System.currentTimeMillis()-bootstrapAt>120000)bootstrap("",true);}
    private JSONObject action(String endpoint,JSONObject body)throws Exception{
        ready();if(!Arrays.asList("account/accounts_list","account/account_menu","notification/get_notification_menu","next","browse","like/like","like/dislike","like/removelike","subscription/subscribe","subscription/unsubscribe","comment/create_comment","comment/create_comment_reply","playlist/create","playlist/edit").contains(endpoint))throw problem("Unsupported account operation");
        JSONObject requestContext=new JSONObject(context.toString());JSONObject client=requestContext.optJSONObject("client");if(client!=null){client.put("hl",prefs.text("language","en"));client.put("gl",prefs.text("region","US"));}body.put("context",requestContext);String raw=request("https://www.youtube.com/youtubei/v1/"+endpoint+"?prettyPrint=false",body,true);JSONObject response=new JSONObject(raw);
        if(response.has("error"))throw problem("YouTube rejected this action. Sign in again or check the account/channel selected in the app.");
        pinCheck();return response;
    }
    public AccountCollections.Identity inspectAccount()throws Exception{
        String requestedProfile=vault.profile();invalidate();bootstrap("",true);AccountMenu menu=accountMenu();accountsData=menu.response;
        AccountCollections.Identity identity=AccountCollections.identity(menu.response,menu.session.delegated);
        if(identity.name.isEmpty())throw new AccountChoices.Failure(AccountChoices.Fault.ACCOUNT_LIST_UNRECOGNIZED);
        if(!requestedProfile.equals(vault.profile()))throw problem("Profile changed while verifying; retry.");pinCheck();return identity;
    }
    public String verify()throws Exception{String selectedRevision=vault.revision(),requestedProfile=vault.profile();AccountCollections.Identity identity=inspectAccount();if(!selectedRevision.equals(vault.revision())||!vault.setIdentity(requestedProfile,selectedRevision,identity))throw problem("Account changed during verification; retry.");return identity.name;}
    public synchronized JSONObject homeData(String continuation)throws Exception{pinCheck();JSONObject data=action("browse",continuation.isEmpty()?new JSONObject().put("browseId","FEwhat_to_watch"):new JSONObject().put("continuation",continuation));pinCheck();return data;}
    public String ownChannel()throws Exception{pinCheck();JSONObject data=action("account/account_menu",new JSONObject());String channel=AccountCollections.ownChannel(data);if(channel.isEmpty())throw problem("YouTube did not return a channel link for this account.");pinCheck();return channel;}
    public AccountNotice.Page notifications()throws Exception{JSONObject data=action("notification/get_notification_menu",new JSONObject().put("notificationsMenuRequestType","NOTIFICATIONS_MENU_REQUEST_TYPE_INBOX"));AccountNotice.Page page=AccountNotice.parse(data);if(!page.recognized)throw problem("YouTube returned an unsupported notification inbox. Your saved inbox was kept.");pinCheck();return page;}
    static final class BrowserAccount {final YoutubeAccountProtocol.Session session;final AccountCollections.Identity identity;BrowserAccount(YoutubeAccountProtocol.Session s,AccountCollections.Identity i){session=s;identity=i;}}
    static final class AccountMenu {
        final YoutubeAccountProtocol.Session session;final List<AccountChoices.Choice> choices;final JSONObject response;final long created;
        AccountMenu(YoutubeAccountProtocol.Session s,List<AccountChoices.Choice> c,JSONObject data)throws Exception{session=s;choices=Collections.unmodifiableList(c);response=new JSONObject(data.toString());created=System.nanoTime();}
        boolean fresh(){return System.nanoTime()-created<java.util.concurrent.TimeUnit.MINUTES.toNanos(2);}
    }
    AccountMenu accountMenu()throws Exception{
        return LoginTrace.check(LoginTrace.Check.ACCOUNT_LIST,()->{
            ready();YoutubeAccountProtocol.Session base=new YoutubeAccountProtocol.Session("",accountIndex,delegated,true);
            AccountChoices.Lookup result=AccountChoices.load(new AccountChoices.Reader(){
                public JSONObject accounts()throws Exception{LoginTrace.record("account-list-client",null,0,mobile()?2:1);return action(YoutubeAccountProtocol.ACCOUNTS_ENDPOINT,YoutubeAccountProtocol.accountsRequest());}
                public boolean mobile(){JSONObject client=context==null?null:context.optJSONObject("client");return client!=null&&"MWEB".equals(client.optString("clientName"));}
                public void desktop()throws Exception{LoginTrace.check(LoginTrace.Check.LOGIN_CONTEXT,()->{useDesktopAccountContext();return true;});}
                public JSONObject current()throws Exception{return action("account/account_menu",new JSONObject());}
            },base);
            accountsData=result.response;
            if(selectedContext&&!delegated.isEmpty()&&!YoutubeAccountProtocol.selectedChannelMatches(result.response,delegated))throw new AccountChoices.Failure(AccountChoices.Fault.CHANNEL_MISMATCH);
            YoutubeAccountProtocol.Session selection=browser.describe(base);LoginTrace.record("menu-ready",null,0,result.choices.size());return new AccountMenu(selection,result.choices,result.response);
        });
    }
    private void useDesktopAccountContext()throws Exception{
        // The desktop channel-list shape is an optional read fallback. Bootstrap its client
        // metadata in a private cookie copy, then retain the real page's user/channel context.
        pinCheck();String desktop=vault.browser().desktopAgent();YoutubeAccountProtocol.Session snapshot=browser.describe(browserSelection);
        BrowserEngine.BrowserSession copy=new BrowserEngine.BrowserSession("stb-"+UUID.randomUUID(),desktop,new WebTransport.CookieJar(snapshot.cookieState));
        JSONObject config=readLoginContext("https://www.youtube.com/?authuser="+accountIndex,copy);
        JSONObject replacement=AccountBootstrap.desktopContext(context,config);pinCheck();context=replacement;requestAgent=desktop;bootstrapAt=System.currentTimeMillis();
    }
    AccountMenu inspectBrowserMenu(YoutubeAccountProtocol.Session candidate,Integer hint)throws Exception{return inspectBrowserMenu(candidate,hint,null);}
    AccountMenu inspectBrowserMenu(YoutubeAccountProtocol.Session candidate,Integer hint,JSONObject pageConfig)throws Exception{
        LoginTrace.check(LoginTrace.Check.LOGIN_CONTEXT,()->{
            worker();pinCheck();activeProfile=vault.profile();activeRevision=vault.revision();browserSelection=candidate;browser=vault.browser().session(candidate,true);
            LoginTrace.record("menu-read-start",null,0,pageConfig==null?0:1);
            JSONObject config=pageConfig==null?readLoginContext("https://www.youtube.com/"+(hint==null?"":"?authuser="+hint),browser):pageConfig;
            YoutubeAccountProtocol.Session actual=AccountBootstrap.selection(browser.cookies.get("https://www.youtube.com/"),config);
            if(hint!=null&&actual.account!=hint||candidate.selection&&actual.account!=candidate.account)throw new AccountChoices.Failure(AccountChoices.Fault.ACCOUNT_MISMATCH);
            accountIndex=actual.account;delegated=candidate.selection?candidate.delegated:actual.delegated;selectedContext=true;
            browserSelection=browser.describe(new YoutubeAccountProtocol.Session("",accountIndex,delegated,true));applyContext(config);
            LoginTrace.record("login-context-ready",null,0,1);return true;
        });
        // Reuse this exact page context. A second home-page GET could restore another channel.
        return accountMenu();
    }
    private JSONObject readLoginContext(String url,BrowserEngine.BrowserSession session)throws Exception{
        WebTransport.Headers headers=(target,cookies)->{Map<String,String> h=new LinkedHashMap<>();h.put("User-Agent",session.agent);h.put("Accept-Language",prefs.text("language","en")+",en;q=0.7");return h;};
        WebTransport.Response response=WebTransport.execute(url,"GET",Collections.emptyMap(),null,LoginNavigation::allowedPage,session.cookies,headers,this::pinCheck,20,(target,code)->LoginTrace.record("session-http",target,0,code));
        if(response.code<200||response.code>=300)throw new WebTransport.StatusFailure(response.code);
        if(!WebTransport.ACCOUNT.allows(response.url))throw problem("Complete the remaining Google sign-in prompts in the account window, then retry.");
        return AccountBootstrap.config(response.text);
    }
    BrowserAccount inspectChoice(AccountMenu menu,AccountChoices.Choice choice)throws Exception{
        worker();LoginTrace.record("channel-check-start",null,0,choice.selected?1:0);
        return LoginTrace.check(LoginTrace.Check.CHANNEL_VERIFICATION,()->{
            pinCheck();
            if(!menu.choices.contains(choice)||!menu.fresh())throw new AccountChoices.Failure(AccountChoices.Fault.CHOICE_EXPIRED);
            String scope=pinnedProfile.isEmpty()?vault.profile():pinnedProfile,revision=pinnedProfile.isEmpty()?vault.revision():pinnedRevision;
            if(choice.selected){
                AccountCollections.Identity identity=AccountChoices.currentIdentity(menu.response,choice,menu.session);
                // The account-list response already confirms the current choice. Save a private,
                // portable snapshot instead of fetching the home page and checking it again.
                YoutubeAccountProtocol.Session snapshot=new YoutubeAccountProtocol.Session(menu.session.cookies,menu.session.account,menu.session.delegated,true,"stb-"+UUID.randomUUID(),menu.session.userAgent,menu.session.cookieState);
                pinCheck();LoginTrace.record("channel-current-snapshot",null,0,1);return new BrowserAccount(snapshot,identity);
            }
            YoutubeAccountProtocol.Session requested=new YoutubeAccountProtocol.Session(menu.session.cookies,choice.account,choice.delegated,true,"",menu.session.userAgent,menu.session.cookieState);
            BrowserEngine.BrowserSession copy=vault.browser().session(requested,true);
            JSONObject config=LoginTrace.check(LoginTrace.Check.CHANNEL_SELECTION,()->{
                if(!choice.signin.isEmpty()){
                    WebTransport.Headers headers=(target,cookies)->Map.of("User-Agent",copy.agent,"Accept-Language",prefs.text("language","en")+",en;q=0.7");
                    WebTransport.Response response=WebTransport.execute(choice.signin,"GET",Collections.emptyMap(),null,LoginNavigation::allowedPage,copy.cookies,headers,this::pinCheck,20,(target,code)->LoginTrace.record("session-http",target,0,code));
                    if(response.code<200||response.code>=300)throw new WebTransport.StatusFailure(response.code);
                }
                return readLoginContext("https://www.youtube.com/?authuser="+choice.account,copy);
            });
            YoutubeAccountProtocol.Session confirmed=LoginTrace.check(LoginTrace.Check.CHANNEL_CONTEXT,()->{
                YoutubeAccountProtocol.Session page=AccountBootstrap.selection(copy.cookies.get("https://www.youtube.com/"),config);
                if(page.account!=choice.account)throw new AccountChoices.Failure(AccountChoices.Fault.ACCOUNT_MISMATCH);
                // On older responses without a sign-in URL, use the supplied channel context and
                // still require the account-list response to identify the requested channel exactly.
                return copy.describe(new YoutubeAccountProtocol.Session("",page.account,choice.signin.isEmpty()?choice.delegated:page.delegated,true));
            });
            YoutubeWebClient selected=new YoutubeWebClient(vault,prefs).browserPin(scope,revision);
            selected.browser=copy;selected.browserSelection=confirmed;selected.activeProfile=scope;selected.activeRevision=revision;selected.accountIndex=confirmed.account;selected.delegated=confirmed.delegated;selected.selectedContext=true;selected.applyContext(config);
            AccountMenu result=selected.accountMenu();AccountCollections.Identity identity=AccountCollections.identity(result.response,confirmed.delegated);
            if(identity.name.isEmpty()||!choice.matches(result.response,identity))throw new AccountChoices.Failure(AccountChoices.Fault.CHANNEL_MISMATCH);
            pinCheck();LoginTrace.record("channel-verified",null,0,1);return new BrowserAccount(copy.describe(confirmed),identity);
        });
    }
    public List<Video> home()throws Exception{return HomeFeedParser.parse(homeData("")).videos;}
    public List<Video> accountFeed(String browseId)throws Exception{if(!Arrays.asList("FEsubscriptions","FEhistory","FElibrary","FEliked_videos").contains(browseId))throw problem("Unknown feed");return videos(action("browse",new JSONObject().put("browseId",browseId)));}
    public static final class CollectionResult {public final List<AccountCollections.Channel> channels;public final List<AccountCollections.Playlist> playlists;public final String next;CollectionResult(JSONObject data,String kind)throws Exception{JSONObject context=data.optJSONObject("responseContext"),web=context==null?null:context.optJSONObject("mainAppWebResponseContext");if(web!=null&&web.optBoolean("loggedOut"))throw new YoutubeRepository.ApiException("Your YouTube session needs verification. Existing local items were kept.");channels=AccountCollections.channels(data);playlists=AccountCollections.playlists(data);next=AccountCollections.continuation(data);boolean empty=kind.equals("subscriptions")?channels.isEmpty():playlists.isEmpty();if(empty&&next.isEmpty()&&!AccountCollections.explicitEmpty(data))throw new YoutubeRepository.ApiException("YouTube returned an unrecognized collection layout. Existing local items were kept.");}}
    public CollectionResult collection(String kind,String continuation)throws Exception{JSONObject request=YoutubeAccountProtocol.collectionRequest(kind,continuation);pinCheck();JSONObject data=action("browse",request);pinCheck();return new CollectionResult(data,kind);}
    public List<Entry> accountPlaylists()throws Exception{List<Entry> out=new ArrayList<>();Set<String> tokens=new HashSet<>(),ids=new HashSet<>();String token="";for(int page=0;page<500;page++){CollectionResult result=collection("playlists",token);for(AccountCollections.Playlist p:result.playlists)if(ids.add(p.id))out.add(new Entry(p.id,p.title));token=result.next;if(token.isEmpty())return out;if(!tokens.add(token))throw problem("YouTube repeated a playlist page; stopped without duplicating entries.");}throw problem("Playlist index is too large to finish in one import.");}
    public YoutubeRepository.PlaylistResult playlist(String id)throws Exception{return playlist(id,"");}
    public YoutubeRepository.PlaylistResult playlist(String id,String token)throws Exception{String normalized=AccountCollections.playlistId(id);if(normalized==null)throw problem("Invalid playlist");JSONObject data=action("browse",token.isEmpty()?new JSONObject().put("browseId","VL"+normalized):new JSONObject().put("continuation",token));return new YoutubeRepository.PlaylistResult(AccountCollections.playlistTitle(data,"YouTube playlist"),new YoutubeRepository.Page(AccountCollections.videos(data),AccountCollections.continuation(data)));}
    public void rate(String id,String rating)throws Exception{requireVideo(id);String endpoint=rating.equals("like")?"like/like":rating.equals("dislike")?"like/dislike":"like/removelike";confirmed(action(endpoint,new JSONObject().put("target",new JSONObject().put("videoId",id))),false);}
    public void subscribe(String channelId,boolean on)throws Exception{String url=ChannelUrls.parse(channelId);if(url==null||!url.contains("/channel/"))throw problem("This action needs the channel's UC identifier; open a video from that channel first.");String id=url.substring(url.lastIndexOf('/')+1);confirmed(action(on?"subscription/subscribe":"subscription/unsubscribe",new JSONObject().put("channelIds",new JSONArray().put(id))),false);}
    public void comment(String id,String text)throws Exception{
        requireVideo(id);if(text.trim().isEmpty()||text.length()>10000)throw problem("Comments must contain 1–10,000 characters.");
        JSONObject data=bootstrap(id,true);String params=WebJson.first(data,"createCommentParams");
        if(params.isEmpty()){
            JSONObject next=action("next",new JSONObject().put("videoId",id));params=WebJson.first(next,"createCommentParams");
            List<JSONObject> continuations=WebJson.objects(next,"continuationItemRenderer");
            for(int i=0;params.isEmpty()&&i<Math.min(4,continuations.size());i++){
                String continuation=WebJson.first(continuations.get(i),"token");if(continuation.isEmpty())continue;
                JSONObject comments=action("next",new JSONObject().put("continuation",continuation));params=WebJson.first(comments,"createCommentParams");
            }
        }
        if(params.isEmpty())throw problem("YouTube didn't expose a comment submission endpoint for this account/video. No comment was sent.");
        JSONObject result=action("comment/create_comment",new JSONObject().put("createCommentParams",params).put("commentText",text));confirmed(result,true);
    }
    public Entry createPlaylist(String title)throws Exception{if(title.trim().isEmpty()||title.length()>150)throw problem("Use a playlist name up to 150 characters.");JSONObject r=action("playlist/create",new JSONObject().put("title",title).put("privacyStatus","PRIVATE"));String id=r.optString("playlistId");if(!validPlaylist(id))throw problem("YouTube didn't confirm the new playlist. Check your account before retrying.");return new Entry(id,title);}
    public void addToPlaylist(String playlist,String video)throws Exception{requireVideo(video);if(!validPlaylist(playlist))throw problem("Invalid playlist");confirmed(action("playlist/edit",new JSONObject().put("playlistId",playlist).put("actions",new JSONArray().put(new JSONObject().put("action","ACTION_ADD_VIDEO").put("addedVideoId",video)))),false);}
    private void confirmed(JSONObject r,boolean comment)throws Exception{
        String status=r.optString("status");if(status.contains("FAIL")||status.contains("ERROR"))throw problem("YouTube rejected the action; your local state was not changed.");
        if(comment&&WebJson.first(r,"commentId").isEmpty()&&WebJson.objects(r,"createCommentAction").isEmpty()&&!WebJson.first(r,"status").equals("STATUS_SUCCEEDED")&&!WebJson.first(r,"actionResult").equals("STATUS_SUCCEEDED"))throw problem("YouTube's response did not confirm submission. Check comments before retrying; the draft was kept.");
        if(!comment&&r.length()==0)throw problem("YouTube returned no confirmation.");
    }
    private String request(String url,JSONObject body,boolean signed)throws Exception{
        pinCheck();if(!WebTransport.ACCOUNT.allows(url))throw problem("Account requests are limited to HTTPS YouTube pages.");
        try{
            WebTransport.Response response=WebTransport.execute(url,body==null?"GET":"POST",Collections.emptyMap(),body==null?null:body.toString().getBytes(StandardCharsets.UTF_8),WebTransport.ACCOUNT,signed?browser.cookies:null,(target,currentCookies)->{
                Map<String,String> headers=new LinkedHashMap<>();headers.put("User-Agent",requestAgent.isEmpty()?browser.agent:requestAgent);headers.put("Accept-Language",prefs.text("language","en")+",en;q=0.7");
                if(body!=null){
                    if(signed){headers.put("Authorization",WebJson.auth(currentCookies,System.currentTimeMillis()/1000));headers.put("Origin","https://www.youtube.com");headers.put("X-Origin","https://www.youtube.com");headers.put("X-Goog-AuthUser",Integer.toString(accountIndex));headers.put("X-Youtube-Bootstrap-Logged-In","true");if(!delegated.isEmpty())headers.put("X-Goog-PageId",delegated);if(!visitor.isEmpty())headers.put("X-Goog-Visitor-Id",visitor);if(!identity.isEmpty())headers.put("X-Youtube-Identity-Token",identity);}
                    headers.putAll(YoutubeAccountProtocol.clientHeaders(body.getJSONObject("context")));headers.put("Accept","application/json");headers.put("Referer","https://www.youtube.com/");headers.put("Content-Type","application/json; charset=UTF-8");
                }
                return headers;
            },()->{pinCheck();if(!activeProfile.equals(vault.profile())||!activeRevision.equals(vault.revision()))throw problem("Account changed. Reopen this action.");},5,url.contains("/account/accounts_list")?(target,code)->LoginTrace.record("session-http",target,0,code):null);
            cookie=browser.cookies.get("https://www.youtube.com/");
            vault.browser().persist(browser,browserSelection,candidate!=null||browserProbe,activeProfile,activeRevision);
            if(response.code<200||response.code>=300){String operation=url.contains("/account/accounts_list")?"checking the selected account":body==null?"loading the account context":"sending an account request";Diagnostics.record("YouTube HTTP "+response.code+" during "+operation);if(candidate!=null||browserProbe)throw new WebTransport.StatusFailure(response.code);throw problem("YouTube returned HTTP "+response.code+" while "+operation+". Retry or choose the account again.");}
            return response.text;
        }catch(WebTransport.StatusFailure e){throw e;}catch(IOException e){if(candidate!=null||browserProbe)throw e;throw problem("Couldn't confirm YouTube's response. Finish any sign-in check in the account window or retry the connection. Account writes are not automatically retried.");}
    }
    public static List<Video> videos(Object data){return data instanceof JSONObject?AccountCollections.videos((JSONObject)data):Collections.emptyList();}
    public static boolean validPlaylist(String id){return id!=null&&id.matches("[A-Za-z0-9_-]{2,150}");}
    private void requireVideo(String id)throws Exception{if(!VideoIds.valid(id))throw problem("Invalid video ID");}
    private YoutubeRepository.ApiException problem(String message){return new YoutubeRepository.ApiException(message);}
}
