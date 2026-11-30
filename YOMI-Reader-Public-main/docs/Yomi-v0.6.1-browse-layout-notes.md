# Yomi 0.6.1 — Browse layout update

## Changes requested

1. **Logo boxes: 72 × 72 dp**, the exact size declared in Kotatsu's source-grid layout (`item_explore_source_grid.xml`). Three sources per row are retained. Box size is now independent of the column width.
2. **Browse title, search bar, filters and Sources heading scroll together with the source list.** None of these controls remain fixed above the grid. The bottom navigation remains fixed.
3. **Logos fill their rounded boxes edge-to-edge.** Removed the previous 6 dp inset, switched to aspect-preserving center-crop and added a thin rounded outline. Wide/tall pictures may be cropped at their edges instead of stretched. Existing letter placeholders remain until an actual logo loads.

Kotatsu size reference: https://github.com/KotatsuApp/Kotatsu/blob/master/app/src/main/res/layout/item_explore_source_grid.xml — retrieved 2026-11-28. This establishes logical dp dimensions, not a pixel measurement inferred from screenshots. Image-fill behavior is the requested customization; it is not a claim that every Kotatsu favicon uses center-crop.

## Verified

- Package `com.kage.reader`; visible name Yomi; version 0.6.1 / code 15.
- App and instrumentation APK assembly passed.
- Existing parser/storage/runtime files compared with the 0.6.0 source archive: **only BrowseScreen.java changed**. The build version, documentation and a new instrumentation test were also updated.
- Source inspection checks passed for 72 dp dimensions, scrolling-header containment, zero image padding and rounded clipping.
- Full parser bridge regression: **3,862 assertions; 13/13 captured workflows passed**. Legacy source-engine regression tasks also passed.
- Final APK signature verification and alignment check passed.
- New device test checks measured box dimensions, image fitting and controls disappearing/reappearing while scrolling. **It compiled but was not run.** No device/emulator screenshots or visual/runtime certification are available.

## IMPORTANT: installation/signing

**This APK has a different signing certificate from the delivered 0.6.0 APK. Android will not accept it as an in-place update to that APK.** The previous signing key is not available in the accessible project files. The APK is signed with the available workspace debug key; signature verification passes, but this does not resolve the upgrade mismatch.

**Do not uninstall your existing app to install this file.** Uninstalling can delete your library/history/settings. Use the updated source and rebuild/sign with the same key used for your installed app, or use this APK only on a separate test installation. No installed upgrade has been tested.

## Source build

Use the full source archive with JDK 17, Android SDK 35 and its Gradle 8.9 wrapper:

```sh
./gradlew :source-engine:check :yomi-engine:check :app:assembleDebug :app:assembleDebugAndroidTest
```

A fresh computer normally generates its own debug key; use your existing signing setup for a data-preserving update. No signing key is included. Full GPL-3.0 source, parser processor, logos/assets, notices and licenses remain included. Evidence is under `docs/v0.6.1-evidence`.
