# Yomi 0.7.12 — colour-matched toggles and text-only popup actions

## Requested fixes
- Every switch created through the shared switch component now uses the current colour scheme's accent for its enabled track and the corresponding contrasting on-accent colour for its thumb. Rose, Ocean, Forest, Violet, Amber and supported Dynamic colours are respected; off switches remain neutral. Existing preference storage, click callbacks, animation and disabled states are preserved.
- Standard dialog actions (Cancel, OK, Yes, Delete, etc.) are clickable text with no permanent box, outline or fill, matching the reference. Their labels use the current accent colour; disabled actions stay muted.
- Custom popup and bottom-sheet action buttons are styled by the same shared borderless action routine. This covers download, folder, chapter-selection, catalogue and reader popups without changing their listeners or enablement. Dynamically generated saved-chapter popup rows also apply the same styling to Retry actions.
- Download/local popup option rows are plain text and optional descriptions, rather than individually boxed icon tiles.
- Normal screen buttons retain their existing boxed appearance. Popup containers, radio choices, checkboxes, inputs and selection controls are retained; only action-button decoration changes.
- The 0.7.11 expandable settings layout and 7.5-second opening followed by a 0.5-second fade are unchanged.
- Version 0.7.12, versionCode 32. Normal package: com.yomi.reader. Preview package: com.yomi.reader.preview.

## Verification
- Successful Android debug build, source/engine/parser/processor checks, app checks, lint and JVM tests; instrumentation test sources compiled successfully.
- Added device tests for switch track/thumb pixels under multiple accents, toggle callback preservation, borderless custom/native actions, preserved disabled states and unchanged normal screen buttons/radio choices. These tests require a device and were not executed here.
- Delivered APK package/version, ZIP integrity and signatures verified. The new APKs use the same debug certificate as the 0.7.11 APKs delivered in this conversation.
- No device/emulator visual review was available; phone rendering and interaction remain to be checked.

## Installation and phone checks
- Install the standard APK over the 0.7.11 standard APK delivered in this conversation, or update the Preview APK over that Preview build. Preserve data by not uninstalling the existing app.
- If an older installed Yomi build uses a different signing key, the standard APK cannot update it; use Preview to test separately. Preview has its own data.
- Switch between colour schemes and verify enabled switches use the selected accent in General, Reader and download settings. Verify off and disabled controls stay distinguishable.
- Open Theme, confirmation, download and folder popups. Check that action labels are clickable text without boxes; Cancel dismisses without saving, OK/Save applies the choice, and disabled actions remain inactive.
- Check that normal screen buttons retain their boxed appearance.

## Build
Use Java 17, Android SDK 35 and the included Gradle wrapper:

    ./gradlew --no-daemon :source-engine:check :yomi-engine:check :yomi-parsers:check :yomi-parser-processor:check :app:assembleDebug :app:assembleDebugAndroidTest :app:check

For a separate Preview install, set YOMI_SIDE_BY_SIDE=1 when assembling debug. No signing keys are included in the source archive.
