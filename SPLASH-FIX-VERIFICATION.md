# Opening animation fix — YOMI Reader 0.7.0 (20)

## Changes
- MainActivity is the launcher and shows a theme-aware in-window SplashView overlay.
- First shell creation waits non-blockingly for source initialization and the splash's first frame.
- The overlay stays for at least 2200 ms from its first drawn frame, and releases only after the underlying shell has drawn.
- A 380 ms whole-overlay alpha fade reveals the app without an activity/window swap.
- Artwork texture is density-sized (320–640 px), particles use a bounded sampling grid, and the draw loop reuses its destination rectangle.
- Fade uses the platform animation clock; callbacks and drawing stop when detached/destroyed, hidden windows do not continually redraw.
- SplashActivity remains as a legacy explicit redirect, not a second animation window.

## Actual verification
- Full Gradle check, assembleDebug and assembleRelease: BUILD SUCCESSFUL.
- Startup timing self-test: 8 checks passed (first frame, not-ready shell, minimum interval, delayed readiness and monotonic timing).
- Existing archive, batch scheduler, layout, palette, source and parser regression tasks passed. Recorded fixtures and portable tests do not establish Android device behavior.
- Android lint: 0 errors, 0 fatal issues, 88 warnings.
- 2175 tracked files outside the startup change list byte-identical to HEAD 069cabc; no reader/download/source/search/palette code changed.
- APK package com.yomi.reader, versionName 0.7.0, versionCode 20, minSdk 23, targetSdk 35; launcher MainActivity.
- Installable debug APK verifies under v1 and v2 signatures. Release assembly also passed; its unsigned artifact is not delivered.
- No emulator/device available: smoothness, system splash behavior and cold/warm launch in Light/Dark/System remain to be tested on a phone. No synthetic preview is claimed as an Android runtime recording.

## Installation warning
This APK uses a new debug signing key. Its SHA-256 certificate digest is 01d7a770714eea1a67416f895a8a7119f6ca5a61a4dbc7038550542b83c9a147, different from the previously delivered APK's key. Back up/export library and settings before uninstalling an existing build; uninstalling can delete private app data. A same-key update requires the original signing key. No signing private key is included in this source ZIP.
