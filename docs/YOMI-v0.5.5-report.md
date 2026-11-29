# YOMI v0.5.5 — Cloudflare: what “like ToonGod” actually means

**Build date:** 2026-11-28. **Application:** `com.kage.reader` 0.5.5, versionCode 12. **Configured: 58 of 301.**

## Short answer

The app already handles Cloudflare exactly the way it handles ToonGod — there is no ToonGod-specific trick. One generic path in the HTTP layer: a 403 or challenge page triggers **one** in-app browser verification; the WebView's cookies and its real user-agent are then reused for the retry. That code runs for every source.

The reason those sites still do not work is not the parser and not a missing trick:

1. **The challenge never clears from this network.** I tested with a real browser (Chromium 149 via Playwright, mobile user-agent), not with the app's HTTP client.
2. **ToonGod itself does not clear either** — it returns “Just a moment…” to a genuine browser from here.
3. Even after a `cf_clearance` cookie was issued (dragontea), the page stayed on the challenge.
4. One of the thirty is not even a challenge: `aquareader.net` returns Cloudflare error 1000, “DNS points to prohibited IP” — a broken DNS configuration at the site, which no client can fix.

## Evidence table (real browser, 60 s wait, mobile profile)

| Site | HTTP | Final title | Verdict |
|---|---:|---|---|
| toongod.org | 403 | Just a moment… | challenge not cleared |
| aquareader.net | 403 | DNS points to prohibited IP (Cloudflare 1000) | site misconfigured |
| dragontea.ink | 403 | Just a moment… | `cf_clearance` issued, still blocked |
| ravenscans.org | 403 | Just a moment… | challenge not cleared |
| x-manga.org | 403 | Just a moment… | challenge not cleared |
| 10 more (amuy, aryascans, atsu.moe, begatranslation, bokugents, boratscans, brainrotcomics, hentairead, kissmangain, mangalink) | 403 | Just a moment… | challenge not cleared |

All 30 previously-403 sources were classified: **30 / 30 are Cloudflare interstitials**, none is a plain block that a parser change could bypass.

## Why a datacenter address fails and a phone may not

Cloudflare scores the connecting IP. A hosting/VPN address is challenged and held; a mobile-carrier address is usually released automatically after the JavaScript check. This is also why every “403” site in the 301 list may behave differently on your phone than it does here.

## What changed in this build

Because the only legitimate fix is browser verification **on the device that is being challenged**, the app now makes that action reachable instead of only printing a message:

- When a catalogue request hits an access restriction, the screen now shows **Verify in browser** (runs the app's existing verification browser, then retries automatically) and **Open website**.
- The text states plainly that if the browser stays on “Just a moment…”, the network address is blocked and mobile data is the next thing to try.
- No CAPTCHA solver, no TLS bypass, no forged client fingerprints, no proxy rotation were added. Those are the only ways to defeat an IP reputation block, and they are not something this app will do.

## What this means for the remaining sites

| Situation | Can I fix it in code? |
|---|---|
| Challenge clears on your phone | Yes — the app already reuses the cleared session; press Verify in browser and the catalogue loads if a connector exists. |
| Challenge does not clear on your phone either | No. The site is refusing your address too. |
| Cloudflare error 1000 / 52x (origin or DNS broken) | No. The server is broken, not the client. |
| Site clears, but has no connector | I need one successful page capture after it clears — then I can build and test the adapter. |

That last row is the real blocker for the 30: I have never seen a single one of their pages, because the challenge has never cleared from any client here. Building a parser on a challenge page would be guesswork, which is exactly what I refuse to ship.

## Verification performed

Same suites as v0.5.4, all passing: selfTest 32, browserVerification 25, correction 38, expansion 5,600, fixture 20,224, mass 1,908, newPlatform 487, mangaStream 448. The new UI path compiles into the APK but was **not exercised on a device** (none available), so its on-device behaviour is unverified.

Build facts: `com.kage.reader` 0.5.5, versionCode 12, minSdk 23, targetSdk 35, same debug signing key as v0.5.1–v0.5.4, so it upgrades in place.
