# Yomi 0.6.3 targeted hotfix report

## Changes in this source snapshot

- `app/src/main/java/com/kage/reader/VerificationActivity.java`
  - Replaced the previous multi-button verification screen with a minimal dark `Just a moment...` browser view.
  - Loads the original source URL in WebView and preserves the source-scoped browser session.
  - Shows a short browser-check loading state while the real website page loads.
  - Does not inject challenge-solving scripts, click CAPTCHA controls, or bypass human verification.
  - Session confirmation accepts either a manga-structure HTML response or a real image response, so chapter-image challenges are not incorrectly rejected as non-text responses.

- `yomi-engine/src/main/kotlin/com/kage/reader/yomi/bridge/YomiEngine.kt`
  - Recognizes Cloudflare's `cf-mitigated: challenge` response header in addition to HTML challenge markers.
  - For idempotent GET requests, invokes the first-party WebView verification flow and retries the original GET once after user approval.
  - Does not automatically replay POST requests.
  - Refreshes the source's chapter model once when a chapter ID is missing from the in-memory map, then validates returned reading-page URLs.

- `app/src/main/java/com/kage/reader/ui/BrowseScreen.java`
  - Random discovery no longer depends on sources being pinned for feed/search.
  - Skips sources explicitly marked `UPSTREAM_BROKEN`, empty catalogues, and failed requests; tries up to 30 shuffled candidates before reporting no result.

- `app/src/main/java/com/kage/reader/ReaderActivity.java`
  - Cancels the previous chapter request when navigating to another chapter, preventing stale work from interfering with the current reader load.

- `app/build.gradle`, `README.md`
  - Version updated to 0.6.3 / versionCode 17.
  - Documents the scope and remaining live-site limitations.

## Validation status

- Static source checks: balanced braces/parentheses in the four changed implementation files.
- Kotlin parser invocation: no syntax/`expecting` diagnostics; full compilation could not be completed because the dependency classpath is not present.
- Gradle build attempt: blocked before configuration because this environment could not resolve `services.gradle.org` to download Gradle 8.9 (`UnknownHostException`).
- Android SDK/device tests: not run in this environment.
- Live website acceptance: not run; this archive does not claim that all registered domains are currently reachable or that every source is operational.

## Important scope

The upstream catalogue contains 1,256 registered parser adapters, including entries marked broken upstream. A registered parser is not proof of live functionality. Sites can change markup, rate-limit requests, require unsupported browser features, or remain inaccessible. Those sources need individual live fixtures and source-specific corrections. Cloudflare human verification remains user-operated.
