package com.kage.reader;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.net.http.SslError;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.webkit.*;
import android.widget.*;
import com.kage.reader.core.BrowserSessions;
import com.kage.reader.sources.*;
import com.kage.reader.ui.Ui;
import org.jsoup.Jsoup;
import java.util.concurrent.*;

/** Full-screen, user-operated Cloudflare/browser verification. Challenges are never solved or bypassed by Yomi. */
public final class VerificationActivity extends Activity {
    private WebView browser;
    private TextView state;
    private View loading;
    private BrowserSessions sessions;
    private BrowserSessions.Pending request;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final ExecutorService probes=Executors.newSingleThreadExecutor();
    private boolean finished,checking,resumed;
    private int attempts,stablePagePasses;
    // Read-only Cloudflare page-state probe adapted from Kotatsu's CF_STATE_JS.
    private static final String PAGE_STATE_JS="(function(){try{var href=(document.location&&document.location.href)||'';if(href===''||href==='about:blank')return 'wait';if(document.readyState!=='interactive'&&document.readyState!=='complete')return 'wait';var t=(document.title||'').toLowerCase();if(t.indexOf('attention required')!==-1||t.indexOf('access denied')!==-1)return 'error';if(t.indexOf('just a moment')!==-1||t.indexOf('un instant')!==-1||t.indexOf('einen moment')!==-1||t.indexOf('un momento')!==-1||t.indexOf('один момент')!==-1)return 'wait';var nodes=document.querySelectorAll('#challenge-running,#challenge-stage,#cf-challenge-running,.cf-browser-verification,#turnstile-wrapper,#cf-please-wait');for(var i=0;i<nodes.length;i++){var n=nodes[i],s=window.getComputedStyle(n);if(s.display==='none'||s.visibility==='hidden'||s.opacity==='0')continue;var r=n.getBoundingClientRect();if(r.width>0&&r.height>0)return 'wait';}var b=document.body;if(!b)return 'wait';if(b.children.length===0&&(b.textContent||'').trim().length===0)return 'wait';return 'ok';}catch(e){return 'wait';}})()";
    private final Runnable poll=()->checkSession();

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        sessions=KageApp.get().browserSessions();
        request=sessions.pending(getIntent().getLongExtra("requestId",-1));
        if(request==null){finish();return;}
        request.browserToken.onCancel(()->main.post(()->{if(!finished)end(request.success);}));

        LinearLayout root=Ui.vertical(this);
        root.setBackgroundColor(0xFF000000);
        root.addView(Ui.topBar(this,"Just a moment...",()->end(false)));
        TextView host=Ui.text(this,BrowserSessions.host(request.url),12,Ui.TEXT2,false);
        host.setPadding(Ui.dp(this,18),Ui.dp(this,4),Ui.dp(this,18),Ui.dp(this,8));
        root.addView(host);

        FrameLayout content=new FrameLayout(this);
        browser=new WebView(this);
        WebSettings settings=browser.getSettings();
        settings.setJavaScriptEnabled(true); // Required by the website's own Cloudflare challenge.
        settings.setDomStorageEnabled(true);
        settings.setUserAgentString(sessions.userAgent());
        settings.setAllowFileAccess(false);settings.setAllowContentAccess(false);
        settings.setAllowFileAccessFromFileURLs(false);settings.setAllowUniversalAccessFromFileURLs(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        settings.setGeolocationEnabled(false);settings.setSaveFormData(false);settings.setSupportMultipleWindows(false);
        // Keep Cloudflare's first-party and challenge/CDN subdomain cookies available to the WebView.
        // The shared BrowserSessions bridge exposes only cookies for hosts registered to this source.
        CookieManager.getInstance().setAcceptThirdPartyCookies(browser,true);
        browser.setWebChromeClient(new WebChromeClient(){
            @Override public void onPermissionRequest(PermissionRequest p){p.deny();}
        });
        browser.setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView view,WebResourceRequest r) {
                return r.isForMainFrame() && blocked(r.getUrl().toString());
            }
            @Override public boolean shouldOverrideUrlLoading(WebView view,String url){return blocked(url);}
            private boolean blocked(String url) {
                if(sessions.owns(request,url))return false;
                state.setText("Navigation outside this source is blocked.");return true;
            }
            @Override public void onReceivedSslError(WebView view,SslErrorHandler handler,SslError error) {
                handler.cancel();showLoadError("TLS certificate verification failed. Yomi will not ignore it.");
            }
            @Override public void onPageStarted(WebView view,String url,android.graphics.Bitmap icon) {
                stablePagePasses=0;
                if(!sessions.owns(request,url)) {view.stopLoading();showLoadError("Navigation outside this source is blocked.");return;}
                loading.setVisibility(View.VISIBLE);
            }
            @Override public void onPageFinished(WebView view,String url) {
                if(sessions.owns(request,url)) {
                    loading.setVisibility(View.GONE);
                    sessions.changed(request);
                    main.removeCallbacks(poll);main.postDelayed(poll,1500);
                }
            }
            @Override public void onReceivedError(WebView view,WebResourceRequest r,WebResourceError e) {
                if(r.isForMainFrame())showLoadError("Website verification page could not be loaded. Check your connection and retry.");
            }
            @Override public boolean onRenderProcessGone(WebView view,RenderProcessGoneDetail detail) {end(false);return true;}
        });
        content.addView(browser,new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout loadingBox=Ui.vertical(this);
        loadingBox.setGravity(Gravity.CENTER);
        loadingBox.setBackgroundColor(0xFF000000);
        ProgressBar spinner=new ProgressBar(this);
        loadingBox.addView(spinner,new LinearLayout.LayoutParams(Ui.dp(this,54),Ui.dp(this,54)));
        state=Ui.text(this,"Checking your browser...",15,Ui.TEXT,false);
        state.setGravity(Gravity.CENTER);
        state.setPadding(Ui.dp(this,16),Ui.dp(this,18),Ui.dp(this,16),0);
        loadingBox.addView(state);
        content.addView(loadingBox,new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.MATCH_PARENT));
        loading=loadingBox;
        root.addView(content,new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,0,1));
        setContentView(root);Ui.applySystemInsets(root);
        // The actual source page is rendered. Yomi does not inject scripts or automate CAPTCHA interaction.
        browser.loadUrl(request.url);
    }

    private void showLoadError(String message) {
        if(state!=null){state.setText(message);state.setTextColor(Ui.TEXT);}
        if(loading!=null)loading.setVisibility(View.VISIBLE);
    }

    private void checkSession() {
        if(finished || checking || !resumed || request==null)return;
        if(request.done.getCount()==0){end(request.success);return;}
        if(attempts++>=120){
            if(state!=null)state.setText("Complete the verification shown by the website. Yomi will return when this session is accepted.");
            return;
        }
        checking=true;
        // Do not accept a cookie change or a single transient page load. Wait until the
        // actual WebView has left the challenge and reports a stable, non-empty page.
        browser.evaluateJavascript(PAGE_STATE_JS,raw -> {
            if(finished){checking=false;return;}
            String pageState=raw==null?"wait":raw.replace("\"","").trim();
            if(!"ok".equals(pageState)){
                stablePagePasses=0;
                checking=false;
                if("error".equals(pageState) && state!=null)
                    state.setText("The website is still blocking this request. Complete any verification shown above.");
                if(resumed)main.postDelayed(poll,1500);
                return;
            }
            if(++stablePagePasses<3){
                checking=false;
                if(resumed)main.postDelayed(poll,800);
                return;
            }
            verifySessionRequest();
        });
    }

    private void verifySessionRequest() {
        probes.execute(()-> {
            boolean ok=false;
            try {
                sessions.flush();sessions.changed(request);
                HttpClient client=new HttpClient(8000,10000,1,0);
                client.setWebsiteSession(sessions);client.setInteractiveVerification(false);
                try {
                    HttpClient.TextResponse r=client.getText(request.url,request.headers,request.browserToken);
                    // The WebView's stable DOM state is source-agnostic; this second request
                    // confirms that the same URL is also reachable through YOMI's HTTP stack.
                    ok=sessions.owns(request,r.finalUrl);
                } catch(SourceException textError) {
                    // Reader-page URLs are binary. Confirm their response is an actual image.
                    if(textError.kind==SourceException.Kind.FORMAT) {
                        byte[] bytes=client.getBytes(request.url,request.headers,request.browserToken);
                        ok=isImage(bytes);
                    } else throw textError;
                }
            } catch(Exception ignored) { }
            final boolean success=ok;
            main.post(()-> {
                checking=false;if(finished)return;
                if(request.done.getCount()==0){end(request.success);return;}
                if(success){end(true);return;}
                stablePagePasses=0;
                if(state!=null && loading!=null && loading.getVisibility()!=View.GONE)
                    state.setText("Verification is not confirmed yet. Keep the website open or try again.");
                if(resumed)main.postDelayed(poll,2000);
            });
        });
    }


    private static boolean isImage(byte[] b) {
        if(b==null || b.length<8)return false;
        return (b[0]&255)==0x89 && b[1]=='P' && b[2]=='N' && b[3]=='G'
            || (b[0]&255)==0xFF && (b[1]&255)==0xD8
            || b[0]=='G' && b[1]=='I' && b[2]=='F'
            || b.length>=12 && b[0]=='R' && b[1]=='I' && b[2]=='F' && b[3]=='F'
                && b[8]=='W' && b[9]=='E' && b[10]=='B' && b[11]=='P';
    }

    private void end(boolean success) {
        if(finished)return;finished=true;
        if(request!=null)sessions.complete(request.id,success);
        main.removeCallbacksAndMessages(null);finish();
    }
    @Override protected void onResume(){super.onResume();resumed=true;if(request!=null)main.postDelayed(poll,1500);}
    @Override protected void onPause(){resumed=false;main.removeCallbacks(poll);super.onPause();}
    @Override public void onBackPressed(){end(false);}
    @Override protected void onDestroy() {
        if(!finished && request!=null)sessions.complete(request.id,false);
        main.removeCallbacksAndMessages(null);probes.shutdownNow();
        if(browser!=null){browser.stopLoading();browser.destroy();}
        super.onDestroy();
    }
}
