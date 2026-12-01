package com.kage.reader.sources;

import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.jsoup.Jsoup;

/** Protocol simulation, NOT a production CAPTCHA solver or real-site/browser test. */
public final class BrowserVerificationSelfTest {
    private static int checks;
    private static void check(boolean ok,String name){checks++;System.out.println((ok?"PASS ":"FAIL ")+name);if(!ok)throw new AssertionError(name);}
    private static void send(com.sun.net.httpserver.HttpExchange ex,int code,String body,String...headers)throws Exception {
        for(int i=0;i<headers.length;i+=2)ex.getResponseHeaders().add(headers[i],headers[i+1]);
        byte[] b=body.getBytes(StandardCharsets.UTF_8);ex.sendResponseHeaders(code,b.length);
        try(java.io.OutputStream out=ex.getResponseBody()){out.write(b);}
    }
    private static final class FakeSession implements WebsiteSession {
        String cookie;int calls;boolean grant=true;String verifiedUrl;long generation;
        public String userAgent(){return "TestWebView/1";}
        public String cookies(String url){return URI.create(url).getHost().equals("127.0.0.1")?cookie:null;}
        public void receiveCookies(String url,Map<String,List<String>> headers){
            for(Map.Entry<String,List<String>> e:headers.entrySet())if("Set-Cookie".equalsIgnoreCase(e.getKey())){cookie=e.getValue().get(0).split(";",2)[0];generation++;}
        }
        public String cachePartition(String url){return "fake:"+generation;}
        public boolean verify(String url,Map<String,String> h,CancellationToken t)throws SourceException{
            t.throwIfCancelled();calls++;verifiedUrl=url;
            if(grant){cookie="test_session=valid";generation++;}return grant;
        }
    }
    public static void main(String[] args)throws Exception {
        check(HttpClient.looksLikeChallenge("<html><body>İnsan Doğrulaması. Doğrulama başarısız. Korunan içerik — otomatik erişim engellendi</body></html>"),
                "ArazNovel Turkish Turnstile challenge page is detected");
        HttpServer server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        AtomicInteger guarded=new AtomicInteger(),plain=new AtomicInteger(),post=new AtomicInteger();
        server.createContext("/detail",ex->{try{
            boolean valid="test_session=valid".equals(ex.getRequestHeaders().getFirst("Cookie"));
            send(ex,valid?200:403,valid?"<h1>Sample details</h1>":"<title>Just a moment...</title>","Content-Type","text/html");
        }catch(Exception e){throw new RuntimeException(e);}});
        server.createContext("/chapters",ex->{try{
            boolean valid="test_session=valid".equals(ex.getRequestHeaders().getFirst("Cookie"));
            send(ex,valid?200:403,valid?"<a href='/chapter/1'>Chapter 1</a>":"<title>Just a moment...</title>","Content-Type","text/html");
        }catch(Exception e){throw new RuntimeException(e);}});
        server.createContext("/reader-image",ex->{try{
            boolean valid="test_session=valid".equals(ex.getRequestHeaders().getFirst("Cookie"));
            byte[] body=valid?new byte[]{(byte)137,80,78,71,13,10,26,10}:new byte[]{60,104,116,109,108,62};
            ex.getResponseHeaders().add("Content-Type",valid?"image/png":"text/html");
            ex.sendResponseHeaders(valid?200:403,body.length);
            try(java.io.OutputStream out=ex.getResponseBody()){out.write(body);}
        }catch(Exception e){throw new RuntimeException(e);}});
        server.createContext("/guard",ex->{try{
            guarded.incrementAndGet();boolean valid="test_session=valid".equals(ex.getRequestHeaders().getFirst("Cookie"));
            send(ex,200,valid?"<div class='page-item-detail'><h3 class='post-title'><a href='/manga/sample/'>Sample</a></h3></div>":"<title>Just a moment...</title>","Content-Type","text/html");
        }catch(Exception e){throw new RuntimeException(e);}});
        AtomicInteger delayedGuard=new AtomicInteger();
        server.createContext("/delayed-guard",ex->{try{
            int n=delayedGuard.incrementAndGet();
            boolean valid="test_session=valid".equals(ex.getRequestHeaders().getFirst("Cookie"));
            boolean ready=valid && n>=4;
            send(ex,ready?200:403,ready?"<div class='page-item-detail'><h3>Delayed Sample</h3></div>":"<title>Just a moment...</title>","Content-Type","text/html");
        }catch(Exception e){throw new RuntimeException(e);}});
        server.createContext("/deny403",ex->{try{send(ex,403,"denied");}catch(Exception e){throw new RuntimeException(e);}});
        server.createContext("/rate",ex->{try{send(ex,429,"rate limited");}catch(Exception e){throw new RuntimeException(e);}});
        server.createContext("/mime",ex->{try{send(ex,200,"fake","Content-Type","image/jpeg");}catch(Exception e){throw new RuntimeException(e);}});
        server.createContext("/post",ex->{try{post.incrementAndGet();send(ex,403,"<title>Just a moment...</title>");}catch(Exception e){throw new RuntimeException(e);}});
        server.createContext("/plain",ex->{try{plain.incrementAndGet();send(ex,200,"ok:"+ex.getRequestHeaders().getFirst("User-Agent")+":"+ex.getRequestHeaders().getFirst("Cookie"),"Content-Type","text/plain");}catch(Exception e){throw new RuntimeException(e);}});
        server.createContext("/set",ex->{try{send(ex,200,"ok","Content-Type","text/plain","Set-Cookie","test_session=valid; Path=/; HttpOnly");}catch(Exception e){throw new RuntimeException(e);}});
        server.createContext("/redirect-cookie",ex->{ex.getResponseHeaders().add("Set-Cookie","test_session=valid; Path=/; HttpOnly");ex.getResponseHeaders().add("Location","/guard");ex.sendResponseHeaders(302,-1);ex.close();});
        server.createContext("/foreign",ex->{ex.getResponseHeaders().add("Location","http://localhost:"+server.getAddress().getPort()+"/plain");ex.sendResponseHeaders(302,-1);ex.close();});
        server.createContext("/header-challenge",ex->{try{send(ex,200,"<html>security check</html>","cf-mitigated","challenge","Content-Type","text/html");}catch(Exception e){throw new RuntimeException(e);}});
        server.start();String base="http://127.0.0.1:"+server.getAddress().getPort();
        try {
            FakeSession s=new FakeSession();HttpClient client=new HttpClient(10000,10000,1,0);client.setWebsiteSession(s);CancellationToken token=new CancellationToken().allowInteractiveVerification();
            check(client.getString(base+"/guard",null,token).contains("Sample"),"HTTP200 challenge retries the original catalogue after interactive approval");
            check(s.calls==1 && guarded.get()==2,"one verification and one continuation GET");
            s.cookie=null;s.calls=0;s.generation++;
            int delayedBefore=delayedGuard.get();
            check(client.getString(base+"/delayed-guard",null,token).contains("Delayed Sample") &&
                    s.calls==1 && delayedGuard.get()-delayedBefore==4,
                    "original catalogue GET automatically retries while verified clearance propagates");
            check(client.getString(base+"/detail",null,token).contains("Sample details"),"verified session is reused on manga details");
            check(client.getString(base+"/chapters",null,token).contains("Chapter 1"),"verified session is reused on chapter list");
            check(client.getBytes(base+"/reader-image",null,token).length==8,"verified session is reused on reader image request");
            check(s.calls==1,"catalogue, details, chapters and reader image share one verification session");
            check(s.verifiedUrl.equals(base+"/delayed-guard"),"selected original URL retained after clearance propagation retries");

            s.cookie=null;s.calls=0;s.generation++;
            check(client.getBytes(base+"/reader-image",null,token).length==8 && s.calls==1,
                    "user-initiated reader image GET can request one manual verification");
            s.cookie=null;s.calls=0;s.generation++;
            try { client.getBytes(base+"/reader-image",null,new CancellationToken()); check(false,"background image fetch must not open verification"); }
            catch(SourceException e) { check(s.calls==0 && e.httpCode==403,"background image fetch stays non-interactive"); }
            s.cookie="test_session=valid";s.generation++;

            check(client.getString(base+"/plain",Collections.singletonMap("User-Agent","Wrong"),token).contains("TestWebView/1"),"native request uses WebView session user agent");
            int before=plain.get();client.getString(base+"/plain",Collections.singletonMap("User-Agent","Wrong"),token);check(plain.get()==before,"same session uses cached response");
            s.generation++;client.getString(base+"/plain",Collections.singletonMap("User-Agent","Wrong"),token);check(plain.get()==before+1,"session generation partitions text cache");
            s.cookie=null;s.generation++;s.calls=0;
            check(client.getString(base+"/guard",null,token).contains("Sample") && s.calls==1,"invalidated simulated session requests re-verification");
            s.cookie=null;s.calls=0;s.generation++;s.grant=false;
            try{client.getString(base+"/guard",null,token);check(false,"denied verification must fail");}catch(SourceException e){check(e.kind==SourceException.Kind.ACCESS_RESTRICTED && s.calls==1,"denial remains restricted without loop");}
            s.calls=0;s.grant=true;
            try{client.getString(base+"/deny403",null,token);check(false,"persistent403 must fail");}catch(SourceException e){check(s.calls==1 && e.httpCode==403,"plain403 gets one interactive opportunity, not an infinite loop");}
            s.calls=0;
            try{client.getString(base+"/rate",null,token);check(false,"429 must fail");}catch(SourceException e){check(s.calls==0 && e.httpCode==429,"plain rate limit does not launch verification");}
            try{client.postForm(base+"/post",Collections.singletonMap("action","read"),null,token);check(false,"POST must fail");}catch(SourceException e){check(s.calls==0 && post.get()==1,"form POST never auto-replayed or verified by transport");}
            s.calls=0;
            try{client.postReadOnlyForm(base+"/post",Collections.singletonMap("action","read"),null,base+"/guard",token);check(false,"persistent read-only POST must fail");}
            catch(SourceException e){check(s.calls==1 && post.get()==3 && s.verifiedUrl.endsWith("/guard"),"explicit read-only AJAX gets one replay after verifying its parent page");}
            s.calls=0;
            client.setInteractiveVerification(false);s.cookie=null;s.generation++;
            try{client.getString(base+"/guard",null,token);check(false,"probe remains restricted");}catch(SourceException e){check(s.calls==0,"verification probe never recursively launches browser");}
            try{client.getBytes(base+"/guard",null,token);check(false,"image challenge must fail");}catch(SourceException e){check(s.calls==0 && e.captcha,"image fetch detects HTML challenge without launching browser");}
            try{client.getString(base+"/mime",null,token);check(false,"non-text must fail");}catch(SourceException e){check(e.kind==SourceException.Kind.FORMAT,"HTTP200 wrong MIME is not verified catalogue success");}
            check(client.getString(base+"/set",null,token).equals("ok") && "test_session=valid".equals(s.cookie),"Set-Cookie response synchronized before subsequent requests");
            s.cookie=null;s.generation++;
            check(client.getString(base+"/redirect-cookie",null,token).contains("Sample"),"Set-Cookie on redirect applied to destination request");
            String foreign=client.getString(base+"/foreign",Collections.singletonMap("Authorization","Bearer fake"),token);
            check(foreign.endsWith(":null"),"cross-host redirect does not forward session cookie");
            try{client.getString(base+"/header-challenge",null,token);check(false,"mitigated header must fail");}catch(SourceException e){check(e.captcha,"cf-mitigated challenge header recognized even without usual HTML markers");}
            CancellationToken cancelled=new CancellationToken();cancelled.cancel();
            try{client.getString(base+"/guard",null,cancelled);check(false,"cancelled request must fail");}catch(SourceException e){check(e.kind==SourceException.Kind.CANCELLED,"cancelled original request cannot continue");}
            check(HttpClient.looksLikeChallenge("<title data-x='x'> Verify you are human </title>"),"title-based human verification detection");
            check(!HttpClient.looksLikeChallenge("<title>Manga</title><footer>recaptcha plugin</footer>"),"normal CAPTCHA plugin mention is not a challenge");
            check(!HttpClient.looksLikeChallenge("<title>Manga</title><script src='/cdn-cgi/challenge-platform/scripts/jsd/main.js'></script>"),"Cloudflare analytics/JSD script on normal page is not itself a challenge");
            try{VerificationGatedMadaraSource.requireMadara(Jsoup.parse("<title>Welcome</title><p>Not manga</p>"));check(false,"noncatalogue must fail");}catch(SourceException e){check(e.kind==SourceException.Kind.PARSE,"cleared200 without manga structure is rejected");}
            VerificationGatedMadaraSource.requireMadara(Jsoup.parse("<div class='page-item-detail'><h3 class='post-title'><a href='/x/'>Real listing</a></h3></div>"));check(true,"runtime manga structure gate accepts synthetic catalogue fixture");
        } finally {server.stop(0);}
        System.out.println(checks+" verification checks, 0 failures (simulation only)");
    }
}
