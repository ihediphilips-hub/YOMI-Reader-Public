# Reader controls and bottom-sheet correction — YOMI Reader 0.7.0 / 20

## Screenshot requests implemented
1. Removed the skip-style >| marker from unread chapter rows. Meaningful Read/check and Last read/play indicators remain, with the existing chapter click/long-press actions preserved.
2. Chapter sort icon animates a 180-degree flip on each order toggle, reverses on the next tap, cancels any in-progress animation responsively, and announces the real order state for accessibility. Source order and reverse source order remain unchanged; no invented ascending/descending assumption.
3. Previous/next icons are now plain chevrons without vertical bars, including the same icons reused on other screens. Reader's light pill has a 1dp black border; dark mode uses a contrasting grey border so it remains visible there too.
4. Reader menu uses a full-window transparent host with its rounded surface bottom-anchored. Geometry is applied after the dialog opens; floating window margins are removed. The surface extends behind the navigation area while content receives the actual bottom inset once. Overflow scrolls in landscape/large-text configurations, and outside tap / Back dismissal remain supported.
5. Reading-mode segments have inset rounded selections, a visible selected border, equal segment heights with wrapped labels, and accessible selected-state labels. The shared chip styling, chapter Unread chip, Appearance choice popups, and catalogue filter bottom sheet receive the corresponding related fixes.

## Verification actually run
- Full Gradle check, debug assembly, release assembly: BUILD SUCCESSFUL.
- Source regression: 4412 assertions passed, 2178 files byte-identical to the preceding Smooth Startup source baseline. Existing reading, progress, bookmarks, chapter loading, mode persistence and catalogue selection callbacks were also compared directly.
- Existing chapter archive, scheduler, layout, palette, startup timing, source metadata and parser checks passed. Portable and recorded-fixture checks are not device tests.
- Lint: 0 errors / 0 fatal issues / 88 warnings.
- APK ZIP integrity and packaged DEX method/label checks passed; v1 and v2 APK signatures verify.
- APK package com.yomi.reader, minSdk 23, targetSdk 35, versionName 0.7.0, versionCode 20.
- APK SHA-256: a8dbe7fa41977ae13a07032bfc775082f409171471a0dbc28b0a5a7eb7b5f91e
- Certificate SHA-256: 01d7a770714eea1a67416f895a8a7119f6ca5a61a4dbc7038550542b83c9a147; matches the preceding Smooth Startup APK.

## Installation and remaining verification
The delivered APK is a signed debug APK. The release build also succeeded, but the unsigned release artifact is not an installable deliverable and is excluded.
Try installing over the preceding Smooth Startup APK: same package, version and signing certificate. Older APKs may have other signing keys; back up/export library and settings before considering uninstall, since uninstall can delete private app data. No private signing key or machine-specific local.properties is included.
No emulator or phone is available here. Final screenshots, device-specific bottom insets, gesture/three-button navigation, rotation, large fonts and animation appearance are not visually verified. Source/layout wiring and actual builds are verified; no mock preview is claimed as device evidence.

## Suggested phone checks
- Open chapter list; unread rows should have no skip marker. Tap sort repeatedly and observe order and the icon flip.
- Open a white page in Light mode; check the black pill outline and plain chevrons. Confirm both buttons still change chapters.
- Open reader menu; its surface should reach the bottom while controls stay above the gesture/three-button area. Choose each mode and verify persistence.
- Check menu scrolling in landscape / large text, catalogue filter sheet, and Appearance choice selected rows.
- Confirm the earlier cold-start animation, CBZ/legacy ZIP reading and download functions still work normally.
