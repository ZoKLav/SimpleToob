package com.simpletoob.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.net.http.SslError;
import android.os.Bundle;
import android.os.Message;
import android.view.*;
import android.webkit.*;
import android.widget.FrameLayout;
import java.util.*;
import java.util.function.Consumer;

/** Reusable browser tab. The host supplies navigation policy and its native frontend. */
final class BrowserTab extends FrameLayout {
    interface Client {
        boolean navigate(WebView page,WebResourceRequest request);
        default boolean permits(String url){return true;}
        default WebResourceResponse resource(WebResourceRequest request){return null;}
        default boolean allowWindow(WebView opener){return true;}
        default void input(){}
        default void changed(WebView page){}
        default void started(WebView page,String url){}
        default void finished(WebView page,String url){}
        default void progress(WebView page,int value){}
        default void issue(WebView page,String description){}
        default void closed(boolean mainWindow){}
        default void rendererStopped(boolean mainWindow){}
    }
    private static final int MAX_WINDOWS=3;
    private final Consumer<WebView> configure;private final Client client;
    private final List<Page> pages=new ArrayList<>();private Page primary,active;private boolean disposed;
    private static final class Page {final WebView view;String url;boolean shown,dead;Page(WebView v){view=v;}}
    BrowserTab(Context context,Consumer<WebView> configure,Client client){
        super(context);this.configure=configure;this.client=client;primary=create(true);active=primary;primary.shown=true;primary.view.setVisibility(VISIBLE);
        trace("browser-created",primary.view,null,0);
    }
    static int windowId(WebView view){return view==null?0:System.identityHashCode(view);}
    private static void trace(String event,WebView view,String url,int value){LoginTrace.record(event,url,windowId(view),value);}
    private Page create(boolean visible){
        WebView view=new WebView(getContext()){
            @Override public boolean onTouchEvent(MotionEvent event){if(event.getActionMasked()==MotionEvent.ACTION_DOWN)client.input();return super.onTouchEvent(event);}
            @Override public boolean onKeyUp(int key,KeyEvent event){client.input();return super.onKeyUp(key,event);}
        };
        // Configure the cookie profile before accessing WebSettings or navigating.
        configure.accept(view);view.setFocusableInTouchMode(true);
        view.getSettings().setSupportMultipleWindows(true);view.getSettings().setJavaScriptCanOpenWindowsAutomatically(true);
        Page page=new Page(view);pages.add(page);addView(view,new FrameLayout.LayoutParams(-1,-1));view.setVisibility(visible?VISIBLE:INVISIBLE);
        view.setWebViewClient(new WebViewClient(){
            @Override public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest request){
                if(request.isForMainFrame()&&!client.permits(request.getUrl().toString())){trace("resource-block-scope",v,request.getUrl().toString(),403);return new WebResourceResponse("text/plain","UTF-8",403,"Outside browser scope",Collections.emptyMap(),new java.io.ByteArrayInputStream(new byte[0]));}
                return client.resource(request);
            }
            @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest request){
                // Script-created blank helper windows must work without covering the form behind them.
                if(page!=primary&&blank(request.getUrl().toString()))return false;
                return client.navigate(v,request);
            }
            @Override public void onPageStarted(WebView v,String url,Bitmap icon){
                if(disposed||page.dead)return;
                page.url=url;
                trace("page-start",v,url,page==active?1:0);
                if(!client.permits(url)){trace("page-block-scope",v,url,0);v.stopLoading();if(page==active)client.issue(v,"This link leaves the account window.");return;}
                if(page!=primary&&!blank(url))activate(page);
                if(page==active)client.started(v,url);
            }
            @Override public void onPageFinished(WebView v,String url){page.url=url;trace("page-finished",v,url,page==active?1:0);if(!disposed&&!page.dead&&page==active)client.finished(v,url);}
            @Override public void doUpdateVisitedHistory(WebView v,String url,boolean reload){page.url=url;trace("history-update",v,url,reload?1:0);}
            @Override public void onReceivedError(WebView v,WebResourceRequest request,WebResourceError error){if(request.isForMainFrame()){trace("network-error",v,request.getUrl().toString(),error.getErrorCode());if(String.valueOf(error.getDescription()).contains("net::ERR_ABORTED"))trace("network-aborted",v,request.getUrl().toString(),0);if(page==active)client.issue(v,"The account page couldn't load. You can retry from the menu.");}}
            @Override public void onReceivedHttpError(WebView v,WebResourceRequest request,WebResourceResponse response){if(request.isForMainFrame()){trace("http-error",v,request.getUrl().toString(),response.getStatusCode());if(page==active)client.issue(v,"Account page returned HTTP "+response.getStatusCode()+".");}}
            @Override public void onReceivedSslError(WebView v,SslErrorHandler handler,SslError error){trace("certificate-error",v,error.getUrl(),error.getPrimaryError());handler.cancel();if(page==active)client.issue(v,"The account page's secure connection couldn't be verified.");}
            @Override public boolean onRenderProcessGone(WebView v,RenderProcessGoneDetail detail){
                if(disposed)return true;boolean main=page==primary;trace("renderer-gone",v,page.url,detail.didCrash()?1:0);remove(page,false);client.rendererStopped(main);return true;
            }
        });
        view.setWebChromeClient(new WebChromeClient(){
            @Override public void onProgressChanged(WebView v,int progress){if(!disposed&&page==active)client.progress(v,progress);}
            @Override public boolean onCreateWindow(WebView opener,boolean dialog,boolean gesture,Message result){
                if(disposed||pages.size()>=MAX_WINDOWS){trace("window-denied-limit",opener,opener.getUrl(),pages.size());return false;}
                if(!client.allowWindow(opener)){trace("window-denied-scope",opener,opener.getUrl(),0);return false;}
                Page child=create(false);if(gesture)activate(child);
                trace("window-open",child.view,opener.getUrl(),gesture?1:0);
                WebView.WebViewTransport transport=(WebView.WebViewTransport)result.obj;transport.setWebView(child.view);result.sendToTarget();return true;
            }
            @Override public void onCloseWindow(WebView window){
                if(disposed||page.dead)return;
                trace("window-close",window,window.getUrl(),page==primary?1:0);
                // WebCore has already closed this window. Keeping the original view here leaves
                // an inert sign-in page on screen and never notifies the account handoff.
                boolean main=page==primary,foreground=page==active;remove(page,true);
                if(foreground&&active!=null)client.changed(active.view);
                client.closed(main);
            }
        });return page;
    }
    private static boolean blank(String url){return url==null||url.equals("about:blank")||url.startsWith("about:blank#");}
    private void activate(Page page){
        if(disposed||page.dead)return;if(active==page){page.view.setVisibility(VISIBLE);return;}if(active!=null&&!active.dead)active.view.setVisibility(INVISIBLE);
        trace("window-activate",page.view,page.view.getUrl(),0);
        active=page;page.shown=true;page.view.setVisibility(VISIBLE);page.view.bringToFront();client.changed(page.view);
    }
    private void remove(Page page,boolean stop){
        if(page.dead)return;trace("window-remove",page.view,page.url,stop?1:0);page.dead=true;pages.remove(page);removeView(page.view);if(stop)page.view.stopLoading();page.view.destroy();
        if(page==active){active=null;for(int i=pages.size()-1;i>=0;i--)if(pages.get(i).shown&&!pages.get(i).dead){activate(pages.get(i));break;}}
        if(page==primary)primary=null;
    }
    WebView current(){return active==null||active.dead?null:active.view;}
    void load(String url){
        if(disposed||primary==null)return;trace("load-request",primary.view,url,0);closeExtraWindows();activate(primary);primary.view.loadUrl(url);
    }
    void closeExtraWindows(){for(Page p:new ArrayList<>(pages))if(p!=primary)remove(p,true);if(primary!=null)activate(primary);}
    boolean back(){WebView page=current();if(page==null)return false;trace("back-request",page,page.getUrl(),0);if(page.canGoBack()){page.goBack();return true;}if(active!=primary){remove(active,true);if(active!=null)client.changed(active.view);return true;}return false;}
    boolean canForward(){return current()!=null&&current().canGoForward();}
    void forward(){if(canForward()){trace("forward-request",current(),current().getUrl(),0);current().goForward();}}
    void reload(){if(current()!=null){trace("reload-request",current(),current().getUrl(),0);current().reload();}}
    void pause(){trace("browser-pause",current(),current()==null?null:current().getUrl(),0);for(Page page:pages)if(!page.dead)page.view.onPause();}
    void resume(){trace("browser-resume",current(),current()==null?null:current().getUrl(),0);for(Page page:pages)if(!page.dead)page.view.onResume();}
    void save(Bundle out){if(current()!=null)current().saveState(out);}
    boolean restore(Bundle saved){return primary!=null&&primary.view.restoreState(saved)!=null;}
    void textZoom(int percent){for(Page page:pages)page.view.getSettings().setTextZoom(percent);}
    void dispose(){if(disposed)return;trace("browser-dispose",current(),current()==null?null:current().getUrl(),0);disposed=true;for(Page page:new ArrayList<>(pages))remove(page,true);pages.clear();active=null;primary=null;}
}
