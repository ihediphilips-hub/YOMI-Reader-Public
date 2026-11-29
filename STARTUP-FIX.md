# YOMI v0.5.1 — startup crash fix

## Exact cause confirmed from your stack trace

`MainActivity.onCreate()` called `Ui.styleSystemBars()` before `setContentView()`. On your Android build, `PhoneWindow.getInsetsController()` dereferenced the not-yet-created internal `DecorView`, giving:

`NullPointerException: Attempt to invoke ... DecorView.getWindowInsetsController() on a null object reference`
at `Ui.styleSystemBars(Ui.java:358)` → `MainActivity.onCreate(MainActivity.java:49)`.

This was a runtime startup defect; compilation could not detect it.

## Fixes in v0.5.1 (versionCode 8)

1. Moved `Ui.styleSystemBars(this)` until after `setContentView(root)` in `MainActivity`.
2. Replaced `Window.getInsetsController()` with `Window.getDecorView().getWindowInsetsController()`, ensuring decor creation and using the safe View API.
3. Added one deferred attempt if the controller is not yet attached; never dereferences null or loops indefinitely.
4. Added `StartupDeviceTest` that launches the actual activity and reapplies system-bar styling. It is compiled into the test APK but **has not been run on a device by me**.
5. Incremented to **0.5.1 / versionCode 8**. Application ID, 300 sources, database schema and user-data paths are unchanged.

## Checks completed

- 20,224 fixture assertions; 38 correction checks; 25 browser simulations; 32 HTTP/registry checks: pass.
- Application APK and instrumentation test APK: successful assembly.
- APK signature valid (v1/v2) and certificate SHA-256 **1c7db87c00f89dd9c3a07736d97d6945cfe81038b2b2df4003e6f6f0042bc499** — same as the delivered v0.5.0 APK.
- Only three existing files changed: `app/build.gradle`, `MainActivity.java`, `Ui.java`; plus a new device test.
- No real-device launch was available here. This is the corrected build to test.

## Install

Install **over** v0.5.0; do not uninstall or clear data. Same certificate and application ID mean Android should accept it as an update. If it starts, open Browse and confirm the source grid.

If it still crashes, open **View summary**, photograph the first exception and `Caused by` lines, and send them. Do not send personal data from the report.
