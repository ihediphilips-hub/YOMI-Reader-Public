# UI regression checks

Compile the pure Java layout policy and LayoutMetricsTest.java with Java 17, then run LayoutMetricsTest. Covers responsive column counts, monotonic counts, cover-cell fitting and 72dp source-logo fitting from 240–1600dp. This does not test Android rendering.

Device suite: app/src/androidTest/java/com/kage/reader/UiPolishDeviceTest.java. Four methods test padded vector painting, shared control targets/narrow grid cells, details footer with unavailable connector, and the five requested navigation labels. Existing StartupDeviceTest, BrowseLayoutDeviceTest and BrowserSessionDeviceTest remain unchanged. Execute :app:connectedDebugAndroidTest on a device/emulator; compilation alone is not a pass.

See docs/UI-UX-v0.6.2/03-verification.md for the end-to-end manual matrix and actual execution status.
