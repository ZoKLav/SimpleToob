package com.simpletoob.app;
import org.json.*;
import java.util.*;
/** Pure extraction of page-owned request context, never credentials or form inputs. */
final class AccountBootstrap {
    static JSONObject config(String html)throws JSONException{JSONObject result=new JSONObject();int at=0;for(int n=0;n<60;n++){int i=html.indexOf("ytcfg.set(",at);if(i<0)break;try{JSONObject part=WebJson.objectAfter(html.substring(i),"ytcfg.set(");Iterator<String> keys=part.keys();while(keys.hasNext()){String key=keys.next();result.put(key,part.get(key));}}catch(JSONException ignored){}at=i+10;}if(!result.has("INNERTUBE_CONTEXT"))throw new JSONException("No account request context");return result;}
    static YoutubeAccountProtocol.Session selection(String cookies,JSONObject config)throws JSONException{if(config.has("LOGGED_IN")&&!config.optBoolean("LOGGED_IN"))throw new JSONException("Signed out");return new YoutubeAccountProtocol.Session(cookies,YoutubeAccountProtocol.accountIndex(config.opt("SESSION_INDEX")),YoutubeAccountProtocol.delegated(config.opt("DELEGATED_SESSION_ID")),true);}
}
