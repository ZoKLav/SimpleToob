package com.simpletoob.app;

import java.util.ArrayDeque;
import java.util.Locale;
import java.util.Set;

/** Bounded app-side browser decisions. Never records form values, URL paths/queries,
 * headers, cookies, page contents, exception messages, or account identifiers. */
final class LoginTrace {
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
            +"Earlier events dropped: "+dropped+"\n"+String.join("\n",rows);
    }
}
