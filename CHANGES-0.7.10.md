# Yomi 0.7.10 — verification launch and grouped bookmarks

## Changes
- Rebind the visible MainActivity to browser sessions after asynchronous startup. This addresses the missed activity-resume callback when sessions are created after the initial screen resumes.
- Explicit visible-host registration when opening a catalogue or requesting a title check.
- Automatically request the normal website verification view when a catalogue/title reports a challenge; one automatic recovery per screen instance to avoid repeated reopen loops. Manual retry remains available.
- Bookmarks now uses History-style cover rows and date headers, one cover per saved title.
- Tap a cover for a centred scrollable popup of that title's bookmarked chapters/pages, newest first; tap a row to open the exact saved page. The popup dismisses before opening the reader.
- Long-press a popup row to delete only that bookmark, with confirmation.
- Bookmark search also groups by title and opens the same popup. Search by title, saved chapter name, or page number remains supported.
- No database migration, cookie export, CAPTCHA solving, or security bypass. Website verification remains the website's own check.

## Verification
- Offline Android compilation, existing check/regression suite, lint, and Android test-source compilation.
- Shared production bookmark grouping self-test covers source/title isolation, multiple saved pages per chapter, newest ordering, exact route payload, empty data, and deletion ordering.
- Both APK identities/signatures checked against 0.7.9.
- No attached device/emulator in this environment: UI rendering, actual activity launch, live Cloudflare completion and return-to-title require phone testing. These builds are not claimed to be live-verified.

## Install and phone checks
Install the standard APK over Yomi to retain its data. Preview installs separately and has its own data; do not uninstall Yomi if an update is rejected.
1. Fully close and reopen Yomi. Open Asura Scans / Shenwu Tianzun. A required website check should open without tapping Verify; complete any website interaction normally.
2. Check that successful verification returns to the requested title and loads its chapters. Cancellation must leave a manual retry, not reopen endlessly.
3. Save pages in two chapters of one title and one chapter of another. Confirm one cover per title; popup rows must never include the other title. Tap each row and confirm chapter/page.
4. Search Bookmarks by chapter/page and confirm one matching title cover and the same title-only popup.
