# Yomi 0.7.11 — reference-style settings and a calmer opening

## Changes
- Settings is now one flat, expandable page in the style of the supplied reference: a large "Settings" title with back and search, section headers with a title, a one-line description and a chevron, and section rows separated by full-width dividers instead of cards.
- Sections: General (appearance, theme, colour scheme, text size, covers, navigation, manga details), Reader, Network preferences (sources, downloads), Library and privacy (bookmarks, incognito), About (version).
- Theme, colour scheme, text size, cover corners, covers per row, start tab, reading mode, page fit, orientation, page background, preload and auto-scroll now use a centred radio dialog with Cancel and OK, matching the reference. The theme options are ordered Light, Dark, System default; stored values are unchanged.
- Expanding a section builds its content once and reuses it, so toggles keep their state and there is no nested scrolling.
- The opening animation no longer draws the expanding circle ring. The particle assembly and logo settle are slowed and spread across the opening, the mark then breathes gently, and the total opening lasts 7.5 seconds before a 0.5 second fade directly into the app.
- Fade-out no longer blanks the app: the shell stays visible underneath while the overlay fades.

## Verification
- Offline Android compilation, existing check/regression suite, lint, unit tests, and Android test-source compilation all pass.
- StartupTiming regression covers the new 7500 ms minimum plus fade; a device test covers section toggling, reuse of built content, no nested ScrollView and the presence of the General rows.
- No attached device or emulator here: on-device rendering, the 7.5 second timing on real hardware and dialog appearance require a phone check.

## Install
- The standard APK keeps package `com.yomi.reader` (versionCode 31). Install it over Yomi to keep data. If your phone rejects the update because the installed build used a different signing key, use the Preview APK (`com.yomi.reader.preview`) instead; it installs separately and does not touch Yomi's data.
- No keystore is included. To produce a build signed with your own key, set YOMI_SIGNING_STORE_FILE, YOMI_SIGNING_STORE_PASSWORD, YOMI_SIGNING_KEY_ALIAS and YOMI_SIGNING_KEY_PASSWORD, then run `./gradlew :app:assembleDebug`.
