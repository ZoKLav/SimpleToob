package com.simpletoob.app;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import org.json.*;

// -----------------------------------------------------------------------------
// YoutubeAccountProtocol
// -----------------------------------------------------------------------------
/** Pure protocol parsing/building. Never infer identity from page titles or unselected account rows. */
public final class YoutubeAccountProtocol {
    public static final String ACCOUNTS_ENDPOINT="account/accounts_list";
    private YoutubeAccountProtocol(){}
    public static final class Session {
        public final String cookies,delegated,browserProfile,userAgent,cookieState;public final int account;public final boolean selection;
        Session(String c,int a,String d,boolean selected){this(c,a,d,selected,"","","");}
        Session(String c,int a,String d,boolean selected,String browser,String agent,String state){cookies=c;account=a;delegated=d;selection=selected;browserProfile=browser;userAgent=agent;cookieState=state;}
    }
    public static int accountIndex(Object value)throws JSONException{if(value==null||value==JSONObject.NULL)throw new JSONException("Missing selected account");String s=value.toString();if(!s.matches("[0-9]{1,2}"))throw new JSONException("Invalid account index");return Integer.parseInt(s);}
    public static String delegated(Object value)throws JSONException{String s=value==null||value==JSONObject.NULL?"":value.toString();if(!s.isEmpty()&&!s.matches("[0-9]{1,40}"))throw new JSONException("Invalid selected channel");return s;}
    public static JSONObject session(String cookies,int account,String delegated)throws JSONException{return new JSONObject().put("cookies",cookies).put("account",accountIndex(account)).put("delegated",delegated(delegated)).put("selection",true);}
    public static JSONObject session(Session s)throws JSONException{return session(s.cookies,s.account,s.delegated).put("selection",s.selection).put("browserProfile",s.browserProfile).put("userAgent",s.userAgent).put("cookieState",s.cookieState);}
    public static Session stored(String raw,int fallback)throws JSONException{if(!raw.startsWith("{"))return new Session(raw,accountIndex(fallback),"",false);JSONObject j=new JSONObject(raw);String browser=j.optString("browserProfile"),agent=j.optString("userAgent"),state=j.optString("cookieState");if(!browser.isEmpty()&&!browser.matches("stb-[a-f0-9-]{36}"))throw new JSONException("Invalid browser session");if(agent.length()>512||agent.contains("\r")||agent.contains("\n")||state.length()>1024*1024)throw new JSONException("Invalid browser state");return new Session(j.getString("cookies"),accountIndex(j.opt("account")),delegated(j.opt("delegated")),j.optBoolean("selection",false),browser,agent,state);}
    public static JSONObject accountsRequest()throws JSONException{return new JSONObject().put("requestType","ACCOUNTS_LIST_REQUEST_TYPE_CHANNEL_SWITCHER").put("callCircumstance","SWITCHING_USERS_FULL");}
    public static JSONObject collectionRequest(String kind,String continuation)throws JSONException{String browse=kind.equals("subscriptions")?"FEchannels":kind.equals("playlists")?"FEplaylist_aggregation":"";if(browse.isEmpty())throw new JSONException("Unknown collection");return continuation.isEmpty()?new JSONObject().put("browseId",browse):new JSONObject().put("continuation",continuation);}
    static Integer urlAccount(String page)throws Exception{if(!WebJson.youtube(page))throw new JSONException("Not a YouTube selection");Integer selected=null;String query=java.net.URI.create(page).getRawQuery();if(query!=null)for(String pair:query.split("&")){String[] parts=pair.split("=",2);if(parts.length==2&&parts[0].equals("authuser")){int index=accountIndex(java.net.URLDecoder.decode(parts[1],"UTF-8"));if(selected!=null&&selected!=index)throw new JSONException("Conflicting selected accounts");selected=index;}}return selected;}
    public static Session pageSelection(JSONObject metadata,String page,String cookies)throws Exception{if(!LoginNavigation.selectionContext(page)||metadata.has("loggedIn")&&!metadata.isNull("loggedIn")&&!metadata.optBoolean("loggedIn"))throw new JSONException("Finish signing in first");Object value=metadata.opt("account");Integer urlIndex=urlAccount(page);int selected=value==null||value==JSONObject.NULL?accountIndex(urlIndex):accountIndex(value);if(urlIndex!=null&&urlIndex!=selected)throw new JSONException("Account selection is still changing");return new Session(cookies,selected,delegated(metadata.opt("delegated")),true);}
    public static boolean selectedChannelMatches(JSONObject response,String expected){for(String key:new String[]{"accountItem","accountItemRenderer"})for(JSONObject item:WebJson.objects(response,key))if(item.optBoolean("isSelected")&&!item.optBoolean("isDisabled")){for(JSONObject token:WebJson.objects(item,"pageIdToken")){String id=token.optString("pageId");if(!id.isEmpty()&&!id.equals(expected))return false;}if(!expected.isEmpty()){String actual=AccountChoices.page(item);if(!actual.isEmpty()&&!actual.equals(expected))return false;}}return true;}
    public static Map<String,String> clientHeaders(JSONObject context)throws JSONException{JSONObject client=context.getJSONObject("client");if(!"WEB".equals(client.optString("clientName")))throw new JSONException("Expected YouTube WEB context");String version=client.getString("clientVersion");if(!version.matches("[A-Za-z0-9._-]{1,100}"))throw new JSONException("Invalid client version");Map<String,String> headers=new LinkedHashMap<>();headers.put("X-Youtube-Client-Name","1");headers.put("X-Youtube-Client-Version",version);return headers;}
    public static String selectedName(JSONObject response){Set<String> selected=new LinkedHashSet<>();for(String key:new String[]{"accountItem","accountItemRenderer"})for(JSONObject item:WebJson.objects(response,key))if(item.optBoolean("isSelected")&&!item.optBoolean("isDisabled")){String name=WebJson.text(item.opt("accountName"));if(!name.isEmpty())selected.add(name);}if(selected.size()==1)return selected.iterator().next();if(selected.size()>1)return "";Set<String> active=new LinkedHashSet<>();for(JSONObject header:WebJson.objects(response,"activeAccountHeaderRenderer")){String name=WebJson.text(header.opt("accountName"));if(!name.isEmpty())active.add(name);}return active.size()==1?active.iterator().next():"";}
}

// -----------------------------------------------------------------------------
// WebJson
// -----------------------------------------------------------------------------
final class WebJson {
    private WebJson(){}
    public static boolean youtube(String url){try{URI u=URI.create(url);String h=u.getHost();return "https".equals(u.getScheme())&&u.getUserInfo()==null&&(u.getPort()==-1||u.getPort()==443)&&h!=null&&(h.equals("youtube.com")||h.endsWith(".youtube.com"));}catch(Exception e){return false;}}
    public static boolean loginHost(String url){if(youtube(url))return true;try{URI u=URI.create(url);String host=u.getHost(),path=u.getPath();return "https".equals(u.getScheme())&&u.getUserInfo()==null&&(u.getPort()==-1||u.getPort()==443)&&("accounts.google.com".equals(host)||"myaccount.google.com".equals(host)||"consent.google.com".equals(host)||"www.google.com".equals(host)&&path!=null&&(path.equals("/accounts/SetSID")||path.equals("/accounts/CheckCookie")));}catch(Exception e){return false;}}
    public static String cookie(String cookies,String name){if(cookies==null)return "";for(String pair:cookies.split(";")){int eq=pair.indexOf('=');if(eq>0&&pair.substring(0,eq).trim().equals(name))return pair.substring(eq+1).trim();}return "";}
    public static String auth(String cookies,long seconds)throws Exception{String sid=cookie(cookies,"SAPISID");if(sid.isEmpty())sid=cookie(cookies,"__Secure-3PAPISID");if(sid.isEmpty())throw new IllegalStateException("Sign in to YouTube inside the app first.");return "SAPISIDHASH "+seconds+"_"+hex(MessageDigest.getInstance("SHA-1").digest((seconds+" "+sid+" https://www.youtube.com").getBytes(StandardCharsets.UTF_8)));}
    public static String hex(byte[] b){StringBuilder s=new StringBuilder();for(byte n:b)s.append(String.format(Locale.ROOT,"%02x",n&255));return s.toString();}
    public static JSONObject objectAfter(String html,String marker)throws JSONException{int at=html.indexOf(marker);if(at<0)throw new JSONException("Missing page data");int start=html.indexOf('{',at+marker.length());if(start<0)throw new JSONException("Missing JSON");boolean quote=false,escape=false;int depth=0;for(int i=start;i<html.length();i++){char c=html.charAt(i);if(quote){if(escape)escape=false;else if(c=='\\')escape=true;else if(c=='"')quote=false;}else if(c=='"')quote=true;else if(c=='{')depth++;else if(c=='}'&&--depth==0)return new JSONObject(html.substring(start,i+1));}throw new JSONException("Incomplete JSON");}
    public static JSONObject initialData(String html)throws JSONException{
        java.util.regex.Matcher m=java.util.regex.Pattern.compile("(?:\\bytInitialData|window\\s*\\[\\s*['\"]ytInitialData['\"]\\s*\\])\\s*=").matcher(html);
        if(!m.find())throw new JSONException("Missing initial page data");
        return objectAfter(html.substring(m.end()),"");
    }
    public static List<JSONObject> objects(Object root,String key){List<JSONObject> out=new ArrayList<>();walk(root,key,out,0);return out;}
    private static void walk(Object node,String key,List<JSONObject> out,int depth){if(depth>70||out.size()>=500)return;if(node instanceof JSONObject){JSONObject j=(JSONObject)node;Object found=j.opt(key);if(found instanceof JSONObject)out.add((JSONObject)found);Iterator<String> keys=j.keys();while(keys.hasNext())walk(j.opt(keys.next()),key,out,depth+1);}else if(node instanceof JSONArray){JSONArray a=(JSONArray)node;for(int i=0;i<a.length();i++)walk(a.opt(i),key,out,depth+1);}}
    public static String first(Object node,String key){return first(node,key,0);}
    private static String first(Object node,String key,int depth){if(depth>70)return "";if(node instanceof JSONObject){JSONObject j=(JSONObject)node;Object value=j.opt(key);if(value instanceof String)return (String)value;Iterator<String> names=j.keys();while(names.hasNext()){String s=first(j.opt(names.next()),key,depth+1);if(!s.isEmpty())return s;}}else if(node instanceof JSONArray){JSONArray a=(JSONArray)node;for(int i=0;i<a.length();i++){String s=first(a.opt(i),key,depth+1);if(!s.isEmpty())return s;}}return "";}
    public static String text(Object node){if(node instanceof String)return (String)node;if(!(node instanceof JSONObject))return "";JSONObject j=(JSONObject)node;if(j.has("simpleText"))return j.optString("simpleText");JSONArray runs=j.optJSONArray("runs");StringBuilder s=new StringBuilder();if(runs!=null)for(int i=0;i<runs.length();i++){JSONObject run=runs.optJSONObject(i);if(run!=null)s.append(run.optString("text"));}if(s.length()==0)s.append(j.optString("content"));return s.toString();}
}
