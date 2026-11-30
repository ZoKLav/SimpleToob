package com.simpletoob.app;

import java.util.*;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;
import org.json.*;

/** Native choices from YouTube's own account-switcher response, never page titles.
 * Website shape: https://github.com/LuanRT/YouTube.js/blob/main/src/parser/classes/AccountItem.ts */
final class AccountChoices {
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
        List<JSONObject> sections=WebJson.objects(data,"accountItemSectionRenderer");
        if(sections.isEmpty())sections=WebJson.objects(data,"accountItemSection");
        if(sections.isEmpty())sections=Collections.singletonList(data);
        LinkedHashMap<String,Choice> out=new LinkedHashMap<>();
        for(JSONObject section:sections){
            boolean currentGroup=false;for(JSONObject row:items(section))if(row.optBoolean("isSelected"))currentGroup=true;
            for(JSONObject row:items(section)){
                if(row.optBoolean("isDisabled"))continue;String name=WebJson.text(row.opt("accountName"));if(name.isEmpty())continue;
                Integer index=index(row);if(index==null&&(sections.size()==1||currentGroup))index=base.account;if(index==null||index<0)continue;
                boolean selected=row.optBoolean("isSelected")&&index==base.account;String marker=marker(row),page=page(row),channel=channel(row);
                String delegate=selected?base.delegated:page;
                if(!selected&&marker.isEmpty()&&channel.isEmpty())continue;
                String id=index+"|"+marker+"|"+channel;String subtitle=WebJson.text(row.opt("channelHandle"));if(subtitle.isEmpty())subtitle=WebJson.text(row.opt("accountByline"));
                out.putIfAbsent(id,new Choice(id,name,subtitle,AccountCollections.thumbnail(row.opt("accountPhoto")),marker,channel,index,delegate,selected,signin(row)));
            }
        }
        if(out.isEmpty()){
            String name=YoutubeAccountProtocol.selectedName(data);
            if(!name.isEmpty()&&items(data).isEmpty()){AccountCollections.Identity identity=AccountCollections.identity(data,base.delegated);out.put("current",new Choice("current",name,"",identity.avatar,"",identity.channel,base.account,base.delegated,true,""));}
        }
        return new ArrayList<>(out.values());
    }
    private static List<JSONObject> items(Object data){List<JSONObject> out=new ArrayList<>();out.addAll(WebJson.objects(data,"accountItem"));out.addAll(WebJson.objects(data,"accountItemRenderer"));return out;}
    static JSONObject selected(Object data){JSONObject selected=null;for(JSONObject item:items(data))if(item.optBoolean("isSelected")&&!item.optBoolean("isDisabled")){if(selected!=null&&!marker(selected).equals(marker(item)))return null;selected=item;}return selected;}
    static String selectedMarker(Object data){JSONObject row=selected(data);return row==null?"":marker(row);}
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
