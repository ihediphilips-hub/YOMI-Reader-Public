# YOMI 0.7.9 — Verification completion and bottom edge

## User-reported failures
The website challenge restarted; Reload reached the website but verification stayed open; the bottom of the verification sheet left a separate strip above the screen edge.

## Changes
- Rebuilt polling as a watchdog-driven loop. Polling is scheduled before a page-state evaluation, so a callback lost during WebView navigation cannot stall the return forever. A navigation invalidates stale page-state results; pauses also reset pending checks. Polling no longer stops after a fixed attempt counter.
- Completion uses the actual website document that the WebView received, not repeated requests through a different native HTTP connection. Those probes could keep encountering a challenge even after the browser displayed the real website.
- The actual loaded document is captured and checked before declaring success. A valid, stable, non-challenge page on a registered source host triggers automatic return; the exact captured page is reused when available. A clearance cookie alone never proves success. No auto-reload, CAPTCHA solving or challenge interaction was added. Reload remains a manual recovery button, not a required completion step.
- Capture itself has a watchdog and generation guard; a lost or stale capture callback retries safely instead of hanging or completing an old navigation.
- Challenge WebView now permits third-party cookies needed by embedded widgets. This can also permit third-party cookies used by the website's other embedded content. Cookies stay in Android's private WebView cookie store and are not logged/exported. This is a compatibility change, not a proven diagnosis of Cloudflare's live behavior.
- Verification window extends beneath the navigation/gesture bar on old and new Android versions. Insets are applied once at the root. Footer background extends through the bottom inset while Reload/status controls remain above the system navigation area, eliminating the separate exposed strip.
- Screenshots remain enabled; invalid TLS certificates are rejected, file/content access stays disabled, and top-level navigation stays limited to registered source hosts.
- Session worker wait increased to five minutes for manual verification. No database migration, identity change or data reset.

## Verification
- Standard + Preview APKs built at version 0.7.9 / code 29.
- App check, parser-engine check, instrumentation compilation and lint passed (0 errors).
- 19 new structural checks, 12 executing-production-JavaScript DOM fixtures and 47 prior structural checks passed. Fixtures include blank/loading pages, visible challenges, hidden stale nodes, real website after manual reload and real content with incomplete subresource loads.
- APK signatures match delivered 0.7.8 counterparts; APK package/version/ZIP/compiled-content verification passed.
- Existing geometry/date/archive/scheduler self-tests ran as part of app check.

## Limits and phone acceptance
No connected phone/emulator was available. Instrumentation was compiled but not executed. No live Cloudflare pass or rendered mobile-layout pass is claimed. Local fixtures cannot prove whether a website will accept Android WebView or prevent challenge loops itself.
1. Open the affected ToonGod title, complete its manual check and wait for automatic return to Yomi without pressing Reload.
2. If you do press Reload, reaching the real website should still cause automatic return.
3. Check bottom-edge continuity in light/dark mode and gesture/three-button navigation.
4. Confirm the title/chapters load after return and screenshot capture remains available.
Install over 0.7.8 to retain data; Preview stays side-by-side. Do not uninstall the main app if Android refuses an update.
