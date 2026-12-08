# YOMI 0.7.4 — Search, folder import and joined reader

## Changes
- Bookmarks: top-right search; hold a bookmark for a centered delete popup.
- Local: top-right search replaces the old plus action. A floating plus opens Add manga folder / Add ZIP or CBZ.
- Folder import: choose the manga folder, not an individual chapter. Image chapter folders and ZIP/CBZ chapters inside it are copied into private normalized archives and grouped under one manga title. Numeric ordering puts chapter 2 before chapter 10. Original folder contents are never moved or deleted. Recursive folder limits: 12 levels, up to 2,000 chapters, up to 512 MiB uncompressed and 32 MiB per page per chapter. Unsupported non-image/non-archive files are ignored.
- Downloads: larger 56dp card actions, wider gaps, wrapping labels. Clear history hides completed/cancelled entries persistently without deleting archives or the offline index. Active, paused and failed entries stay visible; saved books remain in Local.
- Repositories: hide the bundled repository from the user list without disabling its sources; use a floating plus to add external repositories.
- App-wide grouped text buttons share 12dp gaps. Neutral backgrounds remain independent of the icon/text color scheme. Centered download popups, hold-drag selection, no Select range and no toast pills are retained.
- Vertical reader: retain decoded page geometry and same-page artwork on rebinding; compensate the scroll anchor when an unknown page height resolves; only show the viewport loading indicator if no visible artwork is loaded. Prioritize visible images and bound speculative prefetch instead of warming an entire chapter.
- Vertical reader: prepare and append the next chapter to the same list and loading lane near its end. Progress/bookmarks stay chapter-relative; heading and page count switch at the boundary. Previous chapters already appended remain scrollable. Explicit chapter buttons still jump normally. Paged modes retain normal chapter navigation.

## Verification actually performed
- Standard and Preview debug builds completed; Gradle app check completed, including JVM tests and lint.
- Five extracted-production reader-lane scenarios passed with JVM UI/cache doubles: priority/duplicate suppression, failure and retry, recycled views, appended chapter with retained geometry, cancellation.
- Seventeen production geometry/joined-coordinate/natural-order checks passed.
- Thirteen prior design structural checks and nineteen new structural checks passed.
- Android instrumentation APK compiled, including a new isolated clear-history/archive persistence fixture.
- Both delivered APK ZIPs verified; package identifiers and 0.7.4/version-code 24 checked; each APK signer matches its corresponding delivered 0.7.3 APK.

## Verification limits
No Android device or emulator was connected. Instrumentation tests, screenshots, actual SAF folder-provider imports, long scrolling/fling behavior, live-source adjacent chapters, popup placement and phone installation were NOT executed here. The checks above are not substitutes for phone acceptance. Unknown image heights can still require one adjustment on first decode, with anchor compensation; network latency can delay a chapter if its prefetch has not finished.

## Install and phone acceptance
Install the standard APK over Yomi 0.7.3 to keep existing app data. Preview installs beside Yomi and has a separate database/settings; it does not automatically copy the main app's books. If Android rejects the standard update, keep the existing app installed and use Preview; do not uninstall the main app just to test.

1. Search bookmarks and Local titles, then hold a bookmark and confirm only that bookmark is removed.
2. Use Local +, select a manga folder with chapter 1/2/10 folders or ZIP/CBZ files; confirm one title with naturally ordered chapters and intact originals.
3. Clear completed download history; reopen the app and confirm the history stays clear while Local books still open.
4. Check button gaps and Downloads actions at your phone's font scale.
5. Scroll and reverse-scroll a tall chapter; check spinner behavior and position stability. Continue across two or more chapters and verify headings, bookmarks and saved resume positions.
6. Verify user-added repositories remain listed while the bundled sources still work.
