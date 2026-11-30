package com.kage.reader.sources;

import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Dependency-free self test using only a loopback HTTP server.
 * Exits with a non-zero status if any check fails.
 */
public final class SourceEngineSelfTest {
    private static int checks = 0;
    private static final List<String> failures = new ArrayList<>();

    private static void check(boolean ok, String name) {
        checks++;
        if (!ok) failures.add(name);
        System.out.println((ok ? "PASS  " : "FAIL  ") + name);
    }

    private static void send(com.sun.net.httpserver.HttpExchange ex, int code, String body, String... headers)
            throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        for (int i = 0; i + 1 < headers.length; i += 2) ex.getResponseHeaders().add(headers[i], headers[i + 1]);
        ex.sendResponseHeaders(code, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    /** Minimal source that implements nothing, to test default behaviour. */
    private static final class EmptySource implements MangaSource {
        private final SourceInfo info;

        EmptySource(String id) {
            info = new SourceInfo.Builder(id, "Empty " + id).baseUrl("https://example.invalid").build();
        }

        @Override
        public SourceInfo getInfo() {
            return info;
        }
    }

    /** A source qualifies for user-facing lists only with explicit WORKING evidence. */
    private static final class VerifiedSource implements MangaSource {
        private final SourceInfo info;
        VerifiedSource(String id) {
            info = new SourceInfo.Builder(id, "Verified " + id)
                    .baseUrl("https://verified.example")
                    .verified(true).deviceVerified(true).researchStatus("WORKING")
                    .capability(Capability.POPULAR).capability(Capability.DETAILS)
                    .capability(Capability.CHAPTERS).capability(Capability.PAGES).build();
        }
        @Override public SourceInfo getInfo() { return info; }
    }

    public static void main(String[] args) throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        final AtomicInteger okHits = new AtomicInteger();
        final AtomicInteger notFoundHits = new AtomicInteger();
        final AtomicInteger flakyHits = new AtomicInteger();
        final AtomicInteger deadHits = new AtomicInteger();
        final AtomicInteger blockedHits = new AtomicInteger();
        final AtomicInteger forbiddenHits = new AtomicInteger();

        server.createContext("/ok", ex -> {
            okHits.incrementAndGet();
            String ref = ex.getRequestHeaders().getFirst("Referer");
            send(ex, 200, "hello " + (ref == null ? "" : ref), "Content-Type", "text/plain; charset=utf-8");
        });
        server.createContext("/echo", ex -> {
            byte[] in = ex.getRequestBody().readAllBytes();
            send(ex, 200, ex.getRequestMethod() + ":" + new String(in, StandardCharsets.UTF_8)
                    + ":" + ex.getRequestHeaders().getFirst("X-Requested-With"));
        });
        server.createContext("/missing", ex -> {
            notFoundHits.incrementAndGet();
            send(ex, 404, "nope");
        });
        server.createContext("/flaky", ex -> {
            int n = flakyHits.incrementAndGet();
            if (n < 3) send(ex, 503, "try later");
            else send(ex, 200, "recovered");
        });
        server.createContext("/dead", ex -> {
            deadHits.incrementAndGet();
            send(ex, 500, "broken");
        });
        server.createContext("/captcha", ex -> {
            blockedHits.incrementAndGet();
            send(ex, 403, "<html><title>Just a moment...</title></html>");
        });
        server.createContext("/forbidden", ex -> {
            forbiddenHits.incrementAndGet();
            send(ex, 403, "plain forbidden");
        });
        server.createContext("/slow", ex -> {
            try {
                Thread.sleep(1500);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
            send(ex, 200, "late");
        });
        server.createContext("/normal-captcha", ex -> send(ex, 200, "<html><title>Manga</title><footer>captcha plugin</footer></html>", "Content-Type", "text/html"));
        server.createContext("/json-captcha", ex -> send(ex, 200, "{\"title\":\"captcha\"}", "Content-Type", "application/json"));
        server.createContext("/wrong-type", ex -> send(ex, 200, "not an html document", "Content-Type", "image/jpeg"));
        server.createContext("/challenge200", ex -> send(ex, 200, "<title>Just a moment...</title>", "Content-Type", "text/html"));
        server.createContext("/redirect", ex -> { ex.getResponseHeaders().add("Location", "/normal-captcha"); ex.sendResponseHeaders(302,-1); ex.close(); });
        server.start();
        String base = "http://127.0.0.1:" + server.getAddress().getPort();

        HttpClient client = new HttpClient(2000, 2000, 3, 20);
        CancellationToken token = new CancellationToken();

        try {
            java.util.Map<String, String> h = new java.util.HashMap<>();
            h.put("Referer", "https://ref.example");
            String body = client.getString(base + "/ok", h, token);
            check(body.equals("hello https://ref.example"), "200 returns body and sends custom headers");
        } catch (SourceException e) {
            check(false, "200 returns body: " + e);
        }

        try {
            java.util.Map<String, String> form = new java.util.LinkedHashMap<>();
            form.put("action", "manga_get_chapters");
            form.put("manga", "a b&c");
            java.util.Map<String, String> xh = new java.util.HashMap<>();
            xh.put("X-Requested-With", "XMLHttpRequest");
            String echoed = client.postForm(base + "/echo", form, xh, token);
            check(echoed.equals("POST:action=manga_get_chapters&manga=a+b%26c:XMLHttpRequest"),
                    "POST sends an encoded form body and headers");
        } catch (SourceException e) {
            check(false, "POST form: " + e);
        }

        try {
            client.getString(base + "/missing", null, token);
            check(false, "404 throws");
        } catch (SourceException e) {
            check(e.kind == SourceException.Kind.NOT_FOUND && e.httpCode == 404, "404 maps to NOT_FOUND");
            check(notFoundHits.get() == 1, "404 is not retried");
        }

        try {
            String body = client.getString(base + "/flaky", null, token);
            check(body.equals("recovered") && flakyHits.get() == 3, "503 twice then 200 succeeds after bounded retries");
        } catch (SourceException e) {
            check(false, "flaky source recovers: " + e);
        }

        try {
            client.getString(base + "/dead", null, token);
            check(false, "persistent 500 throws");
        } catch (SourceException e) {
            check(e.kind == SourceException.Kind.SITE_UNAVAILABLE && e.httpCode == 500, "persistent 500 maps to SITE_UNAVAILABLE");
            check(deadHits.get() == 3, "persistent 500 stops after exactly 3 attempts, not forever");
        }

        try {
            client.getString(base + "/captcha", null, token);
            check(false, "captcha throws");
        } catch (SourceException e) {
            check(e.kind == SourceException.Kind.ACCESS_RESTRICTED && e.captcha, "captcha page maps to ACCESS_RESTRICTED (captcha)");
            check(blockedHits.get() == 1, "captcha is not retried or bypassed");
            check(e.userMessage().toLowerCase(java.util.Locale.ROOT).contains("captcha"), "captcha message is explicit");
        }

        // Background jobs must never launch the browser. Only a token explicitly
        // associated with a user-opened source may request interactive verification.
        HttpClient verificationClient = new HttpClient(2000, 2000, 1, 0);
        final AtomicInteger verificationCalls = new AtomicInteger();
        verificationClient.setWebsiteSession(new WebsiteSession() {
            @Override public String userAgent() { return "Yomi test"; }
            @Override public String cookies(String url) { return null; }
            @Override public void receiveCookies(String url, java.util.Map<String,java.util.List<String>> headers) {}
            @Override public String cachePartition(String url) { return "verification-test"; }
            @Override public boolean verify(String url, java.util.Map<String,String> headers, CancellationToken request) {
                verificationCalls.incrementAndGet();
                return false;
            }
        });
        try {
            verificationClient.getString(base + "/captcha?mode=background", null, new CancellationToken());
            check(false, "background challenge remains restricted");
        } catch (SourceException e) {
            check(e.kind == SourceException.Kind.ACCESS_RESTRICTED && verificationCalls.get() == 0,
                    "background request never launches browser verification");
        }
        try {
            verificationClient.getString(base + "/captcha?mode=user", null,
                    new CancellationToken().allowInteractiveVerification());
            check(false, "user-initiated challenge remains restricted until verified");
        } catch (SourceException e) {
            check(e.kind == SourceException.Kind.ACCESS_RESTRICTED && verificationCalls.get() == 1,
                    "user-opened source may launch browser verification");
        }


        try {
            client.getString(base + "/forbidden", null, token);
            check(false, "403 throws");
        } catch (SourceException e) {
            check(e.kind == SourceException.Kind.ACCESS_RESTRICTED && !e.captcha && forbiddenHits.get() == 1,
                    "plain 403 maps to ACCESS_RESTRICTED without retry");
        }

        try {
            new HttpClient(2000, 300, 1, 10).getString(base + "/slow", null, new CancellationToken());
            check(false, "slow response throws");
        } catch (SourceException e) {
            check(e.kind == SourceException.Kind.TIMEOUT, "read timeout maps to TIMEOUT");
        }

        int closedPort;
        try (ServerSocket s = new ServerSocket(0, 0, java.net.InetAddress.getByName("127.0.0.1"))) {
            closedPort = s.getLocalPort();
        }
        try {
            new HttpClient(500, 500, 2, 10).getString("http://127.0.0.1:" + closedPort + "/", null, token);
            check(false, "closed port throws");
        } catch (SourceException e) {
            check(e.kind == SourceException.Kind.NETWORK, "connection refused maps to NETWORK");
        }

        try {
            client.getString("file:///etc/passwd", null, token);
            check(false, "file URL rejected");
        } catch (SourceException e) {
            check(e.kind == SourceException.Kind.NETWORK, "non-http(s) URL is rejected");
        }

        CancellationToken cancelled = new CancellationToken();
        cancelled.cancel();
        int before = okHits.get();
        try {
            client.getString(base + "/ok", null, cancelled);
            check(false, "cancelled token throws");
        } catch (SourceException e) {
            check(e.kind == SourceException.Kind.CANCELLED && okHits.get() == before, "cancelled token stops before any request");
        }

        // Registry behaviour
        SourceRegistry registry = new SourceRegistry();
        registry.addInfo(new SourceInfo.Builder("planned", "Planned One").build());
        registry.addInfo(new SourceInfo.Builder("blocked", "Blocked One").unsupported(true).note("needs login").build());
        registry.addInfo(new SourceInfo.Builder("planned", "Duplicate").build());
        registry.registerConnector(new EmptySource("working"));
        check(registry.getInfos().size() == 3, "registry keeps 3 distinct sources");
        check(registry.statusOf("planned") == SourceStatus.PLANNED, "declared source without connector is PLANNED");
        check(registry.statusOf("blocked") == SourceStatus.UNSUPPORTED, "unsupported flag yields UNSUPPORTED");
        check(registry.statusOf("working") == SourceStatus.UNVERIFIED, "registered but unverified connector is UNVERIFIED");
        check(registry.getWorking().size() == 1, "only connectors are listed as working");
        check(!registry.isAvailable("working"), "connector registration alone does not qualify as app-available");
        check(registry.getAvailableWorking().isEmpty(), "unverified connector is excluded from user-facing source lists");
        registry.registerConnector(new MangaSource() {
            private final SourceInfo info = new SourceInfo.Builder("device-pending", "Device Pending")
                    .verified(true).researchStatus("WORKING")
                    .capability(Capability.POPULAR).capability(Capability.DETAILS)
                    .capability(Capability.CHAPTERS).capability(Capability.PAGES).build();
            @Override public SourceInfo getInfo() { return info; }
        });
        check(registry.statusOf("device-pending") == SourceStatus.UNVERIFIED,
                "metadata/fixture verification without Android device verification remains UNVERIFIED");
        check(!registry.isAvailable("device-pending"),
                "device-unverified source is excluded even with all reader capabilities");
        registry.registerConnector(new VerifiedSource("verified"));
        check(registry.isAvailable("verified"), "verified WORKING source with reader capabilities is app-available");
        check(registry.statusOf("verified") == SourceStatus.WORKING, "only verified source reports WORKING");
        check(registry.getAvailableWorking().size() == 1, "only explicitly verified sources reach app workflows");
        check(registry.getAvailableInfos().size() == 1, "source catalogue contains only verified working sources");
        check(registry.getProblems().size() == 1, "duplicate id is reported, not silently accepted");

        // Default connector operations are honestly unsupported
        MangaSource empty = new EmptySource("e");
        try {
            empty.search("x", 1, token);
            check(false, "default search throws");
        } catch (SourceException e) {
            check(e.kind == SourceException.Kind.UNSUPPORTED, "unimplemented operation throws UNSUPPORTED");
        }
        check(empty.getImageHeaders().get("Referer").equals("https://example.invalid"), "default image headers carry Referer");
        check(HttpClient.looksLikeChallenge("<title>Just a moment...</title>"), "challenge detector recognises a bot-check page");
        check(!HttpClient.looksLikeChallenge("<html>normal page</html>"), "challenge detector ignores normal pages");

        check(client.getString(base + "/normal-captcha", null, token).contains("Manga"), "normal HTML mentioning captcha is not blocked");
        check(client.getString(base + "/json-captcha", null, token).contains("captcha"), "JSON containing captcha is not a challenge");
        try { client.getString(base + "/wrong-type", null, token); check(false, "incorrect MIME rejected"); }
        catch (SourceException e) { check(e.kind == SourceException.Kind.FORMAT, "incorrect MIME maps to FORMAT"); }
        try { client.getString(base + "/challenge200", null, token); check(false, "HTTP200 challenge rejected"); }
        catch (SourceException e) { check(e.kind == SourceException.Kind.ACCESS_RESTRICTED, "HTTP200 browser verification is restricted"); }
        check(client.getText(base + "/redirect", null, token).finalUrl.endsWith("/normal-captcha"), "redirect final URL retained");
        int cachedBefore = okHits.get();
        client.getString(base + "/ok", java.util.Collections.singletonMap("Referer", "https://ref.example"), token);
        check(okHits.get() == cachedBefore, "identical request uses bounded text cache");
        check(!HttpClient.looksLikeChallenge("<html><footer>recaptcha plugin</footer></html>"), "captcha keyword alone does not classify a challenge");
        server.stop(0);
        System.out.println();
        System.out.println(checks + " checks, " + failures.size() + " failed");
        if (!failures.isEmpty()) {
            for (String f : failures) System.out.println("  failed: " + f);
            System.exit(1);
        }
    }
}
