# YOMI 0.7.8 — Browse position and visible website verification

## Requested fixes
- Browse overflow menu: compact 198dp text dropdown, flush with the right edge of the visible app window, directly beneath the three-dot button. Previous menu ended at the inset search button and was wider. Position is derived from the same window/anchor geometry in either theme. All seven menu actions remain. Background/text retain the app's neutral light/dark theme, not the reference's fixed black color. Other existing dialogs unchanged.
- Verification routing: a recent clearance for one page no longer silently declares a different challenged page verified. Only a valid captured document for the exact URL can skip the browser. Simultaneous requests for different pages on the same source now wait separately rather than borrowing one another's verification result.
- Title/details screen: CAPTCHA and access-restricted chapter errors offer Verify, plus a tappable notice, rather than just Details unavailable: CAPTCHA required. Verify opens the source-owned title URL and reloads details and chapters after a successful manual check.
- Visible browser: remove the first-load spinner cover when content commits, loading progresses, or an error occurs; an eight-second fallback prevents an indefinitely hidden challenge. Add Reload to the live status line for stalled loads.
- Screenshots/recordings: the verification activity clears FLAG_SECURE so Android's normal screenshot and screen-recording controls are allowed while the check is open. Yomi does not itself record or export browser session data. Avoid sharing shots containing personal information. Device/work-profile restrictions may still prohibit screen capture.

## Security boundaries
Website verification remains manual. No CAPTCHA solving, bypass, forged browser identity, cookie export or unsafe certificate acceptance was introduced. Same-origin navigation constraints, disabled file/content access and permission denial remain.

## Verification
- Standard + side-by-side Preview APKs built as 0.7.8 / version code 28.
- App check, parser engine check, APK ZIP/package/version/compiled-content checks and APK signing verification passed.
- 16 new structural checks plus 13 previous 0.7.7 and 18 previous 0.7.6 structural checks passed.
- Lint has zero errors. Existing Android instrumentation compiled but was not run.
- Standard and Preview signing certificates match their delivered 0.7.7 counterparts; no database schema, app ID or data reset was changed.
- Full source-engine JUnit check could not run offline because JUnit 4.13.2 was not cached. The app's existing geometry/date/archive self-tests and parser engine fixtures passed.

## Remaining device acceptance checks
No connected phone/emulator or live website verification run was available. This is a code/build-verified fix, not a claim that Asura's current Cloudflare check passed on a device.
1. Open Browse menu in both themes: it should end at the screen's right edge below the dots.
2. Open the affected Asura title; complete the website's actual check. If it does not open automatically, tap Verify on the title notice/chapter state.
3. Take a screenshot with the phone's usual screenshot controls while the challenge is visible. Use Reload if the website stalls.
4. Confirm title details and chapters reload after verification and the reader slider/release dates remain intact.
5. Install standard APK over 0.7.7. Preview is a separate app and upgrades prior Preview installations. Do not uninstall the main app if Android rejects an update.
