# Browser-assisted verification — YOMI v0.4.1 correction build

Date: 2026-11-27. Version **0.4.1**, versionCode **6**; follows the delivered 0.4.0/code-5 browser build, requiring the same signing key for upgrade. Debug artifact only.

## Reference and current evidence

The user's described Kotatsu workflow is the functional reference: opening a source, encountering browser verification, completing the website's own challenge, then returning automatically to real catalogue data. Nine supplied reference screenshots are present and inspected. They illustrate the user-visible workflow, not proof of YOMI execution. No automated challenge solving behavior is copied. See `SOURCE_CORRECTION_REPORT.md`.

A fresh unauthenticated HTTPS check of `https://www.toongod.org/` returned **403**, `cf-mitigated: challenge`, and title **Just a moment...**. Other checked sources: Asura, ManhwaTop, Amuy and AllPornComic also returned challenge pages; MangaDex returned HTTP 200 with title MangaDex. See `BROWSER_ACCESS_INVESTIGATION.json`. These checks do not solve challenges, do not transfer external browser sessions, and do not establish Android compatibility.

The older unsupported explanation for ToonGod ('a phone app cannot do that') was incorrect as a general architectural claim and is superseded. ToonGod is now **BROWSER_VERIFICATION_PENDING**, with an explicitly experimental runtime-gated connector. It is not labeled fixture-backed or fully supported.

## Architecture selected

### 1. Visible Android WebView, in YOMI's existing task

`VerificationActivity` is a non-exported, user-operated WebView presented as a translucent bottom sheet over the screen that asked for verification (Kotatsu-style: rounded sheet, site host, close X, live `Solving captcha automatically…` status). It loads the actual source URL, enables the website's own JavaScript and DOM storage, and keeps the calling catalogue/details/reader screen visible and intact behind it. See `VERIFICATION-SHEET-UX.md`. There is no CAPTCHA solver, challenge automation, external cookie import, headless browser, injected script, native JavaScript bridge, TLS bypass or fabricated clearance token.

This browser is chosen instead of Custom Tabs because YOMI can access its own WebView `CookieManager` store. Chrome/Custom Tabs are a different browser profile and do not automatically share cookies with YOMI's HTTP client. An optional external-browser button explicitly warns about that limitation; it is browsing fallback, not a session-transfer mechanism.

### 2. A JVM session interface, implemented on Android

`WebsiteSession` is the platform-neutral interface. `BrowserSessions` implements it using Android `CookieManager`. All existing connectors continue to use the same `HttpClient`; existing HTML parsers are retained.

- `CookieManager.getCookie(request URL)` supplies permitted first-party cookies for that exact URL.
- HTTP `Set-Cookie` headers, including redirect responses, are returned to `CookieManager` with the response URL and original attributes. Writes use asynchronous callbacks, with a bounded worker wait before continuation.
- `CookieManager` remains the cookie authority: Secure, HttpOnly, Domain, Path and expiration are not replaced by a custom plaintext cookie file.
- The actual installed WebView default user-agent is used for both the WebView and native HTTP requests, including probes. No spoofed Chrome UA or fingerprint manipulation is used.
- Text/image cache identity includes a non-logged cookie fingerprint and session generation so a changed/expired session does not reuse the previous session's cache entry. Cookies and fingerprints are not diagnostic output.
- Browser changes increment the relevant source's cache generation. Success clears the HTTP response cache before the original request resumes.

### 3. Detection and bounded automatic continuation

A response is restricted when the `cf-mitigated` header says `challenge`, regardless of HTTP status; or when a recognized challenge title/form is present. A 200 status is never treated as catalogue success by itself. Normal HTML mentioning a CAPTCHA plugin, or including Cloudflare JavaScript Detections on an otherwise normal page, is not classified as a challenge solely from that script.

For a challenged catalogue/details/reader **GET**, the worker request pauses and asks the foreground activity to open the verification screen. It waits on a cancellable, bounded request coordinator; requests for the same source join the active verification instead of spawning browsers. Different sources are serialized. The original source, URL, operation stack and cancellation token remain in memory.

The user completes the legitimate challenge. A read-only page-state check must report a stable, non-empty page twice in a row, after which a separate native client confirms the original page with the same cookies/UA. It cannot recursively launch verification. The confirmation requires recognized manga-site structure on an allowed source host, not merely a 200 status or a cookie named `cf_clearance`.

Confirmation is three-way and bounded: **OK** closes the sheet immediately with success; **still challenged** re-checks with a visible hint (at most five confirmations); **inconclusive** (timeout, DNS/TLS error, redirect to an unregistered host) trusts the stable WebView page and hands the request back. Polling stops after roughly 2.5 minutes and the sheet stays interactive with an explicit hint. A failed probe can therefore never strand the reader on the website.

On success the sheet dismisses itself (cookies flushed first), the waiting GET retries exactly once with the current session, and the original connector parses the response.

Some sites accept the page in the browser while still answering `403 challenge` to the app's own socket, because clearance is scored with the client's TLS/HTTP2 fingerprint. The sheet therefore keeps the page the reader cleared (host+path key, 180 s, never persisted) and both HTTP stacks fall back to it when the native request is still challenged. The resource is discarded if it still looks like a challenge, and the source's "verified" state is invalidated so a later attempt can open the sheet again instead of failing permanently. See `VERIFICATION-SHEET-UX.md`. That parser is the final authority for actual titles, entries, chapters or reading pages. A failed parser is still a real error, not a successful empty catalogue. A failed second HTTP request remains restricted; there is no endless verification/retry loop.

Only foreground source page requests launch the browser. Logo/cover/image fetches detect HTML challenges but do not open verification screens automatically, avoiding unsolicited prompts from loading a grid. Their errors remain visible through the existing loader flow.

### 4. Read-only AJAX versus arbitrary POST

Generic `postForm` is never auto-replayed. An explicit `postReadOnlyForm` wrapper is used only for existing Madara catalogue-pagination and chapter-list AJAX (and the experimental ToonGod chapter list). If challenged, it verifies the parent HTML page and permits at most one deliberate replay of that read-only request. Arbitrary forms, purchases, login submissions or mutating POST operations do not receive this behavior.

Redirects are handled manually, capped at 8 hops. Set-Cookie is synchronized on every hop. HTTPS downgrade and invalid schemes/user-info are rejected. Authorization, Cookie and Referer headers are stripped on a host change; destination cookies are obtained for the destination URL, not forwarded from the origin. Generic POST 301/302/307/308 redirects are rejected rather than silently replayed; 303 changes to GET. Connector HTML URLs still must land within that source's configured hosts.

## Session scope and security

- Only registered source origins/profile hosts participate in the HTTP cookie bridge; no raw cookies are sent to image CDNs or unrelated/unregistered hosts.
- WebView top-level navigation is confined to the selected source's allowed HTTPS hosts. Cloudflare challenge subresources can load normally, but third-party cookies are disabled. Sites requiring another top-level authentication origin or third-party storage may fail, and need separate legitimate investigation rather than a broad allowlist.
- Domain isolation is provided by WebView's origin/cookie rules and the explicit HTTP host allowlist. This is **one app WebView profile, not a separate filesystem cookie database per source**. Two source declarations on the same exact browser origin necessarily share that site's session. Ambiguous HTTP ownership is not used for verification.
- Cookie data is stored in Android's app-private WebView profile; the app does not export cookie values, put them in preferences, intent extras, crash messages or reports, or grant a JavaScript interface.
- Backup/transfer rules exclude the WebView profile while retaining the existing reader/database backup behavior. Debug browser inspection is explicitly disabled. The verification screen uses `FLAG_SECURE` to keep challenge/session content out of screenshots.
- File/content access, mixed content, geolocation, extra browser windows and website permission requests are disabled; certificate errors cancel rather than proceed.
- Neither cookies nor `cf_clearance` are given invented expiration dates. The site's own expiration rules are honored. `flush()` requests storage durability, but does not make an expired or browser-session-only cookie permanently valid.
- DOM local storage is available to the website and persisted by WebView as supported. Per-tab JavaScript `sessionStorage` is not copied to the native HTTP client or promised across process restarts.
- Persistent cookies can be reused on restart if still accepted by the website. Session-only cookies, WebView upgrades, network/IP changes, expiry or server revocation may require verification again. Cookie validity is demonstrated by subsequent requests, not assumed from a cookie's presence.
- User cancellation, timeout, navigation cancellation, browser renderer loss and orphaned activity after process death do not continue the original request. No blocked URL/token is serialized for replay after process death. Existing screen restoration limitations remain; complete task-stack recovery across OS process death is not newly implemented.

## ToonGod integration

A dedicated `ToonGodSource` is registered for ToonGod. Its source-specific catalogue starts at `https://www.toongod.org/webtoon/`, not the homepage; genre links use `webtoon-genre`. Route correction was corroborated by indexed navigation and the public Kotatsu source configuration. The adapter uses the existing Madara-family extraction under explicit profile hosts, with observed next links/chapter markup. No cleared real ToonGod fixture was obtained; synthetic regression cases test route construction/extraction mechanics only. Latest/search are not advertised.

Fresh native-JVM catalogue request still returned HTTP 403 challenge. No real catalogue title, cover, details, chapter list, reading pages, device images or legitimate browser completion/restart acceptance has been verified. The remaining 27 fixture-backed profiles are separate; browser access cannot implement any of the 272 missing connectors.

## Tests run here

| Test | Outcome |
|---|---|
| Existing recorded-site parser suite | 17,647 assertions, 0 failures |
| Existing transport/registry suite | 32 checks, 0 failures |
| New browser-session protocol simulation | 25 checks, 0 failures |
| Debug application build | Passed |
| Android cookie-bridge instrumentation APK compilation/assembly | Passed; **not executed on a device** |
| Fresh unverified website checks | 6 sources; recorded in JSON |
| Legitimate ToonGod interactive challenge | **Not run: no Android device/user-operated WebView available** |
| Real ToonGod catalogue/details/chapters/reading/restart | **Not run** |

Simulation tests use loopback and synthetic session strings. They test one continuation after approval, denied verification, persistent 403, 429 behavior, arbitrary POST no-replay, explicit read-only AJAX replay, no recursive probe/image browser, MIME/challenge-header/title detection, Set-Cookie across redirects, cache generation, cross-host cookie separation, cancelled requests, and the runtime manga gate. They do not solve real Cloudflare challenges.

`BrowserSessionDeviceTest` uses reserved example domains and native CookieManager only, without requesting those websites. It checks the HTTP-cookie bridge, host isolation, matching UA and bridge-object recreation. It is supplied and compiled, but has not been executed here; bridge recreation is not a force-stop/process-restart test.

## Mandatory real-device acceptance gate

See `BROWSER_VERIFICATION_ACCEPTANCE.md`. Until that matrix is filled with actual device evidence, this addition is **implemented and locally built, not certified equivalent to Kotatsu's demonstrated flow**.

Cloudflare explicitly warns that embedded WebViews may have limited support and that a cookie is tied to the visitor/device. Matching UA/cookies is necessary session continuity plumbing, not a guarantee that native Java TLS/HTTP traffic will be accepted. Some sites may accept the page in WebView yet continue rejecting YOMI's native requests. Such a result remains an access limitation, with cancellation/external browsing available; YOMI does not change TLS fingerprints or circumvent the restriction.

## Primary references consulted

1. Android CookieManager API: https://developer.android.com/reference/android/webkit/CookieManager — getCookie/setCookie/flush, async write callbacks, domain and partition behavior.
2. Android WebView management: https://developer.android.com/develop/ui/views/layout/webapps/managing-webview — embedded browser lifecycle/provider constraints.
3. Cloudflare detection: https://developers.cloudflare.com/cloudflare-challenges/challenge-types/challenge-pages/detect-response/ — `cf-mitigated: challenge`, including responses returned with HTTP 200.
4. Cloudflare supported browsers: https://developers.cloudflare.com/cloudflare-challenges/reference/supported-browsers/ — embedded browser limitations and unsupported automated production challenge solving.
5. Cloudflare clearance: https://developers.cloudflare.com/turnstile/reference/pre-clearance-support/ — website-configured clearance lifetime, visitor/device binding, possible revocation; a Turnstile token is not automatically a reusable cookie.
