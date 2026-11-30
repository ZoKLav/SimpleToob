package com.simpletoob.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.*;
import android.util.Base64;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import java.security.KeyStore;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Active session and separately saved accounts within each local profile. No native password collection. */
public final class SessionVault {
    interface Codec {String seal(String text)throws Exception;String open(String text)throws Exception;}
    private final Prefs prefs;private final SharedPreferences storage,accounts;private final Codec codec;
    private BrowserEngine browser;private Runnable changed=()->{};
    SessionVault(Context c,Prefs p){this(p,c.getSharedPreferences("web_sessions",Context.MODE_PRIVATE),c.getSharedPreferences("saved_web_sessions",Context.MODE_PRIVATE),null);}
    SessionVault(Prefs p,SharedPreferences s,SharedPreferences a,Codec codec){prefs=p;storage=s;accounts=a;this.codec=codec;}
    void browser(BrowserEngine value){browser=value;}
    BrowserEngine browser(){if(browser==null)throw new IllegalStateException("Browser engine unavailable");return browser;}
    public void onChanged(Runnable r){changed=r;}
    private void notifyChanged(){if(browser!=null)browser.invalidate();changed.run();}
    public String profile(){return prefs.text("profile","default");}
    public String revision(){return storage.getString(profile()+".revision",present()?"legacy":"none");}
    public String owner(){return storage.getString(profile()+".owner","");}
    public String channel(){return storage.getString(profile()+".channel","");}
    public String avatar(){return storage.getString(profile()+".avatar","");}
    public boolean present(){return !storage.getString(profile(),"").isEmpty();}
    public String name(){return storage.getString(profile()+".name","Session saved; verification pending");}
    public boolean verified(){return present()&&System.currentTimeMillis()-storage.getLong(profile()+".verified",0)<6*60*60*1000L;}
    public String activeAccount(){return storage.getString(profile()+".active_account","");}
    public boolean hasSavedAccounts(){return !storage.getString(profile()+".accounts","[]").equals("[]");}
    private boolean current(String id,String revision){return id.equals(profile())&&revision.equals(revision());}
    private void require(String id,String revision)throws Exception{if(!current(id,revision))throw new YoutubeRepository.ApiException("Account changed during verification; retry.");}
    private javax.crypto.SecretKey key()throws Exception{KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);String alias="simpletoob-web-session";if(ks.containsAlias(alias))return (javax.crypto.SecretKey)ks.getKey(alias,null);KeyGenerator g=KeyGenerator.getInstance("AES","AndroidKeyStore");g.init(new KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());return g.generateKey();}
    private String seal(String text)throws Exception{if(codec!=null)return codec.seal(text);Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.ENCRYPT_MODE,key());return Base64.encodeToString(cipher.getIV(),Base64.NO_WRAP)+":"+Base64.encodeToString(cipher.doFinal(text.getBytes(StandardCharsets.UTF_8)),Base64.NO_WRAP);}
    private String open(String text)throws Exception{if(codec!=null)return codec.open(text);String[] parts=text.split(":",2);Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.DECRYPT_MODE,key(),new GCMParameterSpec(128,Base64.decode(parts[0],Base64.NO_WRAP)));return new String(cipher.doFinal(Base64.decode(parts[1],Base64.NO_WRAP)),StandardCharsets.UTF_8);}
    private YoutubeAccountProtocol.Session decode(String text)throws Exception{return YoutubeAccountProtocol.stored(text.isEmpty()?"":open(text),prefs.number("auth_user",0));}
    public String read()throws Exception{return readSession().cookies;}
    public YoutubeAccountProtocol.Session readSession()throws Exception{return decode(storage.getString(profile(),""));}
    private List<SavedAccounts.Entry> entries(String profile)throws Exception{return SavedAccounts.parse(storage.getString(profile+".accounts","[]"));}
    List<SavedAccounts.Entry> savedAccounts()throws Exception{return entries(profile());}
    /** Preserve the active legacy slot without changing its revision or imported collections. Workers only. */
    synchronized void archiveCurrent()throws Exception{
        if(!present())return;String id=profile(),raw=storage.getString(id,"");List<SavedAccounts.Entry> rows=entries(id);
        SavedAccounts.Entry old=SavedAccounts.find(rows,activeAccount());AccountCollections.Identity identity=new AccountCollections.Identity(name(),avatar(),owner(),channel());
        if(old==null)old=SavedAccounts.matching(rows,identity);String accountId=old==null?UUID.randomUUID().toString():old.id,browserName=old==null?"":old.browser;
        try{browserName=decode(raw).browserProfile;}catch(Exception corrupted){/* Keep the encrypted record available for explicit reauthentication/removal. */}
        SavedAccounts.put(rows,new SavedAccounts.Entry(accountId,identity.name,identity.avatar,identity.owner,identity.channel,browserName,storage.getLong(id+".verified",0)));
        String key=SavedAccounts.key(id,accountId),previous=accounts.getString(key,null);writeAccount(key,raw);
        try{commit(storage.edit().putString(id+".accounts",SavedAccounts.json(rows)).putString(id+".active_account",accountId),id);}catch(Exception failed){restoreAccount(key,previous);throw failed;}
    }
    synchronized YoutubeAccountProtocol.Session savedSession(String profile,String revision,String accountId)throws Exception{
        require(profile,revision);if(SavedAccounts.find(entries(profile),accountId)==null)throw new YoutubeRepository.ApiException("That saved account was removed.");
        String value=accounts.getString(SavedAccounts.key(profile,accountId),"");if(value.isEmpty())throw new YoutubeRepository.ApiException("Sign in to this account again.");return decode(value);
    }
    /** Locally activate a previously verified snapshot, retaining its original verification age. */
    synchronized boolean activateSaved(String profile,String revision,String accountId)throws Exception{
        if(!current(profile,revision))return false;archiveCurrent();List<SavedAccounts.Entry> rows=entries(profile);SavedAccounts.Entry row=SavedAccounts.find(rows,accountId);if(row==null)return false;
        String value=accounts.getString(SavedAccounts.key(profile,accountId),"");YoutubeAccountProtocol.Session session=decode(value);validate(session);require(profile,revision);
        commit(active(storage.edit(),profile,value,row,UUID.randomUUID().toString()),profile);notifyChanged();return true;
    }
    public void save(String cookies)throws Exception{save(profile(),cookies);}
    public void save(String savedProfile,String cookies)throws Exception{save(savedProfile,cookies,prefs.number("auth_user",0),"");}
    public synchronized void save(String profile,String cookies,int account,String delegated)throws Exception{
        YoutubeAccountProtocol.Session session=new YoutubeAccountProtocol.Session(cookies,account,delegated,true);validate(session);
        if(profile.equals(profile()))archiveCurrent();String value=seal(YoutubeAccountProtocol.session(session).toString());SharedPreferences.Editor edit=storage.edit().putString(profile,value).putString(profile+".revision",UUID.randomUUID().toString());clearIdentity(edit,profile);commit(edit,profile);notifyChanged();
    }
    public synchronized boolean saveVerified(String profile,String expectedRevision,YoutubeAccountProtocol.Session session,AccountCollections.Identity identity)throws Exception{
        if(!current(profile,expectedRevision))return false;if(identity==null||identity.name.isEmpty())throw new IllegalArgumentException("YouTube did not confirm the selected account");validate(session);archiveCurrent();
        List<SavedAccounts.Entry> rows=entries(profile);SavedAccounts.Entry matched=SavedAccounts.matching(rows,identity);String accountId=matched==null?UUID.randomUUID().toString():matched.id;
        String owner=matched!=null&&!matched.owner.isEmpty()?matched.owner:identity.owner;
        SavedAccounts.Entry row=new SavedAccounts.Entry(accountId,identity.name,identity.avatar,owner,identity.channel,session.browserProfile,System.currentTimeMillis());
        String value=seal(YoutubeAccountProtocol.session(session).toString());require(profile,expectedRevision);
        String key=SavedAccounts.key(profile,accountId),previous=accounts.getString(key,null);writeAccount(key,value);
        SavedAccounts.put(rows,row);SharedPreferences.Editor edit=active(storage.edit(),profile,value,row,UUID.randomUUID().toString()).putString(profile+".accounts",SavedAccounts.json(rows));
        try{commit(edit,profile);}catch(Exception failed){restoreAccount(key,previous);throw failed;}
        notifyChanged();return true;
    }
    synchronized boolean useLocal(String profile,String revision)throws Exception{
        if(!current(profile,revision))return false;archiveCurrent();require(profile,revision);SharedPreferences.Editor edit=storage.edit().remove(profile).putString(profile+".revision",UUID.randomUUID().toString());clearIdentity(edit,profile);commit(edit,profile);notifyChanged();return true;
    }
    synchronized boolean forget(String profile,String revision,String accountId)throws Exception{
        if(!current(profile,revision))return false;archiveCurrent();List<SavedAccounts.Entry> rows=entries(profile);SavedAccounts.Entry row=SavedAccounts.find(rows,accountId);if(row==null)return false;
        rows.remove(row);require(profile,revision);boolean active=accountId.equals(storage.getString(profile+".active_account",""));SharedPreferences.Editor edit=storage.edit().putString(profile+".accounts",SavedAccounts.json(rows));
        if(active){edit.remove(profile).putString(profile+".revision",UUID.randomUUID().toString());clearIdentity(edit,profile);}commit(edit,profile);accounts.edit().remove(SavedAccounts.key(profile,accountId)).commit();
        boolean referenced=false;for(SavedAccounts.Entry other:rows)if(other.browser.equals(row.browser))referenced=true;
        if(browser!=null&&!referenced)browser.retire(row.browser);if(active)notifyChanged();return true;
    }
    public synchronized void clear()throws Exception{String profile=profile(),revision=revision();archiveCurrent();String account=activeAccount();if(!account.isEmpty())forget(profile,revision,account);else useLocal(profile,revision);}
    synchronized boolean updateBrowser(String profile,String expected,YoutubeAccountProtocol.Session session)throws Exception{if(!current(profile,expected)||!present())return false;String value=seal(YoutubeAccountProtocol.session(session).toString());if(!current(profile,expected))return false;commit(storage.edit().putString(profile,value),profile);return true;}
    public synchronized boolean setChannel(String profile,String revision,String channel){String valid=ChannelUrls.parse(channel);if(valid==null||!current(profile,revision))return false;return storage.edit().putString(profile+".channel",valid).commit();}
    public synchronized boolean setIdentity(String profile,String revision,AccountCollections.Identity identity){
        if(!current(profile,revision))return false;String owner=identity.owner;
        try{SavedAccounts.Entry entry=SavedAccounts.find(entries(profile),storage.getString(profile+".active_account",""));if(entry!=null){if((!entry.owner.isEmpty()||!entry.channel.isEmpty())&&!entry.matches(identity))return false;if(!entry.owner.isEmpty())owner=entry.owner;}}catch(Exception invalid){return false;}
        SharedPreferences.Editor edit=storage.edit().putString(profile+".owner",owner).putString(profile+".avatar",identity.avatar).putString(profile+".name",identity.name).putLong(profile+".verified",System.currentTimeMillis());if(!identity.channel.isEmpty())edit.putString(profile+".channel",identity.channel);else if(!owner.equals(owner()))edit.remove(profile+".channel");return edit.commit();
    }
    public void setName(String profile,String name){storage.edit().putString(profile+".name",name).putLong(profile+".verified",System.currentTimeMillis()).apply();}
    private static void validate(YoutubeAccountProtocol.Session session){String c=session.cookies;if(c==null||c.length()>65536||c.contains("\r")||c.contains("\n")||WebJson.cookie(c,"SAPISID").isEmpty()&&WebJson.cookie(c,"__Secure-3PAPISID").isEmpty())throw new IllegalArgumentException("YouTube hasn't provided a signed-in session yet.");}
    private void writeAccount(String key,String value){String previous=accounts.getString(key,null);if(accounts.edit().putString(key,value).commit())return;restoreAccount(key,previous);throw new IllegalStateException("Couldn't save account");}
    private void restoreAccount(String key,String previous){SharedPreferences.Editor edit=accounts.edit();if(previous==null)edit.remove(key);else edit.putString(key,previous);edit.commit();}
    private static void clearIdentity(SharedPreferences.Editor edit,String id){for(String suffix:new String[]{".channel",".owner",".avatar",".name",".verified",".active_account"})edit.remove(id+suffix);}
    private static SharedPreferences.Editor active(SharedPreferences.Editor edit,String id,String value,SavedAccounts.Entry row,String revision){return edit.putString(id,value).putString(id+".revision",revision).putString(id+".active_account",row.id).putString(id+".channel",row.channel).putString(id+".owner",row.owner).putString(id+".avatar",row.avatar).putString(id+".name",row.name).putLong(id+".verified",row.verified);}
    /** Android can update the memory view even when a disk commit fails. Restore that view on failure. */
    private void commit(SharedPreferences.Editor edit,String profile){
        Map<String,?> values=storage.getAll();if(edit.commit())return;SharedPreferences.Editor rollback=storage.edit();
        for(String suffix:new String[]{"",".revision",".active_account",".channel",".owner",".avatar",".name",".verified",".accounts"}){String key=profile+suffix;Object value=values.get(key);if(value instanceof String)rollback.putString(key,(String)value);else if(value instanceof Long)rollback.putLong(key,(Long)value);else rollback.remove(key);}rollback.commit();throw new IllegalStateException("Couldn't save session");
    }
}
