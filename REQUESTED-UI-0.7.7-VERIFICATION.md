# YOMI 0.7.7 — Reader page slider, release dates, Browse dropdown

## Fixes
1. The reader slider now uses the active chapter's local page range, matching the counter and floating page badge. Previously the counter used the current chapter while the slider used every page in the joined stream, including prefetched chapters. Drag preview, touch release and keyboard/accessibility seeking now translate chapter-local positions to the correct underlying page. Joined chapter scrolling and prefetch remain unchanged.
2. MangaGeko's legacy connector now reads the real release time from each chapter row rather than constructing every chapter with a zero date. Source dates such as Nov. 27, 2026, 8:37 a.m. and Sept. 24, 2026 are parsed correctly. ISO dates, epoch seconds/milliseconds and common date-only formats also work. The chapter list displays each supplied date beneath its name; missing source dates are labelled Date unavailable, never replaced with today's date or an invented release time.
3. Browse's three-dot menu is once again a compact text-only dropdown anchored to the top-right button, matching the dark reference's form instead of the large centred icon-card menu. All seven labels and routes remain in the same order. The popup surface and text use the app's live neutral theme in both light and dark mode; there is no hardcoded black surface. Other download/dialog popups remain centred as before.

## Verification
- Standard and side-by-side Preview APKs built; Gradle app check, instrumentation compilation and lint passed with zero errors.
- 19 reader geometry cases, 51 release-date parsing/recorded MangaGeko chapter cases, 10 saved-search cases, 13 requested structural checks and 13 prior design checks passed.
- Both APKs pass package/version, ZIP integrity and required compiled-content checks. Both signing certificates match delivered 0.7.6.

## Device limits
The screenshots and recording were inspected as references. No connected phone/emulator was available, so the new slider, date display and themed dropdown were not visually rendered or run on a device. Instrumentation tests were compiled, not executed. Fixture checks do not prove a production site remains unchanged.

## Quick phone checks
- Read with joined vertical chapters and prefetch: compare slider/counter, drag within the current chapter, cross a chapter boundary and repeat.
- Refresh a MangaGeko title's chapters to fetch release dates; confirm missing dates are honestly labelled.
- Open Browse's three-dot menu in light mode and dark mode; check its seven routes and outside-tap dismissal.
- Install the main APK over 0.7.6; Preview remains separate. Do not uninstall your main app if Android refuses an update.
