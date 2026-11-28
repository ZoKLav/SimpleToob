package com.simpletoob.app;
import java.util.*;
import org.json.*;
final class NoticeLedger {
    static final class Update {final String seen;final List<AccountNotice> fresh;Update(String seen,List<AccountNotice> fresh){this.seen=seen;this.fresh=fresh;}}
    static Update compare(String previous,List<AccountNotice> rows)throws JSONException{Set<String> old=new HashSet<>();if(previous!=null){JSONArray ids=new JSONArray(previous);for(int n=0;n<ids.length();n++)old.add(ids.optString(n));}LinkedHashSet<String> merged=new LinkedHashSet<>();List<AccountNotice> fresh=new ArrayList<>();boolean prefix=true;for(AccountNotice row:rows){if(old.contains(row.id))prefix=false;if(merged.add(row.id)&&previous!=null&&prefix&&row.unread)fresh.add(row);}merged.addAll(old);JSONArray ids=new JSONArray();for(String id:merged){if(ids.length()==512)break;ids.put(id);}return new Update(ids.toString(),Collections.unmodifiableList(fresh));}
}
