# 0.7.21 verification

Passed:
- Standard and Preview APK builds; package IDs com.yomi.reader / com.yomi.reader.preview; version 0.7.21 / code 41; minSdk 26.
- Both APK signatures verified and compared against the delivered 0.7.20 variants: identical SHA-256 certificate digest 9b238344104f765153ff207b2255fb8477d51f85992493243eb54645be58035e.
- Final APK DEX checks confirm the new provider-selection, Update lookup, confirmation-host and exact-setting-highlight paths are present, alongside the 0.7.20 connection runner.
- 10 source-engine unit tests, zero failures, including 5 replacement regressions covering the official captured Vortex entry, same website despite name spacing, installed-plugin preference over a heavily used built-in, historical domain aliases, language/path/port separation and restoration.
- Extension-runtime debug and release suites: 19 tests each, zero failures.
- App unit suite: 4 tests, zero failures, 3 skipped because the external APK fixture is absent. App lint: zero errors.
- app:check, source-engine:check, database:check and yomi-engine:check passed, including 14,103 captured-index checks and recorded engine workflows.
- Device tests compiled for both variants: Update versus Install on actual Plugin details, Theme row highlighting and app-themed progress/notice views. These tests were NOT executed.

Limitations:
No connected Android device/emulator was available. Screen appearance, highlight scrolling under a real keyboard, toast placement and real plugin installation have not been visually/on-device verified. Builds and structural tests do not establish screenshot equivalence.

Device acceptance:
1. Back up first. Install Standard over Standard, or Preview over Preview 0.7.20. Never uninstall or clear data.
2. For a built-in source with no plugin installed, Browse → Plugins should say Update; Plugin details should also say Update. Complete the trusted install; one plugin provider should remain in both source lists, with an “updated” confirmation.
3. If Vortex is already installed as a duplicate, inspect Settings → Sources catalog and Browse → Sources: only the installed Vortex provider should appear. Check existing library/history/progress entries.
4. Add a repository; its checking popup should use the app's rounded surface, text and accent spinner.
5. Favourite/unfavourite, copy a repository address, delete a bookmark/history entry, queue/cancel/delete downloads. Confirm messages occur after successful completion. Open the reader: no confirmation pills should appear there, including bookmarking.
6. Search Theme in Settings and tap the exact result: Theme must be visible and temporarily highlighted. Tap it and verify the choice popup still works.
