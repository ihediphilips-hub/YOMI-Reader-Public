package com.kage.reader;

import android.app.Application;
import android.test.InstrumentationTestCase;
import android.webkit.CookieManager;
import android.webkit.WebSettings;
import com.kage.reader.core.BrowserSessions;
import com.kage.reader.sources.SourceInfo;
import com.kage.reader.sources.SourceRegistry;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;

/** Device tests using reserved example domains. No network requests, production cookies or challenge solving. */
@SuppressWarnings("deprecation")
public final class BrowserSessionDeviceTest extends InstrumentationTestCase {
    public void testNativeWebViewCookieContinuityAndHostIsolation() throws Throwable {
        Application app=(Application)getInstrumentation().getTargetContext().getApplicationContext();
        SourceRegistry registry=new SourceRegistry();
        registry.addInfo(new SourceInfo.Builder("example-a","A").baseUrl("https://example.org").build());
        registry.addInfo(new SourceInfo.Builder("example-b","B").baseUrl("https://example.net").build());
        AtomicReference<BrowserSessions> holder=new AtomicReference<>();
        runTestOnUiThread(()->holder.set(new BrowserSessions(app,registry)));
        BrowserSessions sessions=holder.get();
        try {
            String before=sessions.cachePartition("https://example.org/");
            sessions.receiveCookies("https://example.org/",Collections.singletonMap("Set-Cookie",Collections.singletonList("kage_device_fixture=ok; Max-Age=600; Path=/; Secure; HttpOnly")));
            assertTrue(sessions.cookies("https://example.org/").contains("kage_device_fixture=ok"));
            String foreign=sessions.cookies("https://example.net/");assertTrue(foreign==null || !foreign.contains("kage_device_fixture"));
            assertNull(sessions.cookies("https://unregistered.example/"));
            assertNull(sessions.cookies("http://example.org/"));
            assertFalse(before.equals(sessions.cachePartition("https://example.org/")));
            AtomicReference<String> agent=new AtomicReference<>();runTestOnUiThread(()->agent.set(WebSettings.getDefaultUserAgent(app)));
            assertEquals(agent.get(),sessions.userAgent());
            sessions.flush();
            AtomicReference<BrowserSessions> recreated=new AtomicReference<>();runTestOnUiThread(()->recreated.set(new BrowserSessions(app,registry)));
            assertTrue(recreated.get().cookies("https://example.org/").contains("kage_device_fixture=ok"));
            // Above recreates the bridge, not the OS process; real restart remains a separate manual gate.
        } finally {
            sessions.receiveCookies("https://example.org/",Collections.singletonMap("Set-Cookie",Collections.singletonList("kage_device_fixture=; Max-Age=0; Path=/; Secure; HttpOnly")));
            sessions.flush();
        }
    }
}
