package com.simpletoob.app;
import org.json.*;
import java.util.*;
/** Read-only YouTube bell inbox. No English-text guessing about comment types. */
final class AccountNotice {
    final String id,title,time,video,channel,comment;final boolean unread;
    AccountNotice(String id,String title,String time,String video,String channel,String comment,boolean unread){this.id=id;this.title=title;this.time=time;this.video=video;this.channel=channel;this.comment=comment;this.unread=unread;}
    JSONObject json()throws JSONException{return new JSONObject().put("id",id).put("title",title).put("time",time).put("video",video).put("channel",channel).put("comment",comment).put("unread",unread);}
    static List<AccountNotice> stored(String json)throws JSONException{List<AccountNotice> out=new ArrayList<>();JSONArray rows=new JSONArray(json);for(int n=0;n<Math.min(rows.length(),200);n++){JSONObject row=rows.optJSONObject(n);if(row==null)continue;String video=row.optString("video");out.add(new AccountNotice(cut(row.optString("id"),1024),cut(row.optString("title"),2000),cut(row.optString("time"),200),VideoIds.valid(video)?video:"",Objects.toString(ChannelUrls.parse(row.optString("channel")),""),cut(row.optString("comment"),256),row.optBoolean("unread")));}return out;}
    static String serialize(List<AccountNotice> rows)throws JSONException{JSONArray out=new JSONArray();for(AccountNotice row:rows){if(out.length()==200)break;out.put(row.json());}return out.toString();}
    static final class Page {final List<AccountNotice> rows;final boolean recognized;Page(List<AccountNotice> rows,boolean recognized){this.rows=Collections.unmodifiableList(rows);this.recognized=recognized;}}
    static Page parse(JSONObject data){List<AccountNotice> out=new ArrayList<>();Set<String> seen=new HashSet<>();boolean known=false;JSONObject response=data.optJSONObject("responseContext"),web=response==null?null:response.optJSONObject("mainAppWebResponseContext");if(web!=null&&web.optBoolean("loggedOut"))return new Page(out,false);
        for(String section:new String[]{"multiPageMenuNotificationSectionRenderer","notificationSectionRenderer"})for(JSONObject node:WebJson.objects(data,section)){JSONArray items=node.optJSONArray("items");if(items==null)items=node.optJSONArray("contents");if(items!=null&&(items.length()==0||!WebJson.objects(node,"messageRenderer").isEmpty()&&WebJson.objects(node,"notificationRenderer").isEmpty()))known=true;}
        for(JSONObject node:WebJson.objects(data,"notificationRenderer")){String id=cut(node.optString("notificationId"),1024),title=cut(WebJson.text(node.opt("shortMessage")),2000);if(id.isEmpty()||title.isEmpty()||!seen.add(id))continue;known=true;String video="",channel="",comment="";JSONObject endpoint=node.optJSONObject("navigationEndpoint");
            if(endpoint!=null){JSONObject watch=endpoint.optJSONObject("watchEndpoint");if(watch!=null&&VideoIds.valid(watch.optString("videoId")))video=watch.optString("videoId");for(JSONObject browse:WebJson.objects(endpoint,"browseEndpoint")){String url=ChannelUrls.parse(browse.optString("browseId"));if(url!=null){channel=url;break;}}
                for(String urlType:new String[]{"webCommandMetadata","urlEndpoint"})for(JSONObject url:WebJson.objects(endpoint,urlType)){String target=url.optString("url");if(target.startsWith("/"))target="https://www.youtube.com"+target;if(!WebJson.youtube(target))continue;if(video.isEmpty()){String parsed=VideoIds.parse(target);if(parsed!=null)video=parsed;}try{String query=java.net.URI.create(target).getRawQuery();if(query!=null)for(String part:query.split("&")){String[] pair=part.split("=",2);if(pair.length==2&&pair[0].equals("lc")){String value=java.net.URLDecoder.decode(pair[1],"UTF-8");if(value.matches("[A-Za-z0-9_.-]{1,256}"))comment=value;}}}catch(Exception ignored){}}
            }
            boolean unread=node.has("read")?!node.optBoolean("read"):node.has("isRead")&&!node.optBoolean("isRead");out.add(new AccountNotice(id,title,cut(WebJson.text(node.opt("sentTimeText")),200),video,channel,comment,unread));if(out.size()==200)break;
        }return new Page(out,known);
    }
    private static String cut(String value,int max){return value.substring(0,Math.min(max,value.length()));}
}
