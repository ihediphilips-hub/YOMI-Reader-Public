# Security and integrity review — YOMI v0.4.1

Date: 2026-11-27. Scope: correction build source and packaged artifacts.

## Network/browser controls

- Manifest requests only `INTERNET`; cleartext traffic is disabled. Verification rejects non-HTTPS/non-registered origins.
- WebView verification is non-exported. File/content URL access, universal file access, mixed content, geolocation, multiple windows and site permission requests are disabled. SSL errors cancel.
- JavaScript is enabled only so the user can operate the website's own legitimate challenge page. There is no `addJavascriptInterface`, injected automation, CAPTCHA solver, headless browser or challenge-token extraction.
- WebView debugging is disabled; screenshot capture of verification is blocked with `FLAG_SECURE`.
- First-party cookies remain in Android's private CookieManager. No cookies/tokens are written to preferences, intents, logs, reports, crash messages or deliverable files.
- Backup/transfer exclusions cover the WebView profile while existing reader database backup rules remain.
- Only registered source hosts participate in cookie/UA bridging; cross-host redirects strip authorization/cookie/referer and fetch destination cookies separately; HTTPS downgrade rejected; TLS verification not relaxed.

## Content/parsing controls

- HTML/parser output is text; no user-supplied HTML is rendered as active app markup. Remote images are decoded with bounds; no plugin/webview content injection.
- Source identifiers/URLs remain confined to profile hosts. Unknown/blocked sites are not routed through a guessed parser.
- Fixture-only and synthetic ToonGod tests are labelled; no challenge-cleared live content is claimed.
- Public smoke evidence is sanitised to source ID/status/counts and sample title, excluding credentials, cookies and headers.

## Platform/storage controls

- Existing application ID, database schema v1 and database files preserved. No data reset/migration.
- No new dangerous permission, exported component or content provider.
- Debug build and test APK are not production releases. No original signing key was available. Same-certificate requirement is documented; certificate comparison covers the prior delivered APK only.
- Source delivery excludes cookies, credentials, tokens, APKs, Gradle caches and copied third-party app code/assets.

## Residual risks

1. WebView and native HTTP may present divergent TLS/network fingerprints; legitimate sites can still reject native access. No fingerprint spoofing is performed.
2. A site acceptance can expire or be revoked; persistent cookies do not guarantee restarts/network changes.
3. Same-origin source declarations share one WebView cookie partition.
4. Debug APK cannot be assumed upgrade-compatible with an independently installed production APK.
5. All new source parsing remains subject to untrusted HTML changes and must fail visibly rather than pretend success.
6. No device execution or remote CI was performed in this environment.

## Verification performed

- 20,224 fixture assertions, 38 correction checks, 25 browser protocol simulations, 32 HTTP/registry checks pass.
- 28-source public native-JVM sample attempted; 27 catalogue/cover/reading-page lists and 26 first-page images; failures recorded honestly.
- Android application and instrumentation APKs assembled; instrumentation not run.
- APK signature and SHA-256 recorded; storage/ID/URL structural comparisons recorded.
