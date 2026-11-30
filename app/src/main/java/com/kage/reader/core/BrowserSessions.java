package com.kage.reader.core;

import android.app.Activity;
import android.app.Application;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.webkit.CookieManager;
import android.webkit.WebSettings;
import com.kage.reader.VerificationActivity;
import com.kage.reader.sources.*;
import java.lang.ref.WeakReference;
import java.net.URI;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;

/** First-party WebView cookie store, never exported or copied into preferences/files. */
public final class BrowserSessions implements WebsiteSession, Application.ActivityLifecycleCallbacks {
    private final Handler main=new Handler(Looper.getMainLooper());
    private final CookieManager jar;
    private final String agent;
    private final Map<String,SourceInfo> owners=new HashMap<>();
    private final Map<String,SourceInfo> sourcesById=new HashMap<>();
    /** Source id -> time of the last successful browser verification (short grace window only). */
    private final Map<String,Long> verifiedAt=new ConcurrentHashMap<>();
    /** Sources that must be served from the verification browser (their socket is always challenged). */
    private final Set<String> browserSources=Collections.newSetFromMap(new ConcurrentHashMap<String,Boolean>());
    /** Pages the verification browser legitimately received, keyed by requested URL. */
    private final Map<String,Page> browserPages=new ConcurrentHashMap<>();
    private static final long VERIFIED_GRACE_MS=12_000L;
    private static final long PAGE_TTL_MS=180_000L;
    private static final int PAGE_MAX_CHARS=3*1024*1024;
    private static final class Page {
        final String finalUrl, html; final long at;
        Page(String finalUrl,String html,long at){this.finalUrl=finalUrl;this.html=html;this.at=at;}
    }
    private final Set<String> startupClearedSources=Collections.newSetFromMap(new ConcurrentHashMap<String,Boolean>());
    private final Map<String,Set<String>> sourceHosts=new HashMap<>();
    private final Map<String,AtomicLong> versions=new ConcurrentHashMap<>();
    private final Map<String,Long> deniedUntil=new ConcurrentHashMap<>();
    private WeakReference<Activity> foreground=new WeakReference<>(null);
    private Pending active;
    private final AtomicLong ids=new AtomicLong();
    public static final class Pending {
        public final long id;
        public final SourceInfo source;
        public final String url;
        public final Map<String,String> headers;
        public final Set<String> hosts;
        public final CountDownLatch done=new CountDownLatch(1);
        public final CancellationToken browserToken=new CancellationToken();
        public volatile boolean success;
        /** Load hidden: the reader already cleared this site, so only a surprise challenge is shown. */
        public volatile boolean silent;
        int waiters;
        Pending(long id,SourceInfo source,String url,Map<String,String> headers,Set<String> hosts) {
            this.id=id;this.source=source;this.url=url;
            this.headers=headers==null?Collections.emptyMap():Collections.unmodifiableMap(new HashMap<>(headers));
            this.hosts=Collections.unmodifiableSet(new HashSet<>(hosts));
        }
    }
    public BrowserSessions(Application app,SourceRegistry registry) {
        String detected;
        try {detected=WebSettings.getDefaultUserAgent(app);}
        catch(RuntimeException e){detected="Mozilla/5.0 (Linux; Android) AppleWebKit/537.36 Yomi/0.6.3";}
        agent=detected; // Actual installed WebView UA where available; never a forged desktop browser identity.
        jar=CookieManager.getInstance();jar.setAcceptCookie(true);
        Map<String,ConnectorProfile> profiles=ConnectorFactory.profiles();
        for(SourceInfo source:registry.getInfos()) {
            Set<String> hosts=new HashSet<>();String base=host(source.baseUrl);if(base==null)continue;
            hosts.add(base);
            if(base.startsWith("www."))hosts.add(base.substring(4));
            ConnectorProfile p=profiles.get(source.id);
            if(p!=null)hosts.addAll(Arrays.asList(p.hosts));
            // Multiple catalogue entries can point at the same website. They must share
            // one origin-scoped browser session rather than making that host unusable.
            SourceInfo canonical=owners.get(base);
            if(canonical==null)canonical=source;
            sourcesById.put(source.id,canonical);
            Set<String> canonicalHosts=sourceHosts.computeIfAbsent(canonical.id,x->new HashSet<>());
            for(String value:hosts) {
                String h=value.toLowerCase(Locale.ROOT);
                canonicalHosts.add(h);
                owners.putIfAbsent(h,canonical);
            }
        }
        app.registerActivityLifecycleCallbacks(this);
    }
    private synchronized void clearPersistedClearanceForSource(String sourceId) {
        if(sourceId==null || !startupClearedSources.add(sourceId))return;
        Set<String> hosts;
        synchronized(this){hosts=new HashSet<>(sourceHosts.getOrDefault(sourceId,Collections.emptySet()));}
        boolean changed=false;
        for(String h:hosts) {
            String url="https://"+h+"/";
            String current;
            try {current=jar.getCookie(url);} catch(RuntimeException ignored) {continue;}
            if(current==null)continue;
            boolean found=false;
            for(String part:current.split(";")) {
                int eq=part.indexOf('=');
                if(eq>0 && "cf_clearance".equalsIgnoreCase(part.substring(0,eq).trim())){found=true;break;}
            }
            if(!found)continue;
            // Remove host-only and parent-domain variants. Other cookies (including
            // authentication/session cookies) are deliberately left untouched.
            try {
                jar.setCookie(url,"cf_clearance=; Max-Age=0; Path=/");
                String[] labels=h.split("\\.");
                for(int i=0;i<labels.length-1;i++) {
                    String domain=String.join(".",Arrays.copyOfRange(labels,i,labels.length));
                    jar.setCookie(url,"cf_clearance=; Max-Age=0; Path=/; Domain=."+domain);
                }
                changed=true;
            } catch(RuntimeException ignored) { /* malformed/unsupported cookie scope; keep app startup safe */ }
        }
        if(changed)try {jar.flush();} catch(RuntimeException ignored) { /* WebView will persist subsequent cookie changes */ }
    }
    public static String host(String url) {
        try {URI u=URI.create(url);return "https".equalsIgnoreCase(u.getScheme()) && u.getUserInfo()==null && (u.getPort()==-1 || u.getPort()==443) && u.getHost()!=null?u.getHost().toLowerCase(Locale.ROOT):null;}
        catch(Exception e){return null;}
    }
    public boolean owns(Pending p,String url) {String h=host(url);return h!=null && p.hosts.contains(h);}
    /** Register a CDN host only when a parser has returned it for this source. */
    @Override public synchronized void registerSourceHost(String sourceId,String url) {
        String h=host(url);SourceInfo source=sourcesById.get(sourceId);
        if(h==null || source==null)return;
        SourceInfo owner=owners.putIfAbsent(h,source);
        if(owner==null)owner=source;
        // A CDN hostname is an origin in its own right. Attach it to both source
        // groups, while retaining the first registered owner for verification routing.
        sourceHosts.computeIfAbsent(owner.id,x->new HashSet<>()).add(h);
        sourceHosts.computeIfAbsent(source.id,x->new HashSet<>()).add(h);
    }
    public String userAgent(){return agent;}
    public String cookies(String url) {
        String h=host(url);SourceInfo source;
        synchronized(this){if(h==null)return null;source=owners.get(h);}
        if(source==null)return null;
        clearPersistedClearanceForSource(source.id);
        return jar.getCookie(url);
    }
    /** Host + path, so a redirected homepage can never be served for a details URL. */
    private static String pageKey(String url) {
        if(url==null)return "";
        try {
            URI u=URI.create(url);
            String path=u.getPath();if(path==null||path.isEmpty())path="/";
            while(path.length()>1 && path.endsWith("/"))path=path.substring(0,path.length()-1);
            return (u.getHost()==null?"":u.getHost().toLowerCase(Locale.ROOT))+path;
        } catch (RuntimeException e) {
            return url;
        }
    }
    /** Keeps the page the verification browser legitimately rendered for this exact URL. */
    public void putBrowserHtml(String requestedUrl, String finalUrl, String html) {
        if(html==null || html.length()<200 || html.length()>PAGE_MAX_CHARS)return;
        if(HttpClient.looksLikeChallenge(html))return; // the reader never got the real page
        String requested=pageKey(requestedUrl);
        if(requested.isEmpty())return;
        if(!requested.equals(pageKey(finalUrl==null?requestedUrl:finalUrl)))return;
        browserPages.put(requested,new Page(finalUrl,html,System.currentTimeMillis()));
        if(browserPages.size()>8) {
            long now=System.currentTimeMillis();
            for(Map.Entry<String,Page> e:browserPages.entrySet())
                if(now-e.getValue().at>PAGE_TTL_MS)browserPages.remove(e.getKey());
            while(browserPages.size()>8) {
                String oldest=null;long at=Long.MAX_VALUE;
                for(Map.Entry<String,Page> e:browserPages.entrySet())
                    if(e.getValue().at<at){at=e.getValue().at;oldest=e.getKey();}
                if(oldest==null)break;
                browserPages.remove(oldest);
            }
        }
    }
    /**
     * HTML the browser received for this page after the reader cleared the site's own challenge.
     * Only used when the app's own request is still challenged; null otherwise. Never persisted.
     */
    @Override public String browserHtml(String url) {
        String key=pageKey(url);
        if(key.isEmpty())return null;
        Page page=browserPages.get(key);
        if(page==null)return null;
        if(System.currentTimeMillis()-page.at>PAGE_TTL_MS){browserPages.remove(key);return null;}
        if(HttpClient.looksLikeChallenge(page.html)){browserPages.remove(key);return null;}
        return page.html;
    }
    @Override public boolean prefersBrowser(String url) {
        String h=host(url);if(h==null)return false;
        SourceInfo source;synchronized(this){source=owners.get(h);}
        return source!=null && browserSources.contains(source.id);
    }
    @Override public void markBrowserServed(String url) {
        String h=host(url);if(h==null)return;
        SourceInfo source;synchronized(this){source=owners.get(h);}
        if(source!=null)browserSources.add(source.id);
    }
    /** The site still challenges this source after verification: allow the sheet to open again. */
    @Override public void clearanceRejected(String url) {
        String h=host(url);if(h==null)return;
        SourceInfo source;
        synchronized(this){source=owners.get(h);}
        if(source==null)return;
        verifiedAt.remove(source.id);
        deniedUntil.remove(source.id);
    }
    public String cachePartition(String url) {
        String h=host(url);if(h==null)return "public";
        String cookie=cookies(url);String fingerprint="none";
        try {byte[] hash=java.security.MessageDigest.getInstance("SHA-256").digest((cookie==null?"":cookie).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder b=new StringBuilder();for(byte value:hash)b.append(String.format(Locale.ROOT,"%02x",value));fingerprint=b.toString();
        }catch(java.security.NoSuchAlgorithmException e){throw new IllegalStateException(e);}
        return h+":"+versions.computeIfAbsent(h,x->new AtomicLong()).get()+":"+fingerprint;
    }
    public void receiveCookies(String url,Map<String,List<String>> headers) {
        String h=host(url);synchronized(this){if(h==null || !owners.containsKey(h))return;}
        List<String> values=new ArrayList<>();
        for(Map.Entry<String,List<String>> e:headers.entrySet())if(e.getKey()!=null && e.getKey().equalsIgnoreCase("Set-Cookie") && e.getValue()!=null)values.addAll(e.getValue());
        if(values.isEmpty())return;
        // CookieManager enforces Secure, Domain, Path, expiry and HttpOnly attributes.
        CountDownLatch done=new CountDownLatch(values.size());
        main.post(()-> {for(String value:values)jar.setCookie(url,value,ok->done.countDown());});
        try { if(Looper.myLooper()!=Looper.getMainLooper())done.await(5,TimeUnit.SECONDS); }
        catch(InterruptedException e){Thread.currentThread().interrupt();}
        versions.computeIfAbsent(h,x->new AtomicLong()).incrementAndGet();
        if(Looper.myLooper()!=Looper.getMainLooper())jar.flush();
    }
    public void flush() {jar.flush();}
    /** Browser changed cookies/expiry: discard HTTP/image cache generation for this source only. */
    public void changed(Pending p) {for(String h:p.hosts)versions.computeIfAbsent(h,x->new AtomicLong()).incrementAndGet();}
    public synchronized Pending pending(long id) {return active!=null && active.id==id?active:null;}
    public synchronized void complete(long id,boolean success) {
        Pending p=pending(id);if(p==null)return;
        p.success=success;changed(p);
        if(success)verifiedAt.put(p.source.id,System.currentTimeMillis());
        else {verifiedAt.remove(p.source.id);deniedUntil.put(p.source.id,System.currentTimeMillis()+8_000);}
        p.done.countDown();p.browserToken.cancel();active=null;notifyAll();
    }
    public boolean verify(String url,Map<String,String> headers,CancellationToken token)throws SourceException {
        if(Looper.myLooper()==Looper.getMainLooper())throw SourceException.unsupported("verification on UI thread");
        String h=host(url);if(h==null)return false;SourceInfo source;synchronized(this){source=owners.get(h);}if(source==null)return false;
        clearPersistedClearanceForSource(source.id);
        // The browser already handed us this exact page after the reader cleared the check.
        if(browserHtml(url)!=null)return true;
        // A clearance that was issued seconds ago is still propagating to the edge: answer the
        // immediate retries without reopening the browser. Anything older is not trusted, otherwise
        // a clearance the site later stops accepting would lock the reader out for the whole process.
        Long verified=verifiedAt.get(source.id);
        if(verified!=null && System.currentTimeMillis()-verified<VERIFIED_GRACE_MS)return true;
        verifiedAt.remove(source.id);
        Long cooldown=deniedUntil.get(source.id);if(cooldown!=null && cooldown>System.currentTimeMillis())return false;
        long deadline=System.currentTimeMillis()+180_000;Pending p;
        try {
            synchronized(this) {
                while(active!=null && !active.source.id.equals(source.id)) {
                    token.throwIfCancelled();if(System.currentTimeMillis()>deadline)return false;wait(100);
                }
                if(active==null) {
                    p=new Pending(ids.incrementAndGet(),source,url,headers,sourceHosts.get(source.id));
                    p.silent=browserSources.contains(source.id);
                    active=p;
                    final Pending launch=p;
                    final long launchDeadline=System.currentTimeMillis()+5000;
                    main.post(new Runnable() { public void run() {
                        Activity a=foreground.get();
                        if(pending(launch.id)==null)return;
                        if(a==null || a.isFinishing() || a.isDestroyed() || a instanceof VerificationActivity) {
                            if(System.currentTimeMillis()<launchDeadline){main.postDelayed(this,150);return;}
                            complete(launch.id,false);return;
                        }
                        try { a.startActivity(new Intent(a,VerificationActivity.class).putExtra("requestId",launch.id).putExtra("silent",launch.silent)); }
                        catch(RuntimeException e){complete(launch.id,false);}
                    }});
                } else p=active;
                p.waiters++;
            }
            try {
                while(!p.done.await(100,TimeUnit.MILLISECONDS)) {
                    token.throwIfCancelled();if(System.currentTimeMillis()>deadline) {complete(p.id,false);break;}
                }
                token.throwIfCancelled();return p.success;
            } finally {
                synchronized(this){p.waiters--;if(p.waiters==0 && p.done.getCount()>0)complete(p.id,false);}
            }
        } catch(InterruptedException e){Thread.currentThread().interrupt();throw SourceException.cancelled();}
    }
    public void onActivityResumed(Activity a){foreground=new WeakReference<>(a);}
    public void onActivityPaused(Activity a){if(foreground.get()==a)foreground.clear();}
    public void onActivityDestroyed(Activity a){if(foreground.get()==a)foreground.clear();}
    public void onActivityCreated(Activity a,Bundle b){}
    public void onActivityStarted(Activity a){}
    public void onActivityStopped(Activity a){}
    public void onActivitySaveInstanceState(Activity a,Bundle b){}
}
