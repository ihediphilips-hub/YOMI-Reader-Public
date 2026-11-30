package com.kage.reader.sources;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;

/**
 * Small blocking HTTP client with timeouts, bounded retries and honest error mapping.
 * It never tries to bypass captchas, logins or other access controls: such responses
 * are reported as {@link SourceException.Kind#ACCESS_RESTRICTED}.
 */
public final class HttpClient {
    public static final int DEFAULT_CONNECT_TIMEOUT_MS = 10_000;
    public static final int DEFAULT_READ_TIMEOUT_MS = 20_000;
    public static final int DEFAULT_MAX_ATTEMPTS = 3;

    private static final int MAX_TEXT_BYTES = 8 * 1024 * 1024;
    private static final int MAX_IMAGE_BYTES = 25 * 1024 * 1024;
    private static final int MAX_ERROR_BODY_BYTES = 32 * 1024;
    private static final String USER_AGENT =
            "Mozilla/5.0 (Linux; Android 13; Mobile) AppleWebKit/537.36 Yomi/0.6.0";

    private final java.util.concurrent.locks.ReentrantLock[] gates = new java.util.concurrent.locks.ReentrantLock[32];
    private final java.util.LinkedHashMap<String, TextResponse> textCache = new java.util.LinkedHashMap<>(16,0.75f,true);
    private int cachedChars;
    private volatile WebsiteSession session;
    private volatile boolean interactiveVerification = true;
    public void setWebsiteSession(WebsiteSession s) { session = s; clearTextCache(); }
    public void setInteractiveVerification(boolean enabled) { interactiveVerification = enabled; }
    public void clearTextCache() { synchronized(textCache) { textCache.clear(); cachedChars=0; } }
    public String sessionPartition(String url) { WebsiteSession s=session; return s==null?"public":s.cachePartition(url); }

    private final int connectTimeoutMs;
    private final int readTimeoutMs;
    private final int maxAttempts;
    private final long retryDelayMs;

    public HttpClient() {
        this(DEFAULT_CONNECT_TIMEOUT_MS, DEFAULT_READ_TIMEOUT_MS, DEFAULT_MAX_ATTEMPTS, 400);
    }

    public HttpClient(int connectTimeoutMs, int readTimeoutMs, int maxAttempts, long retryDelayMs) {
        for(int i=0;i<gates.length;i++)gates[i]=new java.util.concurrent.locks.ReentrantLock();
        this.connectTimeoutMs = connectTimeoutMs;
        this.readTimeoutMs = readTimeoutMs;
        this.maxAttempts = Math.max(1, maxAttempts);
        this.retryDelayMs = retryDelayMs;
    }

    public static final class TextResponse {
        public final String text, finalUrl, contentType;
        public final long receivedAt;
        TextResponse(String text,String finalUrl,String contentType){this.text=text;this.finalUrl=finalUrl;this.contentType=contentType;receivedAt=System.currentTimeMillis();}
    }
    public String getString(String url, Map<String,String> headers, CancellationToken token)throws SourceException {
        return getText(url,headers,token).text;
    }
    public TextResponse getText(String url,Map<String,String> headers,CancellationToken token)throws SourceException {
        if(token==null)token=new CancellationToken();token.throwIfCancelled();
        // Keys are never logged. Header identity prevents cross-source Referer/cache collisions.
        String key=url+"\n"+(headers==null?"":new java.util.TreeMap<>(headers).toString())+"\n"+sessionPartition(url);
        java.util.concurrent.locks.ReentrantLock gate=gates[(key.hashCode() & 0x7fffffff)%gates.length];
        try {
            while(!gate.tryLock(50,java.util.concurrent.TimeUnit.MILLISECONDS))token.throwIfCancelled();
            try {
                token.throwIfCancelled();
                synchronized(textCache){TextResponse c=textCache.get(key);if(c!=null && System.currentTimeMillis()-c.receivedAt<60_000)return c;}
                Response r=fetchWithRetries(url,headers,token,MAX_TEXT_BYTES,null,true);
                TextResponse result=textResponse(r);
                synchronized(textCache){
                    TextResponse old=textCache.put(key,result);if(old!=null)cachedChars-=old.text.length();cachedChars+=result.text.length();
                    while(cachedChars>12*1024*1024 && !textCache.isEmpty()){
                        String first=textCache.keySet().iterator().next();cachedChars-=textCache.remove(first).text.length();
                    }
                }
                return result;
            } finally {gate.unlock();}
        }catch(InterruptedException e){Thread.currentThread().interrupt();throw SourceException.cancelled();}
    }
    private static TextResponse textResponse(Response r)throws SourceException {
        String text=new String(r.body,charsetOf(r.contentType));
        if((r.contentType == null || r.contentType.toLowerCase(Locale.ROOT).contains("html")) && looksLikeChallenge(text))throw SourceException.http(200,true);
        String type=r.contentType==null?"":r.contentType.toLowerCase(Locale.ROOT);
        if(!type.isEmpty() && !(type.startsWith("text/") || type.contains("json") || type.contains("xml")))
            throw SourceException.format("Expected HTML/JSON/text, received a different response type");
        return new TextResponse(text,r.finalUrl,r.contentType);
    }
    /** POSTs an application/x-www-form-urlencoded body and returns the response text. */
    public String postForm(String url, Map<String, String> form, Map<String, String> headers,
                           CancellationToken token) throws SourceException {
        StringBuilder sb = new StringBuilder();
        try {
            for (Map.Entry<String, String> e : form.entrySet()) {
                if (sb.length() > 0) sb.append('&');
                sb.append(URLEncoder.encode(e.getKey(), "UTF-8")).append('=')
                        .append(URLEncoder.encode(e.getValue(), "UTF-8"));
            }
        } catch (java.io.UnsupportedEncodingException e) {
            throw SourceException.parse("Cannot encode form", e);
        }
        Response r = fetchWithRetries(url, headers, token, MAX_TEXT_BYTES,
                sb.toString().getBytes(StandardCharsets.UTF_8),false);
        return textResponse(r).text;
    }

    /** Explicitly read-only catalogue/chapter AJAX. At most one consented replay, never generic POST. */
    public String postReadOnlyForm(String url,Map<String,String> form,Map<String,String> headers,String verificationPage,CancellationToken token) throws SourceException {
        if(token==null)token=new CancellationToken();
        try {return postForm(url,form,headers,token);}
        catch(SourceException e) {
            WebsiteSession bridge=session;
            if(bridge!=null && interactiveVerification && token.isInteractiveVerificationAllowed() && e.kind==SourceException.Kind.ACCESS_RESTRICTED && (e.captcha || e.httpCode==403) && bridge.verify(verificationPage,headers,token)) {
                clearTextCache();token.throwIfCancelled();return postForm(url,form,headers,token);
            }
            throw e;
        }
    }

    public byte[] getBytes(String url, Map<String, String> headers, CancellationToken token)
            throws SourceException {
        // The caller's CancellationToken is the consent boundary: direct reader loads
        // carry interactive permission, while background prefetch tokens do not.
        return fetchWithRetries(url, headers, token, MAX_IMAGE_BYTES, null,true).body;
    }

    private static final class Response {
        final byte[] body;
        final String contentType;
        final String finalUrl;

        Response(byte[] body, String contentType,String finalUrl) {
            this.body = body;
            this.contentType = contentType;
            this.finalUrl = finalUrl;
        }
    }

    private Response fetchWithRetries(String url, Map<String, String> headers,
                                      CancellationToken token, int maxBytes, byte[] postBody, boolean allowRecovery) throws SourceException {
        if (token == null) token = new CancellationToken();
        SourceException last = null;
        boolean verifiedOnce = false;
        int postVerificationRetries = 0;
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            token.throwIfCancelled();
            try {
                Response response = fetchOnce(url, headers, token, maxBytes, postBody);
                String type=response.contentType==null?"":response.contentType.toLowerCase(Locale.ROOT);
                if((type.isEmpty() || type.contains("html")) && looksLikeChallenge(new String(response.body,charsetOf(response.contentType))))
                    throw SourceException.http(200,true);
                return response;
            } catch (SourceException e) {
                last = e;
                WebsiteSession bridge=session;
                // At most one interactive recovery per GET. Never replay a form POST here.
                if(allowRecovery && !verifiedOnce && postBody==null && interactiveVerification && token.isInteractiveVerificationAllowed() && bridge!=null &&
                   e.kind==SourceException.Kind.ACCESS_RESTRICTED && (e.captcha || e.httpCode==403)) {
                    verifiedOnce=true;
                    if(bridge.verify(url,headers,token)) {
                        // The browser just delivered this exact page. A site that already refused this
                        // socket after verification is served straight from the browser; everything
                        // else still gets one real request first.
                        String captured=bridge.browserHtml(url);
                        if(captured!=null && !looksLikeChallenge(captured) && bridge.prefersBrowser(url)) {
                            byte[] pageBody=captured.getBytes(StandardCharsets.UTF_8);
                            if(pageBody.length<=maxBytes)return new Response(pageBody,"text/html; charset=utf-8",url);
                        }
                        clearTextCache();
                        attempt--;
                        continue;
                    }
                }
                // Cloudflare can briefly keep serving the challenge while the newly
                // issued clearance propagates. Continue the original GET a few times
                // without reopening the browser or consuming the normal retry budget.
                if(allowRecovery && verifiedOnce && postBody==null && interactiveVerification &&
                   token.isInteractiveVerificationAllowed() && bridge!=null &&
                   e.kind==SourceException.Kind.ACCESS_RESTRICTED && (e.captcha || e.httpCode==403) &&
                   postVerificationRetries<3) {
                    postVerificationRetries++;
                    sleep(350L * postVerificationRetries, token);
                    attempt--;
                    continue;
                }
                // Still challenged after the reader cleared the page in the browser. Some sites bind
                // the clearance to the browser's TLS/HTTP2 fingerprint, which a plain socket cannot
                // reproduce; in that case serve the very page the browser already received instead of
                // ending on an unrecoverable "CAPTCHA required" screen.
                if (allowRecovery && postBody == null && bridge != null &&
                    e.kind == SourceException.Kind.ACCESS_RESTRICTED && (e.captcha || e.httpCode == 403)) {
                    String page = bridge.browserHtml(url);
                    if (page != null && !looksLikeChallenge(page)) {
                        byte[] body = page.getBytes(StandardCharsets.UTF_8);
                        if (body.length <= maxBytes) {
                            bridge.markBrowserServed(url);
                            return new Response(body, "text/html; charset=utf-8", url);
                        }
                    }
                    // Nothing usable and this request already verified once: let the next reader
                    // action verify again rather than staying "verified" while every request fails.
                    if (verifiedOnce) bridge.clearanceRejected(url);
                }
                if (postBody != null || !e.isRetryable() || attempt == maxAttempts) throw e;
                sleep(retryDelayMs * attempt, token);
            }
        }
        throw last != null ? last : SourceException.network("Request failed", null);
    }

    private void sleep(long ms, CancellationToken token) throws SourceException {
        long end = System.currentTimeMillis() + ms;
        try {
            while (System.currentTimeMillis() < end) {
                token.throwIfCancelled();
                Thread.sleep(Math.min(50, Math.max(1, end - System.currentTimeMillis())));
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw SourceException.cancelled();
        }
    }

    private Response fetchOnce(String url, Map<String, String> headers,
                               CancellationToken token, int maxBytes, byte[] postBody) throws SourceException {
        return fetchRedirected(url,headers,token,maxBytes,postBody,0);
    }

    private Response fetchRedirected(String url, Map<String,String> headers, CancellationToken token, int maxBytes, byte[] postBody, int redirects) throws SourceException {
        if(redirects>8)throw SourceException.network("Too many redirects",null);
        URL parsed;
        try {
            parsed = new URL(url);
        } catch (IOException e) {
            throw SourceException.network("Invalid URL", e);
        }
        String protocol = parsed.getProtocol();
        if (!"https".equalsIgnoreCase(protocol) && !"http".equalsIgnoreCase(protocol)) {
            throw SourceException.network("Unsupported URL scheme: " + protocol, null);
        }

        HttpURLConnection conn = null;
        Runnable abort = null;
        try {
            conn = (HttpURLConnection) parsed.openConnection();
            final HttpURLConnection active = conn;
            abort = () -> active.disconnect();
            token.onCancel(abort);
            token.throwIfCancelled();
            conn.setConnectTimeout(connectTimeoutMs);
            conn.setReadTimeout(readTimeoutMs);
            conn.setInstanceFollowRedirects(false);
            conn.setRequestProperty("User-Agent", session==null?USER_AGENT:session.userAgent());
            conn.setRequestProperty("Accept", "*/*");
            conn.setRequestProperty("Accept-Encoding", "gzip");
            if (headers != null) {
                for (Map.Entry<String, String> h : headers.entrySet()) {
                    // Preserve browser-session identity except on the three observed public WEBTOON
                    // hosts which serve viewer images only to desktop clients. Cookie override remains forbidden.
                    boolean publicWebtoonHost = "https".equalsIgnoreCase(parsed.getProtocol()) &&
                        ("www.webtoons.com".equalsIgnoreCase(parsed.getHost()) || "m.webtoons.com".equalsIgnoreCase(parsed.getHost()) ||
                         "webtoon-phinf.pstatic.net".equalsIgnoreCase(parsed.getHost()));
                    if(session!=null && (h.getKey().equalsIgnoreCase("Cookie") ||
                        (h.getKey().equalsIgnoreCase("User-Agent") && !publicWebtoonHost)))continue;
                    conn.setRequestProperty(h.getKey(), h.getValue());
                }
            }

            if(session!=null) { String cookies=session.cookies(url); if(cookies!=null && !cookies.isEmpty())conn.setRequestProperty("Cookie",cookies); }
            if (postBody != null) {
                conn.setRequestMethod("POST");
                conn.setDoOutput(true);
                conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8");
                conn.setFixedLengthStreamingMode(postBody.length);
                OutputStream os = conn.getOutputStream();
                try {
                    os.write(postBody);
                } finally {
                    os.close();
                }
            }

            int code = conn.getResponseCode();
            if(session!=null)session.receiveCookies(url,conn.getHeaderFields());
            if(code==301 || code==302 || code==303 || code==307 || code==308) {
                String location=conn.getHeaderField("Location");
                if(location==null)throw SourceException.network("Redirect missing Location",null);
                URL next=new URL(parsed,location);
                if(!next.getProtocol().equalsIgnoreCase("https") && !next.getProtocol().equalsIgnoreCase("http"))throw SourceException.network("Invalid redirect scheme",null);
                if(next.getUserInfo()!=null || (parsed.getProtocol().equalsIgnoreCase("https") && !next.getProtocol().equalsIgnoreCase("https")))throw SourceException.network("Unsafe redirect",null);
                if(postBody!=null && code!=303)throw SourceException.parse("Form redirect requires explicit retry",null);
                Map<String,String> nextHeaders=headers;
                if(!parsed.getHost().equalsIgnoreCase(next.getHost()) && headers!=null) {
                    nextHeaders=new java.util.HashMap<>(headers);
                    nextHeaders.entrySet().removeIf(e -> e.getKey().equalsIgnoreCase("Cookie") || e.getKey().equalsIgnoreCase("Authorization") || e.getKey().equalsIgnoreCase("Referer"));
                }
                conn.disconnect();
                return fetchRedirected(next.toString(),nextHeaders,token,maxBytes,null,redirects+1);
            }
            if (code >= 200 && code < 300) {
                InputStream in = conn.getInputStream();
                if ("gzip".equalsIgnoreCase(conn.getContentEncoding())) in = new java.util.zip.GZIPInputStream(in);
                byte[] body = readLimited(in, maxBytes, token, true);
                if("challenge".equalsIgnoreCase(conn.getHeaderField("cf-mitigated")))throw SourceException.http(code,true);
                return new Response(body, conn.getContentType(), conn.getURL().toString());
            }

            boolean challenge = false;
            if (code == 401 || code == 403 || code == 429 || code == 503) {
                String mitigated = conn.getHeaderField("cf-mitigated");
                challenge = mitigated != null && mitigated.equalsIgnoreCase("challenge");
                if (!challenge) {
                    InputStream err = conn.getErrorStream();
                    if (err != null) {
                        byte[] body = readLimited(err, MAX_ERROR_BODY_BYTES, token, false);
                        challenge = looksLikeChallenge(new String(body, StandardCharsets.UTF_8));
                    }
                }
            }
            throw SourceException.http(code, challenge);
        } catch (javax.net.ssl.SSLException e) {
            token.throwIfCancelled();
            throw SourceException.tls(e);
        } catch (java.net.UnknownHostException e) {
            token.throwIfCancelled();
            throw SourceException.dns(e);
        } catch (SocketTimeoutException e) {
            token.throwIfCancelled();
            throw SourceException.timeout(e);
        } catch (IOException e) {
            token.throwIfCancelled();
            throw SourceException.network("Network error", e);
        } finally {
            if (abort != null) token.removeHook(abort);
            if (conn != null) conn.disconnect();
        }
    }

    private static byte[] readLimited(InputStream in, int max, CancellationToken token,
                                      boolean failIfTooLarge) throws IOException, SourceException {
        ByteArrayOutputStream out = new ByteArrayOutputStream(8192);
        byte[] buf = new byte[8192];
        try {
            int n;
            while ((n = in.read(buf)) != -1) {
                token.throwIfCancelled();
                if (out.size() + n > max) {
                    if (failIfTooLarge) {
                        throw SourceException.parse("Response too large", null);
                    }
                    out.write(buf, 0, Math.max(0, max - out.size()));
                    break;
                }
                out.write(buf, 0, n);
            }
        } finally {
            try {
                in.close();
            } catch (IOException ignored) {
                // nothing to do
            }
        }
        return out.toByteArray();
    }

    public static boolean looksLikeChallenge(String body) {
        String b = body.toLowerCase(Locale.ROOT);
        java.util.regex.Matcher title=java.util.regex.Pattern.compile("<title[^>]*>(.*?)</title>",java.util.regex.Pattern.DOTALL).matcher(b);
        String t=title.find()?title.group(1).replaceAll("\\s+"," ").trim():"";
        if(t.startsWith("just a moment") || t.contains("browser verification") || t.contains("bot verification") || t.contains("verify you are human") || t.startsWith("captcha") || t.startsWith("security verification") || t.contains("attention required") || t.contains("checking your browser"))return true;
        return b.contains("id=\"challenge-form\"") || b.contains("id='challenge-form'")
                || b.contains("id=\"lsrecaptcha-form\"") || b.contains("id='lsrecaptcha-form'")
                || b.contains("window._cf_chl_opt") || b.contains("challenge-assets/challenge.js")
                // ArazNovel's Cloudflare Turnstile gate returns a 200 HTML page with
                // Turkish human-verification copy rather than cf-mitigated: challenge.
                || b.contains("insan doğrulaması") || b.contains("doğrulama başarısız")
                || b.contains("korunan içerik") || b.contains("otomatik erişim engellendi");
    }

    private static Charset charsetOf(String contentType) {
        if (contentType != null) {
            int i = contentType.toLowerCase(Locale.ROOT).indexOf("charset=");
            if (i >= 0) {
                String name = contentType.substring(i + 8).trim();
                int semi = name.indexOf(';');
                if (semi >= 0) name = name.substring(0, semi);
                name = name.replace("\"", "").trim();
                try {
                    return Charset.forName(name);
                } catch (IllegalArgumentException ignored) {
                    // fall through to UTF-8
                }
            }
        }
        return StandardCharsets.UTF_8;
    }
}
