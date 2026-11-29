# YOMI v0.5.0 — UI redesign

- Renamed to YOMI (display name, strings, docs). The package `com.kage.reader` and the `kage_prefs` file are unchanged so existing installs keep their data.
- New vector logo: adaptive launcher icon (`drawable/ic_launcher_foreground.xml`, plus a monochrome layer for themed icons), legacy PNGs for Android < 8, and `YomiMarkView` for in-app use.
- Theme system in `ui/Ui.java`: System / Light / Dark with Rose, Ocean and Dynamic (Android 12+) accents. The reader always stays dark.
- Five tabs: Library, Updates, History, Browse, More, with a pill-style bottom bar and a header per tab.
- Browse: fixed search bar and filter chips, sources in a 3-per-row grid that scrolls down (letter tile when a source has no logo).
- History: grouped by day, delete per row, clear all from the header. Incognito mode (More) stops history and progress being saved.
- Onboarding (first launch only) and Settings (theme, accent, reader defaults).
- Not implemented, so shown honestly: "Downloaded only" is disabled until downloads exist; no categories or backup screens.
