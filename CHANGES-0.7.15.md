# Yomi 0.7.15 — crash-safety fixes

Version code 35. Standard package: `com.yomi.reader`. Preview package: `com.yomi.reader.preview`.

## Reported crash
The supplied search-scroll stack trace points to `ImageLoader.bind`: it called `tag.equals(...)` before rejecting a null cover URL. A successful search can contain titles without cover URLs. Rebinding those results while scrolling therefore crashed the main thread. Binding now uses a non-null tag and null-safe comparison; missing/blank covers clear the image without removing valid manga titles.

## Related paths reviewed and hardened
- **Cover/logo loading:** remove the previous attach listener on each rebind; cancel and remove obsolete queued tasks; cap cover and logo queues at 128 pending tasks each. Queue saturation does not run image work on the UI thread or throw a rejection into the UI. A saturated cover request reports a retryable error; rejected speculative/logo requests can remain blank until rebound.
- **Image memory:** bound cached image reads and compressed decode input (25 MiB); sample tall/high-resolution pages by both width and a memory budget, using overflow-safe, ceiling-rounded dimensions. Retry decode at a smaller resolution after allocation failure. Recovery is best-effort, not a guarantee against all low-memory kills.
- **Reader:** snapshot chapter and page lists; tolerate absent page lists/headers, invalid indices and missing page URLs; serialize access to the page list; prune cancelled UI deliveries. Source/unavailable chapter lists become errors instead of null dereferences.
- **Search/catalogue/details/updates:** filter null response entries, recover from null paginated responses, skip invalid chapters, and guard list-click bounds and detached chapter-selection gestures.
- **Downloads:** reject missing/oversized page data; convert page-fetch allocation/runtime-support failures to download errors; bound cached-page/manifest reads (32 MiB); tolerate failed directory listings. Completed archives are not deleted by these guards.
- **Download service:** mark destroyed instances before shutdown, prevent completion callbacks from restarting them, handle worker rejection and expected foreground/notification permission failures, register/unregister network callbacks conditionally, and release wake locks safely.
- **Shared async work:** return scoped allocation or unavailable-runtime errors to the existing result handler. No global uncaught-exception suppression was added.

## Verified here
- Standard and Preview APK assembly succeeded.
- App checks (including lint and JVM checks), source-engine, database and Yomi-engine checks passed. Lint reported no fatal/error findings.
- New `CrashSafetyTest`: **20 checks passed**, covering null/blank URLs, filtered snapshot headers, tall/overflow/ceil-rounded image sampling, bounded reads, null/immutable page results and reader-session snapshots.
- Added and compiled `ImageSafetyDeviceTest`: 2,000 null-cover rebinds, binding-map bookkeeping, empty reader pages and invalid indices. **Not executed** on Android here.
- Both APKs pass APK signature and ZIP integrity verification, identify as version 0.7.15/code 35, and use the same debug certificate as the corresponding delivered 0.7.14 APKs.
- All files in the delivered 0.7.14 source ZIP are retained. Only the 15 existing files listed in `tests/results/verification-0.7.15.json` changed, plus the new helper, tests and current release/verification notes. Database schema, MainActivity, preferences, resources, parsers and CI workflow files remain unchanged.

## Audit limits
This is a targeted static review and regression/build verification of shared crash-prone paths, not proof that every app screen or every external source is crash-free. No device/emulator UI execution, in-place upgrade, long-scroll stress test, process-restart/service lifecycle test, or live all-source run was performed. Android device tests remain pending. No GitHub push or remote Actions execution is claimed.

## Install without losing data
Install the **standard APK over your existing standard Yomi**, or the **Preview APK over your existing Preview**. Preview is a separate app with separate data; it does not read the standard app's library automatically. Back up valuable data first. **Do not uninstall** to resolve a signature conflict; use the matching build/signing key instead.

After updating, repeat the successful manhwa search and scroll through titles with missing covers. Also check chapter opening, long-page reading, download pause/resume, screen-off downloads and leaving the app during an active download. If another crash occurs, share its new stack trace, the source/search term and the action immediately before it.
