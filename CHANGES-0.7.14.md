# Yomi 0.7.14 — restore bottom navigation names

## Fix
The bottom navigation now starts with all five names enabled: **Library, Updates, History, Browse, Settings**. The existing labels and layout were already present, but an older saved `nav_labels=false` preference could hide them after updating. This release restores that preference once, before the UI is built, including on existing installations.

The selected icon pill, theme colours, Updates dot, equal-width tab layout, tap actions, navigation insets and label positions are unchanged. No library, bookmarks, history, downloads, sources or unrelated preferences are cleared. The Appearance → Tab labels switch remains available; if deliberately changed after this update, the choice is respected on future launches.

Version 0.7.14, versionCode 34. Packages: `com.yomi.reader` and `com.yomi.reader.preview`.

## Verification
- Standard and Preview APK builds succeeded; app checks, lint and JVM tests passed.
- Added and compiled `NavLabelsDeviceTest`: isolated preference migration, unrelated-setting preservation, one-time behaviour, five visible labels and tab click/selection checks. These Android device tests were not executed here.
- Compared the release with 0.7.13: only Prefs.java and the app version changed, plus the new tests/release notes/verification record. MainActivity.java and all earlier UI fixes remain byte-identical.
- APK package names, version code/name, ZIP integrity and signatures checked. Both APKs use the same debug certificate as the delivered 0.7.13 APK.
- No device or emulator visual/interaction check was available.

## Install
Update your existing standard 0.7.13 install with the standard APK, or the Preview install with the Preview APK. **Do not uninstall** to resolve signing conflicts; uninstalling could delete your data. Preview is a separate installation with separate data.

On first launch after updating, all five names should appear under their icons automatically. You can also enable them in Appearance → Tab labels on the previous version without waiting for this update.
