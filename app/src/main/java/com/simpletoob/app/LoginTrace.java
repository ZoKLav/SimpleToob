package com.simpletoob.app;

import java.util.ArrayDeque;
import java.util.Locale;
import java.util.Set;

/** Bounded app-side browser decisions. Never records form values, URL paths/queries,
 * headers, cookies, page contents, exception messages, or account identifiers. */
final class LoginTrace {
    enum Check { PAGE_METADATA, COOKIE_SNAPSHOT, LOGIN_CONTEXT, ACCOUNT_LIST, CHANNEL_SELECTION, CHANNEL_CONTEXT, CHANNEL_VERIFICATION, SAVE_SESSION }
    static final class CheckFailure extends Exception {CheckFailure(String message,Exception cause){super(message,cause);}}
    static <T>T check(Check check,java.util.concurrent.Callable<T> action)throws Exception{
        try{return action.call();}catch(CheckFailure recorded){throw recorded;}catch(Exception error){
            String code=failure(check,error),message;
            if(error instanceof AccountBootstrap.Failure&&((AccountBootstrap.Failure)error).fault==AccountBootstrap.Fault.SIGNED_OUT)message="YouTube has not finished signing in. Complete the remaining sign-in prompts, then retry.";
            else switch(check){case PAGE_METADATA:message="Couldn't read the selected YouTube account from the open page.";break;case COOKIE_SNAPSHOT:message="Couldn't read this sign-in window's session.";break;case LOGIN_CONTEXT:case CHANNEL_CONTEXT:message="Couldn't read YouTube's signed-in page context.";break;case ACCOUNT_LIST:message="Couldn't load the available YouTube accounts and channels.";break;case CHANNEL_SELECTION:message="Couldn't select that YouTube channel.";break;case CHANNEL_VERIFICATION:message="YouTube did not confirm the selected channel.";break;default:message="Couldn't save the selected account.";}
            throw new CheckFailure(message+" ["+code+"]",error);
        }
    }
    private static final int LIMIT=240;
    private static final Set<String> EVENTS=Set.of(
        "begin","browser-created","load-request","reload-request","back-request","forward-request",
        "navigation-allow","navigation-block-scope","navigation-block-loop","navigation-ignore-helper",
        "navigation-ignore-same-page","app-redirect-start","app-redirect-block",
        "resource-block-scope","page-start","page-finished","page-block-scope","page-block-loop",
        "window-open","window-denied-limit","window-denied-scope","window-close","window-activate",
        "renderer-gone","browser-pause","browser-resume","browser-dispose","window-remove",
        "http-error","network-error","network-aborted","certificate-error","history-update",
        "finish-tapped","verify-start","verify-no-cookie","verify-no-context","verify-ready","verify-failed",
        "menu-read-start","menu-ready","login-context-ready","channel-check-start","channel-current-snapshot","channel-verified","session-http","session-snapshot",
        "account-list-client","account-list-web-fallback","account-current-fallback","account-list-shape","account-list-rows","account-list-choices",
        "account-save-start","account-save-complete","activity-pause","activity-resume","activity-destroy");
    private static final ArrayDeque<String> rows=new ArrayDeque<>();
    private static long started=System.nanoTime();
    private static int dropped;
    private LoginTrace(){}
    static synchronized void begin(){rows.clear();dropped=0;started=System.nanoTime();record("begin",null,0,0);}
    static synchronized void record(String event,String url,int window,int value){
        if(!EVENTS.contains(event))return;
        if(rows.size()==LIMIT){rows.removeFirst();dropped++;}
        String origin=url==null?"none":LoginNavigation.origin(url);
        rows.addLast(String.format(Locale.ROOT,"%dms %s window=%d origin=%s value=%d",
            (System.nanoTime()-started)/1_000_000,event,window,origin,value));
    }
    static synchronized String report(){
        return "Browser cancellation trace\nOrigins only; no passwords, cookies, page content or URL parameters.\n"
            +"Navigation value flags: main=1, gesture=2, redirect=4, POST=8. Error values are Android WebView/HTTP codes.\n"
            +"Account checks include stage and fixed failure codes. session-http values are HTTP status codes; channel-check-start is 1 for the already selected channel, 0 for a switch.\n"
            +"account-list-client: WEB=1, MWEB=2. account-list-shape bits: responseContext=1, actions=2, contents=4, rows=8, sections=16, activeHeader=32. Row/choice values are counts only.\n"
            +"Earlier events dropped: "+dropped+"\n"+String.join("\n",rows);
    }
    static synchronized String failure(Check check,Throwable error){
        String reason=reason(error);String code=check.name()+"/"+reason;
        if(rows.size()==LIMIT){rows.removeFirst();dropped++;}
        rows.addLast(String.format(Locale.ROOT,"%dms account-check-failed stage=%s reason=%s",(System.nanoTime()-started)/1_000_000,check.name(),reason));return code;
    }
    private static String reason(Throwable error){
        if(error instanceof AccountBootstrap.Failure)return ((AccountBootstrap.Failure)error).fault.name();
        if(error instanceof AccountChoices.Failure)return ((AccountChoices.Failure)error).fault.name();
        if(error instanceof WebTransport.Failure)return ((WebTransport.Failure)error).fault.name();
        if(error instanceof WebTransport.StatusFailure)return "HTTP_"+((WebTransport.StatusFailure)error).code;
        if(error instanceof java.net.SocketTimeoutException)return "TIMEOUT";
        if(error instanceof javax.net.ssl.SSLException)return "TLS";
        if(error instanceof java.net.UnknownHostException)return "DNS";
        if(error instanceof java.io.InterruptedIOException||error instanceof InterruptedException)return "CANCELLED";
        if(error instanceof org.json.JSONException)return "INVALID_JSON_OR_CONTEXT";
        if(error instanceof java.io.IOException)return "CONNECTION";
        if(error instanceof IllegalStateException)return "BROWSER_OR_STORAGE";
        if(error instanceof IllegalArgumentException)return "INVALID_SELECTION";
        return "REQUEST_REJECTED";
    }
}
