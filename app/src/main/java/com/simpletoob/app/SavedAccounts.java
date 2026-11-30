package com.simpletoob.app;

import java.util.*;
import org.json.*;

/** Small account index only. Encrypted credentials are kept separately by SessionVault. */
final class SavedAccounts {
    static final int MAX=256;
    static final class Entry {
        final String id,name,avatar,owner,channel,browser;final long verified;
        Entry(String id,String name,String avatar,String owner,String channel,String browser,long verified){this.id=id;this.name=name;this.avatar=avatar;this.owner=owner;this.channel=channel;this.browser=browser;this.verified=verified;}
        AccountCollections.Identity identity(){return new AccountCollections.Identity(name,avatar,owner,channel);}
        boolean matches(AccountCollections.Identity other){return !owner.isEmpty()&&(owner.equals(other.owner)||other.aliases.contains(owner))||!channel.isEmpty()&&channel.equals(other.channel);}
        JSONObject json()throws JSONException{return new JSONObject().put("id",id).put("name",name).put("avatar",avatar).put("owner",owner).put("channel",channel).put("browser",browser).put("verified",verified);}
    }
    static List<Entry> parse(String raw)throws JSONException{
        JSONArray values=new JSONArray(raw);if(values.length()>MAX)throw new JSONException("Too many saved accounts");List<Entry> out=new ArrayList<>();Set<String> ids=new HashSet<>();
        for(int i=0;i<values.length();i++){JSONObject v=values.getJSONObject(i);String id=v.getString("id");if(!id.matches("[a-f0-9-]{36}")||!ids.add(id))throw new JSONException("Invalid saved account index");out.add(new Entry(id,cut(v.optString("name"),500),cut(v.optString("avatar"),2048),cut(v.optString("owner"),200),cut(v.optString("channel"),2048),cut(v.optString("browser"),100),v.optLong("verified")));}return out;
    }
    static String json(List<Entry> entries)throws JSONException{JSONArray values=new JSONArray();for(Entry row:entries)values.put(row.json());return values.toString();}
    static Entry find(List<Entry> rows,String id){for(Entry row:rows)if(row.id.equals(id))return row;return null;}
    static Entry matching(List<Entry> rows,AccountCollections.Identity identity){for(Entry row:rows)if(row.matches(identity))return row;return null;}
    static void put(List<Entry> rows,Entry entry){for(int i=0;i<rows.size();i++)if(rows.get(i).id.equals(entry.id)){rows.set(i,entry);return;}if(rows.size()>=MAX)throw new IllegalStateException("Remove a saved account before adding another.");rows.add(entry);}
    static String key(String profile,String id){return profile+"."+id;}
    private static String cut(String value,int size){return value.substring(0,Math.min(size,value.length()));}
}
