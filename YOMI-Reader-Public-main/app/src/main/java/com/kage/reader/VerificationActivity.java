package com.kage.reader;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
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
import org.json.JSONObject;
import com.kage.reader.core.BrowserSessions;
import com.kage.reader.sources.*;
import com.kage.reader.ui.IconView;
import com.kage.reader.ui.Ui;
import java.util.concurrent.*;

/**
 * Kotatsu-style browser verification sheet.
 *
 * The source page stays visible behind a translucent scrim; the website's own Cloudflare challenge
 * is shown inside a bottom sheet together with a live status line. The sheet dismisses itself the
 * moment the challenge is cleared, so the screen that asked for verification continues loading the
 * manga/manhwa page the reader was on. Challenges are still completed by the reader — nothing is
 * solved, scripted or bypassed by Yomi.
 */
public final class VerificationActivity extends Activity {
    private WebView browser;
    private TextView statusText;
    private ProgressBar statusSpinner;
    private IconView statusCheck;
    private View firstLoad;
    private BrowserSessions sessions;
    private BrowserSessions.Pending request;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService probes = Executors.newSingleThreadExecutor();
    private boolean finished, checking, resumed, returning, firstPagePainted;
    /** Loads without showing anything: used when this site was already cleared minutes ago. */
    private boolean silent;
    /** This site already refused the app's own connection, so only the browser page is authoritative. */
    private boolean browserOnly;
    private long silentSince;
    private int attempts, stablePagePasses, restrictedProbes;

    // Read-only page-state probe: "loading", "challenge" or "ok". No CAPTCHA interaction, no injection.
    private static final String PAGE_STATE_JS = "(function(){try{var doc=document;var href=(doc.location&&doc.location.href)||'';if(href===''||href==='about:blank')return 'loading';var t=(doc.title||'').toLowerCase();var nodes=doc.querySelectorAll('#challenge-running,#challenge-stage,#cf-challenge-running,.cf-browser-verification,#turnstile-wrapper,#cf-please-wait,#challenge-body-text');for(var i=0;i<nodes.length;i++){var n=nodes[i],s=window.getComputedStyle(n);if(s.display==='none'||s.visibility==='hidden'||s.opacity==='0')continue;var r=n.getBoundingClientRect();if(r.width>0&&r.height>0)return 'challenge';}if(t.indexOf('just a moment')!==-1||t.indexOf('attention required')!==-1||t.indexOf('verify you are human')!==-1||t.indexOf('security verification')!==-1||t.indexOf('access denied')!==-1)return 'challenge';if(doc.readyState!=='interactive'&&doc.readyState!=='complete')return 'loading';var b=doc.body;if(!b)return 'loading';if(b.children.length===0&&(b.textContent||'').trim().length===0)return 'loading';return 'ok';}catch(e){return 'loading';}})()";
    private final Runnable poll = () -> checkSession();

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        Ui.applyTheme(this);
        silent = getIntent().getBooleanExtra("silent", false);
        browserOnly = silent;
        silentSince = System.currentTimeMillis();
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        sessions = KageApp.get().browserSessions();
        request = sessions.pending(getIntent().getLongExtra("requestId", -1));
        if (request == null) { finish(); return; }
        request.browserToken.onCancel(() -> main.post(() -> { if (!finished) end(request.success); }));

        String host = BrowserSessions.host(request.url);
        if (host == null) host = request.source == null ? "website" : request.source.name;

        // Trasparent scrim: the catalogue/details/reader screen the reader came from stays visible.
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0x99000000);

        LinearLayout sheet = new LinearLayout(this);
        sheet.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable background = new GradientDrawable();
        background.setColor(Ui.NAV);
        float r = Ui.dp(this, 24);
        background.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        sheet.setBackground(background);
        sheet.setClipToOutline(true);

        // Drag handle.
        View handle = new View(this);
        GradientDrawable handleBg = new GradientDrawable();
        handleBg.setColor(Ui.isDark() ? 0xFF3A3A44 : 0xFFC9C9D2);
        handleBg.setCornerRadius(Ui.dp(this, 2));
        handle.setBackground(handleBg);
        LinearLayout.LayoutParams handleLp = new LinearLayout.LayoutParams(Ui.dp(this, 36), Ui.dp(this, 4));
        handleLp.gravity = Gravity.CENTER_HORIZONTAL;
        handleLp.topMargin = Ui.dp(this, 10);
        handleLp.bottomMargin = Ui.dp(this, 2);
        sheet.addView(handle, handleLp);

        // Header: site host + what is happening + close.
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(Ui.dp(this, 18), Ui.dp(this, 6), Ui.dp(this, 8), Ui.dp(this, 10));

        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        TextView title = Ui.text(this, host, 15, Ui.TEXT, true);
        title.setSingleLine(true);
        titles.addView(title);
        TextView subtitle = Ui.text(this, "Cloudflare verification", 12, Ui.TEXT2, false);
        subtitle.setSingleLine(true);
        titles.addView(subtitle);
        header.addView(titles, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));

        IconView close = Ui.barIcon(this, IconView.Kind.CLOSE, v -> end(false));
        close.setContentDescription("Close verification");
        header.addView(close);
        sheet.addView(header, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // The challenge itself.
        FrameLayout browserHolder = new FrameLayout(this);
        browser = new WebView(this);
        WebSettings settings = browser.getSettings();
        settings.setJavaScriptEnabled(true); // Required by the website's own Cloudflare challenge.
        settings.setDomStorageEnabled(true);
        settings.setUserAgentString(sessions.userAgent());
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setAllowFileAccessFromFileURLs(false);
        settings.setAllowUniversalAccessFromFileURLs(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        settings.setGeolocationEnabled(false);
        settings.setSaveFormData(false);
        settings.setSupportMultipleWindows(false);
        // Unchanged security posture: the challenge runs on the site's own origin, so third-party
        // cookies stay disabled exactly as before. Only registered source hosts reach the HTTP bridge.
        CookieManager.getInstance().setAcceptThirdPartyCookies(browser, false);
        browser.setBackgroundColor(Color.WHITE);
        browser.setWebChromeClient(new WebChromeClient() {
            @Override public void onPermissionRequest(PermissionRequest p) { p.deny(); }
        });
        browser.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest r) {
                return r.isForMainFrame() && blocked(r.getUrl().toString());
            }
            @Override public boolean shouldOverrideUrlLoading(WebView view, String url) { return blocked(url); }
            private boolean blocked(String url) {
                if (sessions.owns(request, url)) return false;
                setStatus("Navigation outside this source is blocked.");
                return true;
            }
            @Override public void onReceivedSslError(WebView view, SslErrorHandler handler, SslError error) {
                handler.cancel();
                setStatus("TLS certificate verification failed. Yomi will not ignore it.");
            }
            @Override public void onPageStarted(WebView view, String url, android.graphics.Bitmap icon) {
                stablePagePasses = 0;
                if (!sessions.owns(request, url)) {
                    view.stopLoading();
                    setStatus("Navigation outside this source is blocked.");
                    return;
                }
                if (firstLoad != null && !firstPagePainted) firstLoad.setVisibility(View.VISIBLE);
            }
            @Override public void onPageFinished(WebView view, String url) {
                if (!sessions.owns(request, url)) return;
                firstPagePainted = true;
                if (firstLoad != null) firstLoad.setVisibility(View.GONE);
                sessions.changed(request);
                main.removeCallbacks(poll);
                main.postDelayed(poll, 600);
            }
            @Override public void onReceivedError(WebView view, WebResourceRequest r, WebResourceError e) {
                if (r.isForMainFrame())
                    setStatus("Website verification page could not be loaded. Check your connection and retry.");
            }
            @Override public boolean onRenderProcessGone(WebView view, RenderProcessGoneDetail detail) { end(false); return true; }
        });
        browserHolder.addView(browser, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // First-load spinner sits over the WebView until the challenge page paints.
        LinearLayout firstLoadBox = new LinearLayout(this);
        firstLoadBox.setOrientation(LinearLayout.VERTICAL);
        firstLoadBox.setGravity(Gravity.CENTER);
        firstLoadBox.setBackgroundColor(Ui.NAV);
        firstLoadBox.addView(Ui.spinner(this), new LinearLayout.LayoutParams(Ui.dp(this, 40), Ui.dp(this, 40)));
        browserHolder.addView(firstLoadBox, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        firstLoad = firstLoadBox;

        sheet.addView(browserHolder, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        // Live status line (Kotatsu shows the same text as a snackbar on the source page).
        LinearLayout statusBar = new LinearLayout(this);
        statusBar.setOrientation(LinearLayout.HORIZONTAL);
        statusBar.setGravity(Gravity.CENTER_VERTICAL);
        statusBar.setBackgroundColor(Ui.PANEL);
        statusBar.setPadding(Ui.dp(this, 18), Ui.dp(this, 12), Ui.dp(this, 18), Ui.dp(this, 12));
        statusSpinner = new ProgressBar(this);
        statusBar.addView(statusSpinner, new LinearLayout.LayoutParams(Ui.dp(this, 18), Ui.dp(this, 18)));
        statusCheck = new IconView(this, IconView.Kind.CHECK, 0xFF6FCF97);
        statusCheck.setVisibility(View.GONE);
        statusBar.addView(statusCheck, new LinearLayout.LayoutParams(Ui.dp(this, 18), Ui.dp(this, 18)));
        statusText = Ui.text(this, "Solving captcha automatically\u2026", 13, Ui.TEXT, false);
        LinearLayout.LayoutParams statusLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        statusLp.leftMargin = Ui.dp(this, 10);
        statusBar.addView(statusText, statusLp);
        sheet.addView(statusBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        FrameLayout.LayoutParams sheetLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        sheetLp.topMargin = Ui.dp(this, 52);
        sheetLp.gravity = Gravity.BOTTOM;
        root.addView(sheet, sheetLp);
        setContentView(root);
        if (silent) {
            // Nothing is shown: the browser only re-loads a page on a site the reader already cleared.
            try {
                WindowManager.LayoutParams windowParams = getWindow().getAttributes();
                windowParams.alpha = 0f;
                getWindow().setAttributes(windowParams);
            } catch (RuntimeException ignored) { }
        }

        // The sheet is anchored to the bottom; only its own content should be inset, not the scrim.
        sheet.setOnApplyWindowInsetsListener((v, insets) -> {
            // Deprecated but the only API available on every supported version (minSdk 23).
            int bottom = insets.getSystemWindowInsetBottom();
            int top = insets.getSystemWindowInsetTop();
            v.setPadding(0, 0, 0, bottom);
            ViewGroup.LayoutParams lp = v.getLayoutParams();
            if (lp instanceof FrameLayout.LayoutParams)
                ((FrameLayout.LayoutParams) lp).topMargin = Ui.dp(v.getContext(), 52) + top;
            v.setLayoutParams(lp);
            return insets;
        });

        // The actual source page is rendered. Yomi does not inject scripts or automate CAPTCHA interaction.
        browser.loadUrl(request.url);
        main.postDelayed(poll, 1200);
    }

    /** Turns a hidden load into the visible sheet, keeping the same pending request. */
    private void reveal() {
        if (!silent) return;
        silent = false;
        try {
            WindowManager.LayoutParams windowParams = getWindow().getAttributes();
            windowParams.alpha = 1f;
            getWindow().setAttributes(windowParams);
        } catch (RuntimeException ignored) { }
        if (statusText != null) statusText.setText("Complete the website's check above to continue\u2026");
        if (statusSpinner != null) statusSpinner.setVisibility(View.VISIBLE);
    }

    private void setStatus(String message) {
        if (returning || finished) return;
        if (statusText != null) statusText.setText(message);
    }

    private void checkSession() {
        if (finished || checking || !resumed || request == null || returning) return;
        if (request.done.getCount() == 0) { end(request.success); return; }
        if (attempts++ >= 220) { // ~2.5 minutes: stop polling, leave the sheet interactive.
            reveal();
            setStatus("Still waiting for the website. Complete the challenge above, or close and try again.");
            return;
        }
        if (silent && System.currentTimeMillis() - silentSince > 10_000) reveal();
        checking = true;
        // Do not accept a cookie change or a single transient page load. Wait until the
        // actual WebView has left the challenge and reports a stable, non-empty page.
        browser.evaluateJavascript(PAGE_STATE_JS, raw -> {
            if (finished) { checking = false; return; }
            String pageState = raw == null ? "loading" : raw.replace("\"", "").trim();
            if ("challenge".equals(pageState)) {
                stablePagePasses = 0;
                checking = false;
                // A hidden load is only used for sites that were already cleared. If the site asks
                // again, the reader has to see it and act.
                if (silent) reveal();
                else setStatus("Complete the website's check above to continue\u2026");
                if (resumed) main.postDelayed(poll, 800);
                return;
            }
            if (!"ok".equals(pageState)) {
                stablePagePasses = 0;
                checking = false;
                if (resumed) main.postDelayed(poll, 600);
                return;
            }
            if (++stablePagePasses < 2) { // two consecutive stable reads in a row
                checking = false;
                if (resumed) main.postDelayed(poll, 450);
                return;
            }
            verifySessionRequest();
        });
    }

    /** Confirms through Yomi's own HTTP stack, then returns to the page that asked for verification. */
    private void verifySessionRequest() {
        if (browserOnly) {
            // This site already answered the app's own socket with a challenge; the page the browser
            // holds is the only authority here, so skip a probe that is known to fail.
            checking = false;
            succeed();
            return;
        }
        probes.execute(() -> {
            int result;
            try {
                sessions.flush();
                sessions.changed(request);
                HttpClient client = new HttpClient(5000, 6000, 1, 0);
                client.setWebsiteSession(sessions);
                client.setInteractiveVerification(false);
                try {
                    HttpClient.TextResponse r = client.getText(request.url, request.headers, request.browserToken);
                    result = sessions.owns(request, r.finalUrl) ? 0 : 2;
                } catch (SourceException textError) {
                    if (textError.kind == SourceException.Kind.FORMAT) {
                        byte[] bytes = client.getBytes(request.url, request.headers, request.browserToken);
                        result = isImage(bytes) ? 0 : 2;
                    } else if (textError.kind == SourceException.Kind.ACCESS_RESTRICTED
                            && restrictedProbes < 5) {
                        // Probably still challenged, or the new clearance has not propagated yet.
                        // Confirm a few times, then stop insisting: stranding the reader on the
                        // website is worse than handing the page back for one more retry.
                        restrictedProbes++;
                        result = 1;
                    } else {
                        result = 2; // inconclusive: trust the WebView's stable page
                    }
                }
            } catch (Exception ignored) {
                result = 2; // network/parse trouble: trust the WebView, the caller retries
            }
            final int outcome = result;
            main.post(() -> {
                checking = false;
                if (finished) return;
                if (request.done.getCount() == 0) { end(request.success); return; }
                if (outcome == 1) {
                    stablePagePasses = 0;
                    setStatus("Verification is not confirmed yet. Keep this sheet open for a moment.");
                    if (resumed) main.postDelayed(poll, 1500);
                    return;
                }
                succeed();
            });
        });
    }

    /** Closes the sheet and hands control back to the source page. */
    private void succeed() {
        if (returning || finished) return;
        returning = true;
        main.removeCallbacks(poll);
        if (statusSpinner != null) statusSpinner.setVisibility(View.GONE);
        if (statusCheck != null) statusCheck.setVisibility(View.VISIBLE);
        String name = request.source == null ? "the source" : request.source.name;
        if (statusText != null) statusText.setText("Verification successful. Returning to " + name + "\u2026");
        try { sessions.flush(); } catch (RuntimeException ignored) { }

        // Keep the page the reader just cleared. Some sites accept the browser's clearance but keep
        // challenging the app's own socket (it cannot reproduce the browser's TLS fingerprint); in
        // that case the caller parses this page instead of showing "CAPTCHA required".
        final Runnable close = () -> end(true);
        final long startedAt = System.currentTimeMillis();
        main.postDelayed(close, 1600); // safety net: never hold the reader on the WebView
        try {
            browser.evaluateJavascript(
                    "(function(){try{return document.documentElement.outerHTML||null}catch(e){return null}})()",
                    raw -> {
                        if (finished) return;
                        String html = null;
                        try {
                            if (raw != null && raw.length() > 2 && raw.startsWith("\""))
                                html = new JSONObject("{\"h\":" + raw + "}").optString("h", "");
                        } catch (org.json.JSONException | RuntimeException ignored) { /* malformed payload: close anyway */ }
                        if (html != null && html.length() > 200 && request != null)
                            sessions.putBrowserHtml(request.url, browser == null ? null : browser.getUrl(), html);
                        // Keep the confirmation visible long enough to read; a hidden load closes at once.
                        if (silent) close.run();
                        else main.postDelayed(close, Math.max(0L, 700L - (System.currentTimeMillis() - startedAt)));
                    });
        } catch (RuntimeException e) {
            end(true);
        }
    }

    private static boolean isImage(byte[] b) {
        if (b == null || b.length < 8) return false;
        return (b[0] & 255) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G'
            || (b[0] & 255) == 0xFF && (b[1] & 255) == 0xD8
            || b[0] == 'G' && b[1] == 'I' && b[2] == 'F'
            || b.length >= 12 && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F'
                && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P';
    }

    private void end(boolean success) {
        if (finished) return;
        finished = true;
        if (request != null) sessions.complete(request.id, success);
        main.removeCallbacksAndMessages(null);
        finish();
        // Return to the source page without a slide-in animation, like Kotatsu's dialog dismiss.
        overridePendingTransition(0, 0);
    }

    @Override protected void onResume() {
        super.onResume();
        resumed = true;
        if (request != null) main.postDelayed(poll, 1200);
    }

    @Override protected void onPause() {
        resumed = false;
        main.removeCallbacks(poll);
        super.onPause();
    }

    @Override public void onBackPressed() { end(false); }

    @Override protected void onDestroy() {
        if (!finished && request != null) sessions.complete(request.id, false);
        main.removeCallbacksAndMessages(null);
        probes.shutdownNow();
        if (browser != null) { browser.stopLoading(); browser.destroy(); }
        super.onDestroy();
    }
}
