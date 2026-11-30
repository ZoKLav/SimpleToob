package com.simpletoob.app;

import java.util.*;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;
import org.json.*;

/** Native choices from YouTube's own account-switcher response, never page titles.
 * Website shape: https://github.com/LuanRT/YouTube.js/blob/main/src/parser/classes/AccountItem.ts */
final class AccountChoices {
    enum Fault { CHOICE_EXPIRED, CHANNEL_MISMATCH, CHANNEL_DISABLED, ACCOUNT_MISMATCH, ACCOUNT_LIST_UNRECOGNIZED }
    static final class Failure extends JSONException {final Fault fault;Failure(Fault fault){super(fault.name());this.fault=fault;}}
    static final class Choice {
        final String id,name,subtitle,avatar,marker,channel,delegated,signin;final int account;final boolean selected;
        Choice(String id,String name,String subtitle,String avatar,String marker,String channel,int account,String delegated,boolean selected,String signin){this.id=id;this.name=name;this.subtitle=subtitle;this.avatar=avatar;this.marker=marker;this.channel=channel;this.account=account;this.delegated=delegated;this.selected=selected;this.signin=signin;}
        boolean matches(JSONObject response,AccountCollections.Identity identity){
            String actual=selectedMarker(response);
            if(!marker.isEmpty()&&!actual.isEmpty())return marker.equals(actual);
            if(!channel.isEmpty()&&!identity.channel.isEmpty())return channel.equals(identity.channel);
            return selected&&marker.isEmpty()&&name.equals(identity.name);
        }
    }
    static List<Choice> parse(JSONObject data,YoutubeAccountProtocol.Session base)throws Exception{
        List<JSONObject> sections=sections(data);if(sections.isEmpty())sections=Collections.singletonList(data);
        LinkedHashMap<String,Choice> out=new LinkedHashMap<>();Set<JSONObject> grouped=Collections.newSetFromMap(new IdentityHashMap<>());
        for(JSONObject section:sections){
            JSONObject header=section.optJSONObject("header");Integer group=header==null?null:index(header);
            // This request lists channels belonging to the selected Google account. Sections
            // may group channels by role; an unmarked section is not another Google account.
            for(JSONObject row:items(section)){grouped.add(row);add(out,row,base,group);}
        }
        for(JSONObject row:items(data))if(!grouped.contains(row))add(out,row,base,null);
        if(out.isEmpty()){
            String name=YoutubeAccountProtocol.selectedName(data);
            if(!name.isEmpty()&&items(data).isEmpty()){AccountCollections.Identity identity=AccountCollections.identity(data,base.delegated);out.put("current",new Choice("current",name,"",identity.avatar,"",identity.channel,base.account,base.delegated,true,""));}
        }
        return new ArrayList<>(out.values());
    }
    private static void add(Map<String,Choice> out,JSONObject row,YoutubeAccountProtocol.Session base,Integer group)throws Exception{
        if(row.optBoolean("isDisabled"))return;String name=WebJson.text(row.opt("accountName"));if(name.isEmpty())return;
        Integer index=index(row);if(index==null)index=group==null?base.account:group;if(index<0)return;
        boolean selected=row.optBoolean("isSelected")&&index==base.account;String marker=marker(row),page=page(row),channel=channel(row);
        String delegate=selected?base.delegated:page;if(!selected&&marker.isEmpty()&&channel.isEmpty())return;
        String id=index+"|"+marker+"|"+channel,subtitle=WebJson.text(row.opt("channelHandle"));if(subtitle.isEmpty())subtitle=WebJson.text(row.opt("accountByline"));
        out.putIfAbsent(id,new Choice(id,name,subtitle,AccountCollections.thumbnail(row.opt("accountPhoto")),marker,channel,index,delegate,selected,signin(row)));
    }
    private static List<JSONObject> sections(Object data){List<JSONObject> out=WebJson.objects(data,"accountItemSectionRenderer");if(out.isEmpty())out=WebJson.objects(data,"accountItemSection");return out;}
    static List<JSONObject> items(Object data){
        List<JSONObject> out=new ArrayList<>();Set<JSONObject> seen=Collections.newSetFromMap(new IdentityHashMap<>());
        for(String key:new String[]{"accountItem","accountItemRenderer"})for(JSONObject row:WebJson.objects(data,key))if(seen.add(row))out.add(row);
        List<JSONObject> holders=sections(data);if(data instanceof JSONObject&&((JSONObject)data).optJSONArray("contents")!=null)holders.add((JSONObject)data);
        for(JSONObject section:holders){JSONArray contents=section.optJSONArray("contents");if(contents!=null)for(int i=0;i<contents.length();i++){JSONObject row=contents.optJSONObject(i);if(row!=null&&row.has("accountName")&&row.has("accountPhoto")&&(row.has("isSelected")||row.has("hasChannel"))&&seen.add(row))out.add(row);}}
        return out;
    }
    interface Reader {JSONObject accounts()throws Exception;boolean mobile();void desktop()throws Exception;JSONObject current()throws Exception;}
    static final class Lookup {final JSONObject response;final List<Choice> choices;Lookup(JSONObject data,List<Choice> choices){response=data;this.choices=choices;}}
    static Lookup load(Reader reader,YoutubeAccountProtocol.Session base)throws Exception{
        JSONObject data=reader.accounts();signedIn(data);List<Choice> choices=parse(data,base);shape(data,choices.size());
        if((choices.isEmpty()||YoutubeAccountProtocol.selectedName(data).isEmpty())&&reader.mobile()){
            LoginTrace.record("account-list-web-fallback",null,0,1);
            try{reader.desktop();JSONObject web=reader.accounts();signedIn(web);data=web;choices=parse(data,base);shape(data,choices.size());}
            catch(Exception error){if(error instanceof AccountBootstrap.Failure&&((AccountBootstrap.Failure)error).fault==AccountBootstrap.Fault.SIGNED_OUT)throw error;LoginTrace.failure(LoginTrace.Check.ACCOUNT_LIST,error);}
        }
        if(choices.isEmpty()||YoutubeAccountProtocol.selectedName(data).isEmpty()){
            LoginTrace.record("account-current-fallback",null,0,1);
            JSONObject current=reader.current();signedIn(current);attachCurrent(data,current,base);choices=parse(data,base);shape(data,choices.size());
        }
        if(choices.isEmpty())throw new Failure(Fault.ACCOUNT_LIST_UNRECOGNIZED);return new Lookup(data,choices);
    }
    private static void signedIn(JSONObject data)throws Exception{JSONObject context=data.optJSONObject("responseContext"),web=context==null?null:context.optJSONObject("mainAppWebResponseContext");if(web!=null&&web.optBoolean("loggedOut"))throw new AccountBootstrap.Failure(AccountBootstrap.Fault.SIGNED_OUT);if(data.has("error"))throw new Failure(Fault.ACCOUNT_LIST_UNRECOGNIZED);}
    static boolean attachCurrent(JSONObject data,JSONObject menu,YoutubeAccountProtocol.Session base)throws Exception{
        JSONObject header=null;String current="";
        for(JSONObject candidate:WebJson.objects(menu,"activeAccountHeaderRenderer")){
            String channel=channel(candidate);if(candidate.optBoolean("isDisabled")||WebJson.text(candidate.opt("accountName")).isEmpty()||channel.isEmpty())continue;
            if(header!=null&&!current.equals(channel))return false;header=candidate;current=channel;
        }
        if(header==null)return false;
        JSONObject match=null;for(JSONObject row:items(data)){Integer account=index(row);if((account==null||account==base.account)&&current.equals(channel(row))){if(row.optBoolean("isDisabled"))throw new Failure(Fault.CHANNEL_DISABLED);if(match!=null&&!marker(match).equals(marker(row)))return false;match=row;}}
        if(match!=null){match.put("isSelected",true);return true;}
        JSONObject row=new JSONObject(header.toString()).put("isSelected",true).put("multiUserSessionIndex",base.account);
        data.put("simpletoobCurrentAccount",new JSONObject().put("accountItem",row));return true;
    }
    private static void shape(JSONObject data,int choices){int flags=(data.has("responseContext")?1:0)|(data.has("actions")?2:0)|(data.has("contents")?4:0)|(!items(data).isEmpty()?8:0)|(!sections(data).isEmpty()?16:0)|(!WebJson.objects(data,"activeAccountHeaderRenderer").isEmpty()?32:0);LoginTrace.record("account-list-shape",null,0,flags);LoginTrace.record("account-list-rows",null,0,items(data).size());LoginTrace.record("account-list-choices",null,0,choices);}
    static JSONObject selected(Object data){JSONObject selected=null;for(JSONObject item:items(data))if(item.optBoolean("isSelected")&&!item.optBoolean("isDisabled")){if(selected!=null&&!marker(selected).equals(marker(item)))return null;selected=item;}return selected;}
    static String selectedMarker(Object data){JSONObject row=selected(data);return row==null?"":marker(row);}
    static AccountCollections.Identity currentIdentity(JSONObject data,Choice choice,YoutubeAccountProtocol.Session session)throws Exception{
        AccountCollections.Identity identity=AccountCollections.identity(data,session.delegated);
        if(!choice.selected||identity.name.isEmpty()||!choice.matches(data,identity))throw new Failure(Fault.CHANNEL_MISMATCH);return identity;
    }
    static String marker(JSONObject row){String id=page(row);if(!id.isEmpty())return "identity:"+id;String channel=channel(row);return channel.isEmpty()?"":"channel:"+channel;}
    static String page(JSONObject row){
        for(JSONObject token:WebJson.objects(row,"pageIdToken")){String value=token.optString("pageId");if(value.matches("[0-9]{1,40}"))return value;}
        String linked=query(signin(row),"pageid");if(linked.matches("[0-9]{1,40}"))return linked;
        for(JSONObject token:WebJson.objects(row,"accountStateToken")){String value=token.optString("obfuscatedGaiaId");if(value.matches("[0-9]{1,40}"))return value;}
        return "";
    }
    static String channel(JSONObject row){
        String value=ChannelUrls.parse(row.optString("externalChannelId"));if(value!=null)return value;
        String handle=WebJson.text(row.opt("channelHandle"));if(handle.isEmpty())handle=WebJson.text(row.opt("accountByline"));if(handle.startsWith("@")){value=ChannelUrls.parse("https://www.youtube.com/"+handle.split("[\\s·]",2)[0]);if(value!=null)return value;}
        for(JSONObject endpoint:WebJson.objects(row,"browseEndpoint")){value=ChannelUrls.parse(endpoint.optString("browseId"));if(value!=null)return value;}return "";
    }
    static String signin(JSONObject row){
        for(JSONObject token:WebJson.objects(row,"accountSigninToken")){String value=token.optString("signinUrl");if(value.startsWith("/"))value="https://www.youtube.com"+value;if(value.length()<=16384&&LoginNavigation.allowedPage(value))return value;}return "";
    }
    private static Integer index(JSONObject row){
        for(String key:new String[]{"multiUserSessionIndex","sessionIndex"}){String value=scalar(row,key,0);if(!value.isEmpty())try{return YoutubeAccountProtocol.accountIndex(value);}catch(JSONException invalid){return -1;}}
        String selected=query(signin(row),"authuser");if(!selected.isEmpty())try{return YoutubeAccountProtocol.accountIndex(selected);}catch(JSONException invalid){return -1;}
        for(JSONObject meta:WebJson.objects(row,"webCommandMetadata")){String url=meta.optString("url");if(url.startsWith("/"))url="https://www.youtube.com"+url;try{Integer value=YoutubeAccountProtocol.urlAccount(url);if(value!=null)return value;}catch(Exception invalid){if(WebJson.youtube(url))return -1;}}
        return null;
    }
    private static String scalar(Object node,String key,int depth){if(depth>70)return "";if(node instanceof JSONObject){JSONObject object=(JSONObject)node;Object value=object.opt(key);if(value!=null&&value!=JSONObject.NULL)return value.toString();Iterator<String> keys=object.keys();while(keys.hasNext()){String found=scalar(object.opt(keys.next()),key,depth+1);if(!found.isEmpty())return found;}}else if(node instanceof JSONArray){JSONArray array=(JSONArray)node;for(int i=0;i<array.length();i++){String found=scalar(array.opt(i),key,depth+1);if(!found.isEmpty())return found;}}return "";}
    private static String query(String url,String key){try{String query=java.net.URI.create(url).getRawQuery(),found="";if(query==null)return "";for(String pair:query.split("&")){String[] parts=pair.split("=",2);if(parts.length==2&&parts[0].equals(key)){String value=java.net.URLDecoder.decode(parts[1],"UTF-8");if(!found.isEmpty()&&!found.equals(value))return "invalid";found=value;}}return found;}catch(Exception invalid){return "";}}
    static Set<String> ownerAliases(JSONObject row,String owner)throws Exception{
        Set<String> out=new LinkedHashSet<>();if(!owner.isEmpty())out.add(owner);if(row==null)return out;
        String page=page(row);if(!page.isEmpty()){out.add(hash("channel:"+page));if(WebJson.objects(row,"pageIdToken").isEmpty())out.add(hash("gaia:"+page));}return out;
    }
    private static String hash(String value)throws Exception{return WebJson.hex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));}
}
