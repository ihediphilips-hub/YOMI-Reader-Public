# Yomi 0.7.3 — Popup and component-style correction

## Design direction
The selected colour scheme is for iconography and text, not component backgrounds. Containers, buttons, selection surfaces, controls and progress tracks use their own neutral app palette. Light/Dark/System and optional pure-black mode still apply. The colour picker now previews icons and text on neutral cards rather than coloured container previews.

## Changes
- Save manga, chapter selection, download folder, download settings and download action menus are centred popups, width-capped with scrollable overflow. They have no bottom-sheet handle. Popup entry/exit uses a brief fade and gentle scale.
- Existing bottom-anchored sheet routes are kept separate. Reader menus and Details' expandable chapter pane are not converted into centred popups. The Downloads full chapter-list sheet retains its separate sheet route.
- Shared app buttons have neutral backgrounds and 10dp rounded rectangular corners rather than pill shapes. Labels and padding are slightly smaller. A 48dp hit area remains, with the visible face inset vertically.
- Custom read buttons, option buttons and platform alert buttons were also updated; progress bars, checkbox/radio indicators, toggle tracks, outlines and ripples no longer use the selected accent for their surfaces.
- Downloads cards have neutral outlined containers, compact spacing, capitalised status labels, neutral progress and completion dots, and a visible per-card actions menu. Completion dots remain filled with a soft halo; pending dots stay outlined.
- Removed Select range. Tap chapter checkboxes individually, or hold a starting chapter and drag to select a contiguous span. Dragging near the list edges autoscrolls. Previously selected chapters outside the drag span are preserved. Moving back shrinks the current drag span.
- Removed all app calls to Android toast notifications. Boundary messages, queue confirmation pills and other routine floating notifications are quiet. Important failures use centred dialogs where an Activity is available; download-operation failures are shown inline on Downloads. The obsolete Chapter change message setting is removed.
- Opening animation fades away over 520ms, then the already-built app shell fades in over 260ms. It still waits for startup readiness and a drawn shell.
- Existing 0.7.2 navigation, offline resume, archive handling, asynchronous queue snapshots, pause/resume/retry/cancel/delete and download order are retained.

## Automated verification
- Standard and Preview debug APK builds passed, version 0.7.3 / 23.
- Android instrumentation test APK compiled. Instrumentation was not run.
- Android lint passed with zero errors; warning count is recorded in delivery-verification-0.7.3.json.
- 10 JVM drag-selection state checks passed: anchor, contiguous span, shrinking, reverse selection, additive selections, bounds, ended gesture and empty list.
- 9 boundary-gesture and 4 legacy-order checks passed.
- Existing ordered reader-image loading checks passed: sequential fetch, duplicate suppression, retry, recycled-view safety and cancellation.
- 13 source-level structural checks passed for centred popup routing, separate sheets, neutral controls, removed range/toast mechanisms, sequential fade and inline queue errors.
- Existing archive, manga scheduler, layout, palette and startup timing checks ran through preBuild successfully.
- Final APK package/version, signature compatibility, required packaged classes/labels and ZIP integrity are verified at packaging.

## Verification limits
No Android device/emulator session, runtime screenshots or visual comparison was available. JVM checks test selection state, not Android touch dispatch or autoscroll. Centring, large-text layout, hold/drag behaviour, fade smoothness and runtime responsiveness need acceptance testing on a phone. This report does not claim those passed.

## Installation
The new standard and Preview APKs use the same certificate as their corresponding delivered 0.7.2 APKs. They can update those corresponding packages. The standard APK still cannot update an app signed with the unavailable original key. If installation is rejected, do not uninstall your existing app to force it: use Preview alongside it or rebuild with the original key.

Preview has separate private data and does not automatically copy the standard app's library/download index. No key, SDK configuration or build cache is in the source ZIP.

## Phone acceptance checklist
1. Change Rose/Forest/Ocean colour schemes: containers and button fills should stay neutral; relevant icons/text should change.
2. Open Save manga, Download settings, Download folder and Select chapters: each should appear in the centre without a sheet handle.
3. Check that actual reader/Details sheet controls still use their separate layout.
4. Tap a checkbox manually. Then hold a chapter and drag down across several rows; check contiguous selection and edge scrolling. Drag back to shrink the selection.
5. Confirm Select range is absent and reader boundary actions produce no toast pills.
6. Check Downloads dots, card menu, pause/resume/retry, cancellation and selected deletion.
7. Relaunch and check the animation fades away before the page fades in; verify large-text and landscape layouts too.
