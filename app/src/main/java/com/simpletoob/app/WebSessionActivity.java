package com.simpletoob.app;

import android.content.Intent;
import android.os.Bundle;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.Future;
import org.json.*;

/** A real interactive browser for authentication. Java workers use its session after verification. */
public final class WebSessionActivity extends BaseActivity {
    private BrowserTab browser;private FrameLayout browserPane;private LinearLayout ready,choices;private ListView choiceList;private TextView choiceNote;
    private TextView site,note,accountName;private ImageView avatar;private Button useAccount;private ProgressBar progress;
    private BrowserEngine.Login login;private String profile,revision;private boolean checking,saving,rendererLost,browserClosed,nativeMode;
    private String lastBrowserPage="";private int generation;private Future<?> verification;
    private YoutubeWebClient.BrowserAccount pending;private long checkedAt;
    private YoutubeWebClient.AccountMenu menu;
    private final LoginNavigation navigation=new LoginNavigation();
    private final android.os.Handler events=new android.os.Handler(android.os.Looper.getMainLooper());
    private android.window.OnBackInvokedCallback systemBack;
    public static void signIn(android.app.Activity a){open(a,AccountRoutes.SIGN_IN);}
    public static void addAccount(android.app.Activity a){a.startActivity(new Intent(a,WebSessionActivity.class).putExtra("url",AccountRoutes.SIGN_IN).putExtra("new_account",true));}
    public static void open(android.app.Activity a,String url){a.startActivity(new Intent(a,WebSessionActivity.class).putExtra("url",AccountRoutes.entry(url)).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP));}
    @Override public void onCreate(Bundle saved){
        super.onCreate(saved);LoginTrace.begin();profile=app.sessions.profile();revision=app.sessions.revision();
        LinearLayout root=ui.column();ui.root(root);LinearLayout toolbar=ui.toolbar(tr(R.string.ui_youtube_account_cba2dc),this::goBack);
        toolbar.addView(ui.icon("more",tr(R.string.ui_account_options_d67188),this::options));root.addView(toolbar);
        site=ui.text(tr(R.string.ui_connecting_fd3e79),12,ui.muted);site.setPadding(ui.dp(16),0,ui.dp(16),ui.dp(6));root.addView(site);
        progress=ui.progress(true);progress.setMax(100);root.addView(progress,new LinearLayout.LayoutParams(-1,ui.dp(3)));
        browserPane=new FrameLayout(this);root.addView(browserPane,new LinearLayout.LayoutParams(-1,0,1));
        ready=ui.column();ui.padded(ready);ready.setGravity(Gravity.CENTER_VERTICAL);ready.setVisibility(View.GONE);browserPane.addView(ready,new FrameLayout.LayoutParams(-1,-1));
        avatar=Avatars.view(this,ui);ready.addView(avatar,new LinearLayout.LayoutParams(ui.dp(64),ui.dp(64)));accountName=ui.heading("",23);ready.addView(accountName);
        note=ui.note("");ready.addView(note);ready.addView(ui.quiet(tx("Choose another Google account"),()->navigate(googleChooser())));ready.addView(ui.quiet(tx("Choose a YouTube channel"),this::requestChoices));ready.addView(ui.quiet(tx("Back to sign-in"),this::showBrowser));
        choices=ui.column();ui.padded(choices);choices.setVisibility(View.GONE);choices.addView(ui.heading(tx("Choose an account"),22));choiceNote=ui.note(tx("Choose the YouTube channel to use in SimpleToob."));choices.addView(choiceNote);choiceList=ui.list();choiceList.setDivider(null);choices.addView(choiceList,new LinearLayout.LayoutParams(-1,0,1));choices.addView(ui.quiet(tx("Back to sign-in"),this::showBrowser));browserPane.addView(choices,new FrameLayout.LayoutParams(-1,-1));
        LinearLayout footer=ui.column();footer.setPadding(ui.dp(16),ui.dp(8),ui.dp(16),ui.dp(10));useAccount=ui.button(tx("Finish sign-in"),true,this::finishSignIn);useAccount.setEnabled(false);footer.addView(useAccount,new LinearLayout.LayoutParams(-1,-2));root.addView(footer);
        String resume=saved==null?null:saved.getString("browser_name");Bundle state=saved==null?null:saved.getBundle("browser_state");
        boolean fresh=getIntent().getBooleanExtra("new_account",false)&&saved==null;
        work(app.login,()->app.browserEngine.beginLogin(profile,revision,resume,fresh),session->{
            login=session;browser=createBrowser();browserPane.addView(browser,0,new FrameLayout.LayoutParams(-1,-1));useAccount.setEnabled(true);
            if(state!=null&&session.browser.name.equals(resume)&&browser.restore(state)){updateSite(currentBrowser().getUrl(),"");return;}
            String target=getIntent().getBooleanExtra("new_account",false)?googleChooser():AccountRoutes.entry(getIntent().getStringExtra("url"));
            navigate(target);
        },failure->{updateSite(null,failure);useAccount.setText(tx("Retry"));useAccount.setEnabled(true);});
        if(android.os.Build.VERSION.SDK_INT>=33){systemBack=this::goBack;getOnBackInvokedDispatcher().registerOnBackInvokedCallback(android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT,systemBack);}
    }
    private BrowserTab createBrowser(){
        return new BrowserTab(this,page->{app.browserEngine.attach(page,login);page.getSettings().setTextZoom(app.prefs.number("login_text_zoom",100));},new BrowserTab.Client(){
            @Override public boolean permits(String url){return LoginNavigation.allowedPage(url)||LoginNavigation.helperPage(url);}
            @Override public void input(){navigation.reset();}
            @Override public boolean allowWindow(WebView opener){return !saving&&LoginNavigation.allowedPage(opener.getUrl());}
            @Override public boolean navigate(WebView page,WebResourceRequest request){
                String requested=request.getUrl().toString();int flags=(request.isForMainFrame()?1:0)|(request.hasGesture()?2:0)|(request.isRedirect()?4:0)|("POST".equals(request.getMethod())?8:0);
                LoginNavigation.Decision decision=LoginNavigation.decision(requested,page.getUrl(),request.isForMainFrame());
                if(!request.isForMainFrame()){trace(decision.action==LoginNavigation.Action.CONTINUE?"navigation-allow":"navigation-block-scope",page,requested,flags);return decision.action!=LoginNavigation.Action.CONTINUE;}
                if(navigation.stopped()){trace("navigation-block-loop",page,requested,flags);return true;}
                if(decision.action==LoginNavigation.Action.REWRITE){boolean follow=navigation.followAppRedirect();trace(follow?"app-redirect-start":"app-redirect-block",page,requested,flags);if(follow)page.loadUrl(decision.target);return true;}
                if(decision.action==LoginNavigation.Action.IGNORE){trace(LoginNavigation.helperPage(requested)?"navigation-ignore-helper":"navigation-ignore-same-page",page,requested,flags);return true;}
                if(decision.action==LoginNavigation.Action.BLOCK){trace("navigation-block-scope",page,requested,flags);updateSite(page.getUrl(),"This link leaves the account window.");return true;}
                trace("navigation-allow",page,requested,flags);
                return false;
            }
            @Override public void changed(WebView page){lastBrowserPage=page.getUrl();if(nativeMode)return;cancelVerification();ready.setVisibility(View.GONE);updateSite(lastBrowserPage,"");}
            @Override public void started(WebView page,String url){
                lastBrowserPage=url;app.browserEngine.remember(login,url);if(nativeMode)return;cancelVerification();
                if(!navigation.start(url,android.os.SystemClock.elapsedRealtime())){trace("page-block-loop",page,url,0);page.stopLoading();updateSite(url,"The site is repeating a redirect. Automatic navigation was stopped.");progress.setVisibility(View.INVISIBLE);return;}
                ready.setVisibility(View.GONE);page.setVisibility(View.VISIBLE);progress.setVisibility(View.VISIBLE);updateSite(url,"");
            }
            @Override public void finished(WebView page,String url){
                lastBrowserPage=url;if(nativeMode||checking)return;progress.setVisibility(View.INVISIBLE);updateSite(url,"");
            }
            @Override public void progress(WebView page,int percent){if(!nativeMode&&!checking){progress.setProgress(percent);progress.setVisibility(percent>=100?View.INVISIBLE:View.VISIBLE);}}
            @Override public void issue(WebView page,String error){if(!nativeMode){progress.setVisibility(View.INVISIBLE);updateSite(page.getUrl(),error);}}
            @Override public void closed(boolean mainWindow){
                if(!mainWindow)return;
                if(!nativeMode)cancelVerification();browserClosed=true;
                BrowserTab closed=browser;browser=null;
                if(closed!=null){browserPane.removeView(closed);closed.dispose();}
                if(!nativeMode){progress.setVisibility(View.INVISIBLE);useAccount.setEnabled(true);updateSite(lastBrowserPage,"The sign-in window closed. Tap Finish sign-in to check its session.");}
            }
            @Override public void rendererStopped(boolean mainWindow){
                if(!mainWindow)return;if(!nativeMode)cancelVerification();rendererLost=true;
                if(browser!=null){browserPane.removeView(browser);browser.dispose();browser=null;}
                if(!nativeMode){progress.setVisibility(View.INVISIBLE);useAccount.setText(tx("Retry"));useAccount.setEnabled(true);updateSite(null,"The browser renderer stopped. Tap Retry to reopen it.");}
            }
        });
    }
    private WebView currentBrowser(){return browser==null?null:browser.current();}
    private static void trace(String event,WebView page,String url,int value){LoginTrace.record(event,url,BrowserTab.windowId(page),value);}
    private boolean sameAccount(){return profile.equals(app.sessions.profile())&&revision.equals(app.sessions.revision());}
    private static boolean signedCookies(BrowserEngine.Login session){try{String cookies=session.browser.cookies.get("https://www.youtube.com/");return !WebJson.cookie(cookies,"SAPISID").isEmpty()||!WebJson.cookie(cookies,"__Secure-3PAPISID").isEmpty();}catch(Exception e){return false;}}
    private void updateSite(String url,String issue){String origin=LoginNavigation.origin(url);if(origin.equals("invalid address"))origin="";site.setText(origin+(issue.isEmpty()?"":"\n"+tx(issue)));}
    private void cancelVerification(){generation++;events.removeCallbacksAndMessages(null);if(verification!=null)verification.cancel(true);checking=false;pending=null;menu=null;if(useAccount!=null){useAccount.setText(tx("Finish sign-in"));useAccount.setEnabled(login!=null&&!saving);}}
    private void navigate(String url){
        if(saving||login==null)return;
        if(browser==null){rendererLost=false;browser=createBrowser();browserPane.addView(browser,0,new FrameLayout.LayoutParams(-1,-1));}
        nativeMode=false;browserClosed=false;cancelVerification();ready.setVisibility(View.GONE);choices.setVisibility(View.GONE);browser.setVisibility(View.VISIBLE);browser.resume();navigation.reset();browser.load(url);
    }
    private void showBrowser(){if(saving)return;if(browserClosed||rendererLost||browser==null){navigate(AccountRoutes.SIGN_IN);return;}nativeMode=false;cancelVerification();ready.setVisibility(View.GONE);choices.setVisibility(View.GONE);browser.setVisibility(View.VISIBLE);currentBrowser().setVisibility(View.VISIBLE);browser.resume();}
    private void finishSignIn(){
        trace("finish-tapped",currentBrowser(),lastBrowserPage,0);
        if(saving||checking)return;
        if(login==null){startActivity(new Intent(this,WebSessionActivity.class).putExtra("url",AccountRoutes.SIGN_IN));finish();return;}
        if(!sameAccount()){updateSite(lastBrowserPage,"The selected account changed. Reopen this window.");return;}
        if(pending!=null){saveAccount();return;}
        if(nativeMode&&menu!=null){if(!menu.fresh()){requestChoices();return;}if(menu.choices.size()==1)choose(menu,menu.choices.get(0),true);return;}
        if(rendererLost){navigate(AccountRoutes.SIGN_IN);return;}requestChoices();
    }
    private void requestChoices(){
        if(menu!=null&&!checking&&menu.fresh()){showChoices(menu);return;}if(menu!=null&&!menu.fresh())showBrowser();
        verify(true);
    }
    private void verify(boolean manual){
        WebView page=currentBrowser();if(page==null&&!browserClosed||login==null||checking||saving||!sameAccount())return;
        String url=page==null?lastBrowserPage:page.getUrl();
        boolean signed=signedCookies(login);
        if(!LoginNavigation.canInspect(signed,manual)){
            trace(signed?"verify-no-context":"verify-no-cookie",page,url,manual?1:0);
            if(browserClosed){progress.setVisibility(View.INVISIBLE);useAccount.setEnabled(true);useAccount.setText(tx("Retry"));updateSite(url,"The sign-in window closed before a YouTube session was available. Tap Retry to reopen it.");}
            else if(manual)updateSite(url,"Finish Google's sign-in steps first. Passwords and security checks are handled by the page.");return;
        }
        trace("verify-start",page,url,1);checking=true;pending=null;useAccount.setEnabled(false);useAccount.setText(tr(R.string.ui_checking_account_d9e59d));progress.setVisibility(View.VISIBLE);final int attempt=++generation;
        Integer explicit=null;try{explicit=YoutubeAccountProtocol.urlAccount(url);}catch(Exception ignored){}final Integer hint=explicit;
        // Google can finish its work without navigating the top-level window to YouTube.
        // Only the explicit Finish action inspects the scoped cookie store;
        // only a verified identity can reach the account confirmation/save path.
        if(page==null||!LoginNavigation.selectionContext(url)){dispatchVerification(attempt,null,hint,null,manual);return;}
        final Runnable fallback=()->dispatchVerification(attempt,null,hint,null,manual);
        // Read only the selected YouTube account metadata. No credentials, form fields or synthetic clicks.
        String script="""
            (()=>{
                const g=window.ytcfg,old=(window.yt||{}).config_||{};
                if(!g&&!Object.keys(old).length)return null;
                const get=k=>g?(g.get?g.get(k):(g.data_||{})[k]):old[k];
                const context=get('INNERTUBE_CONTEXT'),user=(context||{}).user||{};
                return JSON.stringify({account:get('SESSION_INDEX'),delegated:get('DELEGATED_SESSION_ID')||user.onBehalfOfUser||'',
                    loggedIn:get('LOGGED_IN'),context:context||null,visitor:get('VISITOR_DATA')||'',identity:get('ID_TOKEN')||'',agent:navigator.userAgent});
            })()
            """;
        final boolean[] dispatched={false};Runnable once=()->{if(!dispatched[0]){dispatched[0]=true;fallback.run();}};
        try{page.evaluateJavascript(script,result->{
            if(attempt!=generation||!checking||dispatched[0])return;dispatched[0]=true;
            try{
                if(result!=null&&result.length()>1024*1024)throw new JSONException("Page context too large");
                Object value=new JSONArray("["+result+"]").opt(0);JSONObject config=null;YoutubeAccountProtocol.Session selection=null;
                if(value instanceof String){
                    JSONObject meta=new JSONObject((String)value);JSONObject context=meta.optJSONObject("context"),client=context==null?null:context.optJSONObject("client");
                    if(meta.has("loggedIn")&&!meta.isNull("loggedIn")&&!meta.optBoolean("loggedIn",true))throw new AccountBootstrap.Failure(AccountBootstrap.Fault.SIGNED_OUT);
                    if(client!=null&&Arrays.asList("WEB","MWEB").contains(client.optString("clientName"))&&(meta.has("account")&&!meta.isNull("account")||hint!=null)){
                        config=AccountBootstrap.browserConfig(meta,url);selection=AccountBootstrap.selection("",config);
                    }else if(meta.has("account")&&!meta.isNull("account"))selection=YoutubeAccountProtocol.pageSelection(meta,url,"");
                    if(selection!=null)selection=new YoutubeAccountProtocol.Session("",selection.account,selection.delegated,true,"",meta.optString("agent",""),"");
                }
                dispatchVerification(attempt,selection,hint,config,manual);
            }catch(Exception invalid){String code=LoginTrace.failure(LoginTrace.Check.PAGE_METADATA,invalid);checkFailure(attempt,"Couldn't read the selected account from YouTube. ["+code+"]",manual);}
        });}catch(RuntimeException unavailable){once.run();}
        events.postDelayed(()->{if(attempt==generation&&checking)once.run();},2000);
    }
    private void dispatchVerification(int attempt,YoutubeAccountProtocol.Session selected,Integer hint,JSONObject pageConfig,boolean manual){
        if(attempt!=generation||!checking)return;
        verification=work(app.login,()->{
            YoutubeAccountProtocol.Session seed=selected==null?new YoutubeAccountProtocol.Session("",hint==null?0:hint,"",false):selected;
            YoutubeAccountProtocol.Session candidate=LoginTrace.check(LoginTrace.Check.COOKIE_SNAPSHOT,()->app.browserEngine.candidate(login,seed));
            LoginTrace.record("session-snapshot",null,0,candidate.selection?1:0);
            return new YoutubeWebClient(app.sessions,app.prefs).browserPin(profile,revision).inspectBrowserMenu(candidate,hint,pageConfig);
        },result->{
            if(attempt!=generation||!checking||!sameAccount())return;checking=false;showChoices(result);
        },failure->checkFailure(attempt,failure,manual));
    }
    private void showChoices(YoutubeWebClient.AccountMenu result){
        menu=result;pending=null;nativeMode=true;if(browser!=null){browser.setVisibility(View.INVISIBLE);browser.pause();}ready.setVisibility(View.GONE);choices.setVisibility(View.VISIBLE);choices.bringToFront();choiceNote.setText(tx("Choose the YouTube channel to use in SimpleToob."));List<AccountSwitcherActivity.Row> rows=new ArrayList<>();for(AccountChoices.Choice choice:result.choices)rows.add(new AccountSwitcherActivity.Row(choice.name,choice.subtitle,choice.avatar,choice.selected));choiceList.setEnabled(true);choiceList.setAdapter(AccountSwitcherActivity.adapter(this,rows));choiceList.setOnItemClickListener((parent,view,position,id)->choose(result,result.choices.get(position)));progress.setVisibility(View.INVISIBLE);useAccount.setEnabled(result.choices.size()==1);useAccount.setText(tx(result.choices.size()==1?"Use this account":"Choose an account"));updateSite(null,"Choose an account");
    }
    private void choose(YoutubeWebClient.AccountMenu result,AccountChoices.Choice choice){choose(result,choice,false);}
    private void choose(YoutubeWebClient.AccountMenu result,AccountChoices.Choice choice,boolean confirmWhenVerified){
        if(checking||saving||!sameAccount())return;checking=true;choiceList.setEnabled(false);useAccount.setEnabled(false);choiceNote.setText(tx("Checking the selected channel…"));progress.setVisibility(View.VISIBLE);int attempt=++generation;
        verification=work(app.login,()->new YoutubeWebClient(app.sessions,app.prefs).browserPin(profile,revision).inspectChoice(result,choice),verified->{if(attempt!=generation||!checking||!sameAccount())return;checking=false;pending=verified;checkedAt=android.os.SystemClock.elapsedRealtime();choiceList.setEnabled(true);choices.setVisibility(View.GONE);ready.setVisibility(View.VISIBLE);ready.bringToFront();accountName.setText(verified.identity.name);note.setText(tx("Use this account in SimpleToob?"));app.avatars.image(verified.identity.avatar,avatar,ui.muted);progress.setVisibility(View.INVISIBLE);useAccount.setEnabled(true);useAccount.setText(tr(R.string.ui_use_this_account_d5d543));trace("verify-ready",currentBrowser(),lastBrowserPage,0);updateSite(null,"Account ready");if(confirmWhenVerified)saveAccount();},failure->{choiceList.setEnabled(true);checkFailure(attempt,failure,true);});
    }
    private void checkFailure(int attempt,String failure,boolean manual){if(attempt!=generation||!checking)return;trace("verify-failed",currentBrowser(),lastBrowserPage,0);checking=false;progress.setVisibility(View.INVISIBLE);if(nativeMode)choiceNote.setText(tx(failure));useAccount.setEnabled(menu==null||menu.choices.size()==1);useAccount.setText(tx(menu==null?"Try again":menu.choices.size()==1?"Use this account":"Choose an account"));updateSite(currentBrowser()==null?lastBrowserPage:currentBrowser().getUrl(),failure);}
    private void saveAccount(){
        if(pending==null||saving)return;if(android.os.SystemClock.elapsedRealtime()-checkedAt>120000){pending=null;showChoices(menu);return;}
        trace("account-save-start",currentBrowser(),lastBrowserPage,0);saving=true;useAccount.setEnabled(false);progress.setVisibility(View.VISIBLE);YoutubeWebClient.BrowserAccount selected=pending;String oldOwner=app.sessions.owner();
        work(app.login,()->{
            YoutubeAccountProtocol.Session fresh=selected.session;
            LoginTrace.check(LoginTrace.Check.SAVE_SESSION,()->{if(!app.sessions.saveVerified(profile,revision,fresh,selected.identity))throw new YoutubeRepository.ApiException("Account changed during verification; retry.");return true;});
            login.committed=fresh.browserProfile.equals(login.browser.name);app.web.invalidate();return selected.identity;
        },identity->{trace("account-save-complete",currentBrowser(),lastBrowserPage,0);saving=false;toast(tr(R.string.ui_signed_in_as_1_s_aff3e2,identity.name));app.imports.accountSelected(!oldOwner.equals(app.sessions.owner()));finish();},failure->{saving=false;useAccount.setEnabled(true);progress.setVisibility(View.INVISIBLE);note.setText(failure);});
    }
    private static String googleChooser(){return "https://accounts.google.com/AccountChooser?service=youtube&continue=https%3A%2F%2Fwww.youtube.com%2Fsignin";}
    private void options(){
        String[] choices={"Reload sign-in","Choose another Google account","Choose a YouTube channel","Start a clean sign-in","Page text size","Sign-in diagnostics","Close"};
        ui.dialog().setTitle(tr(R.string.ui_account_options_d67188)).setItems(I18n.labels(this,choices),(dialog,index)->{
            if(saving)return;
            if(index==0)navigate(AccountRoutes.SIGN_IN);else if(index==1)navigate(googleChooser());else if(index==2)requestChoices();
            else if(index==3){cancelVerification();BrowserEngine.Login old=login;if(browser!=null){browserPane.removeView(browser);browser.dispose();browser=null;}login=null;useAccount.setEnabled(false);work(app.login,()->{app.browserEngine.end(old,false);return app.browserEngine.beginLogin(profile,revision,null,true);},fresh->{login=fresh;rendererLost=false;browserClosed=false;browser=createBrowser();browserPane.addView(browser,0,new FrameLayout.LayoutParams(-1,-1));navigate(AccountRoutes.SIGN_IN);},failure->{updateSite(null,failure);useAccount.setEnabled(true);useAccount.setText(tx("Retry"));});}
            else if(index==4)ui.dialog().setTitle(tr(R.string.ui_page_text_size_9cbed6)).setItems(new String[]{"100%","115%","130%","150%"},(d,i)->{int zoom=new int[]{100,115,130,150}[i];app.prefs.put("login_text_zoom",zoom);if(browser!=null)browser.textZoom(zoom);}).show();
            else if(index==5)showSignInDiagnostics();
            else finish();
        }).show();
    }
    private void showSignInDiagnostics(){
        android.content.pm.PackageInfo engine=WebView.getCurrentWebViewPackage();
        String report="SimpleToob "+AppVersion.name(this)+" ("+AppVersion.code(this)+")\nWebView: "+(engine==null?"unknown":engine.packageName+" "+engine.versionName)
            +"\nBrowser windows: "+(browser==null?0:browser.getChildCount())+"\nChecking="+checking+", ready="+(pending!=null)+", rendererLost="+rendererLost+"\n\n"+LoginTrace.report();
        ui.dialog().setTitle(tx("Sign-in diagnostics")).setMessage(report).setNeutralButton(tx("Copy report"),(dialog,which)->{
            android.content.ClipboardManager clipboard=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
            clipboard.setPrimaryClip(android.content.ClipData.newPlainText("SimpleToob sign-in diagnostics",report));toast(tx("Copied"));
        }).setPositiveButton(tx("Close"),null).show();
    }
    private void goBack(){if(saving)return;if(nativeMode){showBrowser();return;}if(browser!=null&&!rendererLost){cancelVerification();navigation.reset();if(browser.back())return;}finish();}
    @Override public void onBackPressed(){goBack();}
    @Override protected void onSaveInstanceState(Bundle out){if(login!=null){out.putString("browser_name",login.browser.name);if(browser!=null&&!rendererLost){Bundle state=new Bundle();browser.save(state);out.putBundle("browser_state",state);}}super.onSaveInstanceState(out);}
    @Override protected void onPause(){trace("activity-pause",currentBrowser(),lastBrowserPage,0);if(browser!=null&&!rendererLost)browser.pause();super.onPause();}
    @Override protected void onResume(){super.onResume();trace("activity-resume",currentBrowser(),lastBrowserPage,0);if(browser!=null&&!rendererLost&&!nativeMode)browser.resume();}
    @Override protected void onDestroy(){
        trace("activity-destroy",currentBrowser(),lastBrowserPage,isChangingConfigurations()?1:0);
        events.removeCallbacksAndMessages(null);generation++;if(verification!=null)verification.cancel(true);
        if(android.os.Build.VERSION.SDK_INT>=33&&systemBack!=null)getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback(systemBack);
        if(browser!=null){browser.dispose();browser=null;}
        BrowserEngine.Login old=login;if(old!=null&&!isChangingConfigurations()&&!recreationPending){try{app.disk.execute(()->app.browserEngine.end(old,old.committed));}catch(java.util.concurrent.RejectedExecutionException ignored){}}
        super.onDestroy();
    }
}
