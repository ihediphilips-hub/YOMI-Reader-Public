# 0.7.20 verification

Passed:

- `:app:assembleDebug` Standard (com.yomi.reader) and Preview (com.yomi.reader.preview), version 0.7.20 / code 40, minSdk 26, both APKs verified with apksigner.
- `:extension-runtime:testDebugUnitTest` 19 tests, 0 failures; `:extension-runtime:testReleaseUnitTest` 19 tests, 0 failures — including the new call-runner tests (transient retry then success, permanent errors not retried, `Retry-After` honoured, serialisation of concurrent calls, per-operation timeout, cancellation, runtime-unavailable mapping).
- `:app:testDebugUnitTest` 4 tests, 0 failures, 3 skipped (the extension-APK fixture is not present in this environment). The existing test that requires a missing runtime to be reported as “Extension runtime unavailable” rather than a connection or CAPTCHA error still passes.
- `:app:lintDebug` completed with 0 errors.

Not verified:

- No device or emulator run. Real AllManga / AchyManga / Aethon catalogue, details, chapters and page loading on a weak connection were not exercised, so the reported “first attempt fails, Retry works” symptom is addressed by design (serialisation + bounded automatic retries + longer per-operation timeouts) but not proven fixed on hardware.
- Signed APK updates over 0.7.19 are not exercised. This build was produced after the previous signing key was lost, so it carries a new certificate and cannot install over an existing 0.7.19 installation.

Acceptance steps on the device: back up the library (Settings → Backup) before touching the install; install over the matching variant if it accepts the signature, otherwise keep the backup; force-stop and reopen; open a plugin catalogue (Aethon/AllManga), a series details page, its chapter list and a chapter's pages once each, without pressing Retry; then repeat on a weak or flaky connection.
