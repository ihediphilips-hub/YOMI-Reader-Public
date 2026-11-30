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
