# Verification sheet — Kotatsu-style automatic return

Date: 2026-11-30. Applies to every source that answers with a Cloudflare challenge, not just Asura/ToonGod.

## Problem reported

The reference recording (38 s, Kotatsu) shows this sequence after tapping a source:

1. The source page opens and stays visible; a snackbar reads **"Solving captcha automatically…"**.
2. A bottom sheet slides up with the domain name, a close **X**, and the website's own Cloudflare page
   (`Just a moment...` → `Verify you are human` → `Verification successful. Waiting for www.toongod.org to respond.`).
3. The sheet closes **by itself** and the catalogue the reader came from finishes loading.

YOMI instead opened a full-screen black activity titled `Just a moment...`, and after a successful challenge it
often stayed on the website: the auto-close waited for the internal probe to agree, and that probe looped
forever whenever it could not confirm the session (timeouts, changed redirect target, an unregistered host).

## What changed

### 1. `VerificationActivity` is now a floating sheet, not a screen

- New theme `@style/YomiVerification` (`res/values/styles.xml`): translucent window, transparent background,
  dialog animation; declared on the activity in `AndroidManifest.xml`. The catalogue/details/reader screen stays
  visible behind a 60 % scrim, exactly like the recording.
- Layout built top-down: rounded drag handle → header (site host, `Cloudflare verification` subtitle, close **X**)
  → WebView (fills the sheet) → status row (`Solving captcha automatically…`).
- The status row switches to a green check with `Verification successful. Returning to <source>…` just before the
  sheet dismisses, so the reader sees why the screen went away.
- First paint shows a centred spinner over the WebView; it is hidden once the challenge page has painted and is not
  re-shown for later in-page navigations.
- Window insets are applied to the sheet only (top margin + bottom padding), never to the scrim.

### 2. Auto-close no longer depends on an unbounded probe

The previous flow required three consecutive `ok` page states **and** a probe that had to succeed, and retried the
probe forever. New flow:

1. A read-only page-state probe (no injected automation, no CAPTCHA interaction) must report a stable, non-empty
   page twice in a row before anything is confirmed.
2. One best-effort native request then confirms the session through YOMI's own HTTP stack (`cf_clearance` reused,
   UA unchanged, no redirect following outside the source).
3. The probe outcome is now three-way:
   - **OK** → close immediately with success;
   - **still challenged** → report `Verification is not confirmed yet. Keep this sheet open for a moment.` and
     re-check (bounded: five confirmations, then stop insisting);
   - **inconclusive** (timeout, DNS, TLS, parser error, redirect to an unregistered host) → trust the WebView and
     close with success, letting the caller retry once.

A network hiccup can therefore no longer leave the reader stranded on the website. After roughly 2.5 minutes the
polling stops and the sheet simply stays interactive with an explicit hint, instead of spinning silently.

### 3. Faster, calmer dismissal

- Confirmation timeout is 5 s connect / 6 s read (single attempt) instead of 8 s / 10 s with retries.
- Cookies are flushed before the sheet closes, so the retried catalogue/details request starts authenticated.
- The activity finishes with `overridePendingTransition(0, 0)` — no slide-in from the right, matching the dialog
  dismiss in the recording.

## Unchanged

- No CAPTCHA solving, no injected script, no TLS relaxation, no proxy, no external session import. The reader still
  completes the website's own challenge inside the WebView.
- Top-level navigation stays confined to the source's registered hosts; outside navigations are blocked with a message.
- SSL errors cancel, file/content access is off, mixed content is never allowed, geolocation and extra windows are off,
  `FLAG_SECURE` is still set, third-party cookies remain disabled.
- One browser challenge per source per process, 30 s cooldown after a cancel, 180 s coordinator deadline.

## Files touched

| File | Change |
|---|---|
| `app/src/main/java/com/kage/reader/VerificationActivity.java` | Rewritten as a bottom sheet; bounded three-way confirmation; auto-return on success |
| `app/src/main/res/values/styles.xml` | Added `YomiVerification` translucent dialog theme |
| `app/src/main/AndroidManifest.xml` | `android:theme="@style/YomiVerification"` on `VerificationActivity` |
| `docs/BROWSER_VERIFICATION.md` | Section 3 updated to describe the sheet and bounded confirmation |
| `docs/BROWSER_VERIFICATION_ACCEPTANCE.md` | Added UI expectations for steps 2–5 |
| `docs/VERIFICATION-SHEET-UX.md` | This note |

## Verification status

- Static review only: the sandbox has no Android SDK, no JDK toolchain for Gradle and no device/emulator, so the
  module was **not** compiled and the sheet was **not** rendered on a device. Nothing here claims a passing build.
- Behavioural claims above describe the code paths, not observed runtime results. The real-device checklist in
  `BROWSER_VERIFICATION_ACCEPTANCE.md` must still be executed with a user-operated challenge.
- To confirm on device: open a challenged source, watch the sheet appear over the catalogue, complete the challenge,
  and check that the sheet closes itself and the catalogue (or manhwa details) loads without pressing Back.

---

# Round 2 — the manhwa page opened but still said "CAPTCHA required"

## What was measured

Two read-only probes against the live site (no challenge solved, no automation):

| URL | Result |
|---|---|
| `https://asurascans.com/browse?page=1` | `200`, `cf-cache-status: HIT` — served from Cloudflare's cache, never challenged |
| `'https://asurascans.com/browse?page=7&order=update`' | `200`, `cf-cache-status: MISS` — still not challenged |
| `https://asurascans.com/comics/eleceed-0d2e6d17` | `403`, `Cf-Mitigated: challenge`, `<title>Just a moment...` |
| `https://www.asurascans.com/comics/...` | `301` → `https://asurascans.com/comics/...` (the challenged host) |

So the catalogue list loads with no session at all, while **every series page is a real challenge**. That is why
the grid looked fine and the manhwa screen failed: the details request is the first request that actually needs
the clearance.

## Why it stayed broken after a successful check

1. `BrowserSessions` kept a permanent `verifiedSources` set. After one successful round, `verify()` returned
   `true` for that source **for the rest of the process**, so a later challenge could never reopen the sheet. The
   caller retried three times, failed, and the screen showed `CAPTCHA required` — with a Retry button that could
   never succeed, because every retry short-circuited again. A one-time success therefore became a permanent
   dead end.
2. The app's own socket and the browser are different clients. Cloudflare can accept the page in the WebView and
   keep answering `403 challenge` to OkHttp/`HttpURLConnection` for the same cookies, because the clearance is
   scored together with the client's TLS/HTTP2 fingerprint, which a plain socket cannot reproduce. The sheet's
   own probe then reported "inconclusive", which was treated as success, so nothing corrected the state.

## What changed

### 1. "Verified" is now a short grace window, never a permanent lock

- `verifiedAt: Map<sourceId, timestamp>` replaces the permanent set. It only suppresses a re-prompt for **12 s**
  (the propagation window used by the existing retry loop).
- New `WebsiteSession.clearanceRejected(url)` (default no-op) is called by both HTTP stacks when a request is
  still challenged after verification. It drops the stamp and the cooldown, so the next reader action can open
  the sheet again instead of failing forever.
- A failed verification cools down for 8 s instead of 30 s, so Retry is responsive; an explicit close still does
  not nag.

### 2. The sheet keeps the page the reader just cleared

When the challenge is passed, the sheet reads `document.documentElement.outerHTML` from the WebView — the page the
reader is looking at — and stores it in `BrowserSessions` (host+path key, 180 s TTL, 3 MB cap, never persisted).

- `WebsiteSession.browserHtml(url)` exposes it; both `HttpClient` (connectors) and the OkHttp interceptor
  (`YomiEngine`) use it **only** after the native request is still challenged following a verification, i.e. when
  the alternative is a dead screen.
- The stored page is rejected if it still looks like a challenge (including a redirect to another path), so a
  half-solved challenge can never be served as content.
- Because the details page carries the chapter list in its own markup, one captured page fixes both the details
  block and the chapter block.
- This is not a challenge bypass: the document was fetched by the same user-operated WebView after the reader
  completed the site's own check. No token is invented, no TLS check is weakened, no proxy is used.

## Files touched in this round

| File | Change |
|---|---|
| `app/src/main/java/com/kage/reader/core/BrowserSessions.java` | `verifiedAt` grace, `clearanceRejected`, page handoff store, 8 s cooldown |
| `source-engine/src/main/java/com/kage/reader/sources/WebsiteSession.java` | `browserHtml(url)` and `clearanceRejected(url)` default methods |
| `source-engine/src/main/java/com/kage/reader/sources/HttpClient.java` | Uses the handed-over page before reporting a challenge |
| `yomi-engine/src/main/kotlin/com/kage/reader/yomi/bridge/YomiEngine.kt` | Same fallback in the OkHttp interceptor |
| `app/src/main/java/com/kage/reader/VerificationActivity.java` | Captures the page HTML on success before dismissing |

## Verification status

Still static: no Android SDK, no Kotlin/Java compiler and no device in this environment, so nothing was built or
run. The two website probes above are the only live evidence. On device, the expected sequence for a series page
is: sheet → complete the check → sheet closes → details description and chapter list appear without pressing
Retry.
