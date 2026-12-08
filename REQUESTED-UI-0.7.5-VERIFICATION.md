# YOMI 0.7.5 — Requested UI corrections

## Changes matching the supplied screenshots
1. Chapter selectors in the Save manga chapter list are circular outlines with a check mark when selected. They remain independent multi-select checkboxes: tapping and hold-drag still work, and they are not exclusive radio buttons. The chapter-deletion selector uses the same circle. Ordinary four-corner action buttons stay unchanged.
2. Local's empty state keeps its illustration and “Save something first” heading, but removes the sentence “Save something from an online catalog or import it from a file.” and the redundant “Add folder or file” button. The floating plus still provides folder and ZIP/CBZ importing.
3. Bookmarks and Local search icons now push separate full-page search screens. There are no hidden/inline search fields in the parent pages. The dedicated pages use a back action, search icon, search hint, clear action and focused keyboard at the top, matching the search-first layout in the supplied MangaGeko screenshot. Matching covers appear while typing. Local opens saved books offline; bookmarks open the exact stored chapter/page and support title, chapter-name and page-number searches. Back restores the original page. No remote catalogue request is needed to filter these saved collections.
4. Browse's three-dot action no longer uses Android's default PopupMenu. It opens the app's centered, neutral themed popup with matching icon rows, rounded corners and spacing. All seven existing actions are retained: Migrate, Repositories, Browse Settings, Refresh plugins, Bookmarks, Downloads and Random. The popup scrolls if the screen/font scale requires it.

The 0.7.4 changes to folder imports, history clearing, reader geometry, joined vertical chapters, repository filtering and button gaps are retained. Colors continue to affect icons/text while containers and button surfaces retain their native neutral style. No app database reset, source removal or signer change was introduced.

## Verification performed
- Standard APK, side-by-side Preview APK, and Android instrumentation APK compiled successfully.
- Gradle app check completed, including JVM/unit checks and lint (zero lint errors).
- Ten production saved-search query cases passed: title/case/whitespace filtering, chapter names, one-based page numbers, missing fields and Unicode titles.
- Seventeen prior reader geometry/joined-coordinate/numeric-order cases, five production reader-lane JVM scenarios and thirteen prior design structural checks passed.
- Fifteen new requested-UI structural checks passed.
- Both APK archives passed ZIP integrity, package/version and required compiled-class/text checks; removed Local text is absent from both APKs.
- Standard signer matches delivered standard 0.7.4; Preview signer matches delivered Preview 0.7.4.
- New Android UI acceptance fixture is included and compiled for circular checkbox drawing, parent-page search-field absence, search navigation and Local empty-state copy.

## Verification limits
No connected phone/emulator was available. The screenshots were used as references, but the newly built app was not screenshot-rendered or run on a phone. Android UI acceptance tests were compiled, not executed. Actual selector appearance, popup placement, keyboard behavior, search opening/back restoration and large-font layout still need phone verification. Do not interpret structural/JVM checks as proof of device rendering.

## Installation
Install the standard APK over Yomi 0.7.4 to preserve its app data. Preview installs beside Yomi with separate data/settings. If Android rejects an update, keep the existing main app installed and try Preview; do not uninstall it just to test.

## Quick phone checks
- Open Save manga, confirm circles rather than squares, select several chapters, then hold/drag.
- Open empty Local: confirm the illustration + heading without the extra sentence/button; check that the floating plus still imports.
- Tap Bookmarks/Local search: confirm a new page with the keyboard, type a saved title, clear and go Back. Confirm bookmark results open the saved page.
- Open Browse's three-dot menu: confirm the neutral styled popup and all seven working routes.
