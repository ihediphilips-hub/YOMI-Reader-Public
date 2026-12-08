# Yomi 0.7.13 — consistent search headers, centred empty states and check completion feedback

## Requested fixes
- The Local, Bookmarks and Settings search pages now use the Source search header exactly: a flat edge-to-edge field with the back action, no rounded search box or inner container, a trailing circular clear action, and a 1 dp divider under the bar.
- Empty search states are centred in the full content area rather than inside a top-aligned, wrap-content scroll child. This covers Select Source, Repositories, Settings search, Local/Bookmarks search and the global search. The content is hidden while the state is shown, so the empty-state block is centred in the available body area.
- The empty-state Verify action is now left-aligned accent text with a ripple only — no permanent box, outline or fill. Retry is the same unboxed accent text, centred directly below the chibi. The redundant Details action is removed from both empty and error states.
- When a visible website-check finishes without success, the page keeps its normal recovery state and shows a short 2.4-second centred failure popup. Stale or cancelled verifications return without a popup or state change.
- The reader menu no longer adds a decorative 20 dp strip under its last item. Only the real system-navigation inset remains, so controls stay clear of the gesture bar without a double gap.
- The saved-list picker now uses the existing circular multi-select drawable for every list and the Read later option, with the same 60 dp minimum row height, two-line label and 16 dp label gap as the other circular checkboxes.
- Version 0.7.13, versionCode 33. Normal package: com.yomi.reader. Preview package: com.yomi.reader.preview.

## Verification
- Android debug build, source/engine/parser/processor checks, app checks, lint, JVM tests and Android instrumentation-test compilation succeeded.
- Added source-level preservation checks (4,549 assertions) covering the changed screens, untouched working behaviour and the new state-action contract. Added device fixture `StateActionsDeviceTest` for state actions and search headers; it requires a connected device and was not executed here.
- APK package/version, APK/ZIP integrity and signer certificates are verified after packaging. The APKs use the same debug certificate as the 0.7.12 files delivered in this conversation.
- No device or emulator visual review was available, so phone rendering and interaction (including the 2.4-second popup timing) still need a hands-on check.

## Installation and phone checks
- Install the standard APK over the 0.7.12 standard APK delivered in this conversation, or update the Preview APK over that Preview build. Preserve data by not uninstalling the existing app.
- Check Local, Bookmarks and Settings search: the bar should match Source search, the clear action should appear only with text, and empty results should sit in the middle of the page.
- Check Select Source, Repositories and a failed website verification: chibi centred, Verify left-aligned in accent, Retry centred below it, no Details action, and a brief failure popup after the check ends.
- Open the reader menu in both gesture and three-button navigation: the last item should not sit behind the navigation bar or leave an extra decorative strip.
- Open a saved-list picker on a title: all list rows and Read later should show a circular checkbox.

## Build
Use Java 17, Android SDK 35 and the included Gradle wrapper:

    ./gradlew --no-daemon :source-engine:check :yomi-engine:check :yomi-parsers:check :yomi-parser-processor:check :app:assembleDebug :app:assembleDebugAndroidTest :app:check

For a separate Preview install, set YOMI_SIDE_BY_SIDE=1 when assembling. No signing keys are included in the source archive.
