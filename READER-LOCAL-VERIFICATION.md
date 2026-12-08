# Yomi 0.7.1 — Ordered reader and Local storage

## Implemented
- Reader image fetching uses one chapter-specific, cancellable lane in ascending page order: page 1, 2, 3 through the final page. Earlier pages are delivered as soon as they are ready; the reader does not wait for the whole chapter.
- The chapter URL list is still obtained from the source first. This change sequences image fetching; it cannot change a source website's chapter-list response time.
- Replaced repeated “Loading page N…” messages with one viewport loading spinner. Loaded pages remain readable while later pages fetch. Failed pages retain a tap-to-retry message.
- Reader fetches no longer compete with Library cover tasks in the same executor. Existing bounded memory/disk caches are reused. Chapter changes cancel the old lane, and recycled rows reject stale deliveries.
- Library search retains its search action. A separate accessible download icon on the right opens Local storage.
- Local storage uses the same cover sizing, grid-column preference, spacing and title arrangement as Library. Completed downloads are grouped by source/title, including saved titles not favourited in Library. Choose a cover, then a saved chapter to read.
- Newest, Oldest and Title A–Z sorting; updates when the download index changes.
- Local storage empty state reuses the existing ChibiView/ChibiMotion animation and the reference wording: “Save something first”, helper text and Import. Header stays separate; empty content can scroll on small screens.
- ZIP/CBZ import accepts supported raster image chapters, normalizes numeric page order, creates a persistent first-page cover, and stores the chapter privately. Archive paths, duplicates, invalid images, entry count and decompressed byte limits are checked. RAR/CBR, PDF and multi-book folder imports are not supported.
- Local reader entry is offline-only: it will not silently request missing chapter pages from a source.
- Previous reader controls, bottom sheet, startup animation and source catalogue code have been retained.

## Verification actually performed
- Standard debug APK assembly: BUILD SUCCESSFUL.
- Android instrumentation test APK assembly: BUILD SUCCESSFUL (compiled, not executed).
- Side-by-side preview APK assembly: BUILD SUCCESSFUL.
- Android lint: zero Error/Fatal findings; existing warnings remain.
- Actual ReaderPages code tested on the JVM with lightweight UI/cache doubles: ascending first-to-last order, duplicate suppression, error continuation, explicit retry, recycled-view rejection and chapter cancellation all passed. These are scheduler tests, not Android rendering tests.
- APK ZIP integrity, required new classes/methods/labels in packaged DEX, package/version metadata, and v1/v2 signatures verified on both delivered APKs.
- New Android fixtures are included for the Library icon, Local header/sort, CBZ normalization/offline pages and unsafe archive rejection. They require a real Android device to execute.
- No device/emulator was used. Final screen appearance, scroll-height changes, real website speed, airplane-mode reading and Android file-picker behaviour remain to be confirmed on a phone. No measured speed-up is claimed.

## Important installation information
The uploaded source does not include the original signing key. These APKs use a newly generated debug signing certificate and do NOT match the previous certificate recorded in the uploaded source's reader-controls verification document.

1. **YOMI_Preview_0.7.1_Safe_Test.apk** — recommended for testing. Installs as **Yomi Preview**, package `com.yomi.reader.preview`, beside the existing app. It does not replace or delete the existing app. It has a separate Library/download index; add/download a test chapter or import a CBZ to test Local storage.
2. **YOMI_Reader_0.7.1_Reader_Local.apk** — original package `com.yomi.reader`, version 0.7.1 / 21. A phone with the preceding original-signer app installed will reject this as an update. Do not uninstall the existing app to force installation. An in-place update preserving private data must be built with the original signing key in the existing trusted build environment.
3. Source ZIP defaults to the original package and keeps its existing environment-based signing support. Setting `YOMI_SIDE_BY_SIDE=1` produces the preview package. No private key, machine-local SDK configuration, dependency cache or compiled build folder is included.

## Phone acceptance checks
- Open a chapter at its beginning: pages should arrive in order without repeated loading labels. Read while the next page fetches; test a retry on a failed page.
- Jump with the page slider, change chapter while loading, switch vertical/LTR/RTL mode, and close/reopen the reader. Confirm controls and progress still behave correctly.
- Library → download icon: verify Local storage grid, sort, title grouping and saved-chapter selection.
- After saving a chapter, enable airplane mode and read it from Local storage. Non-downloaded chapters must not appear in that chapter picker.
- With an empty preview collection, verify the existing animated chibi, wording and Import button. Import a CBZ containing page1/page2/page10 and confirm natural ordering.
- Check small screens, landscape reader, dark/light theme and large font settings. Visual/device acceptance is still pending.
