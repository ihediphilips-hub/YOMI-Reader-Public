package com.kage.reader;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.http.SslError;
import android.os.Build;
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

/**
 * Kotatsu-style browser verification sheet.
 *
 * The source page stays visible behind a translucent scrim; the website's own Cloudflare challenge
 * is shown inside a bottom sheet together with a live status line. The sheet dismisses itself the
 * moment a stable, non-challenge website document is received, so the requesting screen continues loading the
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
    private boolean finished, checking, resumed, returning, firstPagePainted;
    /** Loads without showing anything: used when this site was already cleared minutes ago. */
    private boolean silent;
    /** This site already refused the app's own connection, so only the browser page is authoritative. */
    private long silentSince;
    /** Watchdog stamps: a navigation can swallow an in-flight JS callback. */
    private long checkingSince, openedAt;
    private long navigationGeneration, probeGeneration, captureGeneration;
    private int stablePagePasses;

    // Read-only page-state probe: "loading", "challenge" or "ok". No CAPTCHA interaction, no injection.
    private static final String PAGE_STATE_JS = "(function(){try{var doc=document;var href=(doc.location&&doc.location.href)||'';if(href===''||href==='about:blank')return 'loading';var t=(doc.title||'').toLowerCase();var nodes=doc.querySelectorAll('#challenge-running,#challenge-stage,#cf-challenge-running,.cf-browser-verification,#cf-please-wait,#challenge-body-text');for(var i=0;i<nodes.length;i++){var n=nodes[i],s=window.getComputedStyle(n);if(s.display==='none'||s.visibility==='hidden'||s.opacity==='0')continue;var r=n.getBoundingClientRect();if(r.width>0&&r.height>0)return 'challenge';}if(t.indexOf('just a moment')!==-1||t.indexOf('attention required')!==-1||t.indexOf('verify you are human')!==-1||t.indexOf('security verification')!==-1||t.indexOf('access denied')!==-1)return 'challenge';var b=doc.body;if(!b)return 'loading';var txt=(b.textContent||'').trim();if(b.children.length===0&&txt.length===0)return 'loading';if(doc.readyState!=='complete'&&txt.length<200)return 'loading';return 'ok';}catch(e){return 'loading';}})()";
    private final Runnable poll = () -> checkSession();

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        Ui.applyTheme(this);
        openedAt = System.currentTimeMillis();
        silent = false;
        silentSince = System.currentTimeMillis();
        // The reader asked to capture the website check for troubleshooting.
        // This changes screenshot permission only; certificate/origin/CAPTCHA checks stay intact.
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
        // Draw behind the navigation bar so the sheet reaches the bottom edge. Without this the
        // window stops above the gesture bar and leaves a strip of the page underneath visible.
        Ui.enableEdgeToEdge(this);
        getWindow().setNavigationBarColor(0x00000000);
        if (Build.VERSION.SDK_INT >= 29) getWindow().setNavigationBarContrastEnforced(false);
        getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Ui.NAV));
        // Legacy path: also lay out under the navigation bar, and keep the gesture pill visible
        // against the light sheet in light mode.
        final View decor = getWindow().getDecorView();
        if (Build.VERSION.SDK_INT < 30) {
            int flags = decor.getSystemUiVisibility() | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;
            if (!Ui.isDark() && Build.VERSION.SDK_INT >= 26) flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            decor.setSystemUiVisibility(flags);
        } else if (!Ui.isDark()) {
            android.view.WindowInsetsController controller = decor.getWindowInsetsController();
            if (controller != null) controller.setSystemBarsAppearance(
                    android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS,
                    android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
        }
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
        // Cloudflare's Turnstile widget runs on challenges.cloudflare.com and needs its own cookies
        // while it completes. Blocking them made the widget restart the whole check in a loop.
        // These cookies stay inside this WebView's own cookie store; nothing is read or exported.
        CookieManager.getInstance().setAcceptCookie(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(browser, true);
        browser.setBackgroundColor(Color.WHITE);
        browser.setWebChromeClient(new WebChromeClient() {
            @Override public void onPermissionRequest(PermissionRequest p) { p.deny(); }
            @Override public void onProgressChanged(WebView view, int progress) {
                // A challenge may keep subresources pending indefinitely. Never cover its controls
                // with the first-load overlay until onPageFinished finally arrives.
                if (progress >= 40) showBrowserPage();
            }
        });
        browser.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest r) {
                return r.isForMainFrame() && blocked(r.getUrl().toString());
            }
            @Override public boolean shouldOverrideUrlLoading(WebView view, String url) { return blocked(url); }
            private boolean blocked(String url) {
                if (sessions.owns(request, url)) return false;
                setStatus("Stay on this website.");
                return true;
            }
            @Override public void onReceivedSslError(WebView view, SslErrorHandler handler, SslError error) {
                handler.cancel();
                showBrowserPage();
                setStatus("Website certificate is invalid.");
            }
            @Override public void onPageStarted(WebView view, String url, android.graphics.Bitmap icon) {
                stablePagePasses = 0;
                navigationGeneration++;
                probeGeneration++;
                checking = false;
                if (!sessions.owns(request, url)) {
                    view.stopLoading();
                    setStatus("Stay on this website.");
                    return;
                }
                if (firstLoad != null && !firstPagePainted) firstLoad.setVisibility(View.VISIBLE);
            }
            @Override public void onPageCommitVisible(WebView view, String url) {
                if (sessions.owns(request, url)) showBrowserPage();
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
                if (r.isForMainFrame()) {
                    showBrowserPage();
                    setStatus("Could not load. Check your connection, then tap Reload.");
                }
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
        statusText = Ui.text(this, "Complete the website check", 13, Ui.TEXT, false);
        LinearLayout.LayoutParams statusLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        statusLp.leftMargin = Ui.dp(this, 10);
        statusBar.addView(statusText, statusLp);
        TextView reload = Ui.text(this, "Reload", 13, Ui.TEXT, true);
        reload.setGravity(Gravity.CENTER);
        reload.setMinHeight(Ui.dp(this, 48));
        reload.setPadding(Ui.dp(this, 12), 0, Ui.dp(this, 12), 0);
        reload.setBackground(Ui.interactive(this, 0x00000000, 8));
        reload.setContentDescription("Reload website verification");
        reload.setOnClickListener(view -> {
            if (finished || returning) return;
            stablePagePasses = 0;
            checking = false; checkingSince = 0; navigationGeneration++;
            setStatus("Reloading website check…");
            browser.reload();
            main.removeCallbacks(poll);
            main.postDelayed(poll, 1200);
        });
        statusBar.addView(reload, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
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

        // Apply each system inset once. Footer background extends to the bottom edge, while
        // its controls remain above the gesture/navigation area.
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            // Deprecated but the only API available on every supported version (minSdk 23).
            int bottom = insets.getSystemWindowInsetBottom();
            int top = insets.getSystemWindowInsetTop();
            v.setPadding(0, 0, 0, 0);
            statusBar.setPadding(Ui.dp(this, 18), Ui.dp(this, 12), Ui.dp(this, 18),
                    Ui.dp(this, 12) + bottom);
            ViewGroup.LayoutParams lp = sheet.getLayoutParams();
            if (lp instanceof FrameLayout.LayoutParams)
                ((FrameLayout.LayoutParams) lp).topMargin = Ui.dp(v.getContext(), 52) + top;
            sheet.setLayoutParams(lp);
            return insets.consumeSystemWindowInsets();
        });
        root.requestApplyInsets();

        // The actual source page is rendered. Yomi does not inject scripts or automate CAPTCHA interaction.
        browser.loadUrl(request.url);
        main.postDelayed(poll, 1200);
        // Even a stalled page must remain visible, with Reload and Close available.
        main.postDelayed(() -> { if (!finished) showBrowserPage(); }, 8000);
    }

    private void showBrowserPage() {
        firstPagePainted = true;
        if (firstLoad != null) firstLoad.setVisibility(View.GONE);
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
        if (statusText != null) statusText.setText("Complete the website check");
        if (statusSpinner != null) statusSpinner.setVisibility(View.VISIBLE);
    }

    private void setStatus(String message) {
        if (returning || finished) return;
        if (statusText != null) statusText.setText(message);
    }

    private void schedule(long delayMs) {
        if (finished || returning) return;
        main.removeCallbacks(poll);
        main.postDelayed(poll, delayMs);
    }

    private void checkSession() {
        if (finished || returning || request == null) return;
        if (!resumed) { schedule(700); return; }
        if (request.done.getCount() == 0) { end(request.success); return; }
        long now = System.currentTimeMillis();
        if (silent && now - silentSince > 10_000) reveal();
        if (now - openedAt > 240_000) {
            reveal();
            setStatus("Complete the check, or close and retry.");
        }
        // A page navigation can drop an outstanding evaluateJavascript callback. Treating that as
        // "still checking" stopped all further progress and left the sheet open forever.
        if (checking && now - checkingSince > 3_500) checking = false;
        if (checking) { schedule(500); return; }
        checking = true;
        checkingSince = now;
        final long generation = navigationGeneration;
        final long probe = ++probeGeneration;
        // Arm the watchdog BEFORE evaluating: Android may drop the callback across a navigation.
        schedule(500);
        try {
        browser.evaluateJavascript(PAGE_STATE_JS, raw -> {
            if (finished || returning || probe != probeGeneration) return;
            checking = false;
            if (generation != navigationGeneration) { schedule(500); return; }
            String pageState = raw == null ? "loading" : raw.replace("\"", "").trim();
            if ("challenge".equals(pageState)) {
                stablePagePasses = 0;
                if (silent) reveal();
                setStatus("Complete the website check");
                schedule(800);
                return;
            }
            if (!"ok".equals(pageState)) {
                stablePagePasses = 0;
                schedule(600);
                return;
            }
            if (++stablePagePasses < 2) { schedule(420); return; }
            verifySessionRequest();
        });
        } catch (RuntimeException unavailable) {
            checking = false;
            schedule(700);
        }
    }

    /** The stable page the actual WebView received is authoritative, not a second socket. */
    private void verifySessionRequest() {
        checking = false;
        if (!sessions.owns(request, browser.getUrl())) { schedule(700); return; }
        succeed();
    }

    /** Closes the sheet and hands control back to the source page. */
    private void succeed() {
        if (returning || finished) return;
        returning = true;
        main.removeCallbacks(poll);
        if (statusText != null) statusText.setText("Checking the loaded page\u2026");
        try { sessions.flush(); } catch (RuntimeException ignored) { }

        // Capture before closing. No cookie alone is accepted as verification, and no second
        // HTTP probe can challenge the page again while the user is already browsing the real site.
        final long generation = navigationGeneration;
        final long capture = ++captureGeneration;
        final Runnable captureTimeout = () -> {
            if (finished || !returning || capture != captureGeneration) return;
            returning = false;
            captureGeneration++;
            stablePagePasses = 0;
            setStatus("Checking the loaded page…");
            schedule(700);
        };
        main.postDelayed(captureTimeout, 2500);
        try {
            browser.evaluateJavascript(
                    "(function(){try{return document.documentElement.outerHTML||null}catch(e){return null}})()",
                    raw -> {
                        if (finished || !returning || capture != captureGeneration) return;
                        main.removeCallbacks(captureTimeout);
                        String html = null;
                        try {
                            if (raw != null && raw.length() > 2 && raw.startsWith("\""))
                                html = new JSONObject("{\"h\":" + raw + "}").optString("h", "");
                        } catch (org.json.JSONException | RuntimeException ignored) { }
                        String finalUrl = browser.getUrl();
                        boolean valid = generation == navigationGeneration && html != null &&
                                html.length() > 200 && sessions.owns(request, finalUrl) &&
                                !HttpClient.looksLikeChallenge(html);
                        if (!valid) {
                            returning = false;
                            stablePagePasses = 0;
                            if (statusCheck != null) statusCheck.setVisibility(View.GONE);
                            if (statusSpinner != null) statusSpinner.setVisibility(View.VISIBLE);
                            setStatus("Complete the website check");
                            schedule(700);
                            return;
                        }
                        sessions.putBrowserHtml(request.url, finalUrl, html);
                        // If the exact page is reusable, retry it directly from the browser content.
                        // Otherwise retain normal HTTP behavior for an allowed redirect to another page.
                        if (sessions.browserHtml(request.url) != null) sessions.markBrowserServed(request.url);
                        try { sessions.flush(); } catch (RuntimeException ignored) { }
                        if (statusSpinner != null) statusSpinner.setVisibility(View.GONE);
                        if (statusCheck != null) statusCheck.setVisibility(View.VISIBLE);
                        if (statusText != null) statusText.setText("Verified. Returning\u2026");
                        main.postDelayed(() -> end(true), 450);
                    });
        } catch (RuntimeException e) {
            main.removeCallbacks(captureTimeout);
            returning = false;
            schedule(700);
        }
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
        checking = false;
        probeGeneration++;
        super.onPause();
    }

    @Override public void onBackPressed() { end(false); }

    @Override protected void onDestroy() {
        if (!finished && request != null) sessions.complete(request.id, false);
        main.removeCallbacksAndMessages(null);
        if (browser != null) { browser.stopLoading(); browser.destroy(); }
        super.onDestroy();
    }
}
