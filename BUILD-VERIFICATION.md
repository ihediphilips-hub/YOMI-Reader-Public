> Historical checkpoint. For current 0.6.0 status, see README.md and docs/Yomi-v0.6.0-verification.md.

# v0.5.5 build verification (2026-11-28)

- `:source-engine:check` — all eight suites pass (32 / 25 / 38 / 5,600 / 20,224 / 1,908 / 487 / 448 checks, 0 failures).
- APK `com.kage.reader` 0.5.5 (versionCode 12); 58 profiles, 301 declarations; same debug signer.
- New access-restricted UI path (Verify in browser / Open website) compiled; not run on a device.

# v0.5.4 build verification (2026-11-28)

- `:source-engine:check` — selfTest 32, browserVerification 25, correction 38, expansionTest 5,600, fixtureTest 20,224, massTest 1,908, newPlatformTest 487, mangaStreamTest 448 checks; 0 failures.
- APK contains 58 connector profiles and 301 declarations; versionName 0.5.4, versionCode 11; signer SHA-256 1c7db87c…42bc499 (unchanged).
- Built, never run on a device (none available).

# v0.5.3 build verification (2026-11-28)

- `:source-engine:check` — selfTest 32, browserVerification 25, correction 38, expansionTest 5,600, fixtureTest 20,224, massTest 1,908, newPlatformTest 487 checks; 0 failures.
- `:source-engine:newPlatformLiveCheck` — Mgeko 72 cards / 41 chapters / 23 pages; WEBTOON 84 cards / 14 episodes / 76 pages; first image HTTP 200 for both.
- `:app:assembleDebug` and `:app:assembleDebugAndroidTest` — built; not executed on a device (none available).
- APK metadata: `com.kage.reader`, versionCode 10, versionName 0.5.3, minSdk 23, targetSdk 35.
- Signer SHA-256 `1c7db87c00f89dd9c3a07736d97d6945cfe81038b2b2df4003e6f6f0042bc499` (same debug key since v0.5.1).
- `MainActivity.java` and `Ui.java` byte-identical to the v0.5.1 startup fix.

# Current hotfix status — v0.5.1 / code 8

The confirmed startup DecorView/WindowInsetsController crash is patched. App/test APK assembly and source checks passed. Device startup is not yet tested here. See `STARTUP-FIX.md` for exact diagnosis, certificate comparison and install instructions. The notes below are retained as historical v0.5.0 evidence.

---

# YOMI v0.5.0 build verification and deployment fixes

Date: 2026-11-28.

## Verified from the supplied archive

- Application ID `com.kage.reader`; versionName `0.5.0`, versionCode `7`; minSdk 23, target/compile SDK 35.
- Java 17, Gradle 8.9, Android Gradle Plugin 8.7.3; wrapper JAR and configuration present.
- Application debug APK and instrumentation test APK assembled successfully.
- 20,224 fixture assertions, 38 correction checks, 25 simulated browser-session checks and 32 HTTP/registry checks passed.
- Local APK signature verified (v1/v2). This is not a comparison with an installed app or a future GitHub-generated key.
- No Java compilation error or Android resource conflict in the clean uploaded project.
- Tests on a physical device/emulator and remote GitHub Actions were NOT RUN.

## Fixed deployment issues

1. Workflow runs on pushes to any branch, so an update branch or non-main default branch is not silently ignored.
2. Workflow explicitly supplies Java 17, SDK 35 and build-tools 35.0.0 and builds both application and instrumentation APKs. Instrumentation is compiled, not executed.
3. Retained the valid `if-no-files-found: error` upload setting and narrowed the artifact path to the application debug APK; the compiled test APK is not mistaken for the installable application.
4. A Termux upload script synchronizes the project modules to the repository root on a NEW branch without mass deletion, then removes only the stale paths explicitly listed by the update package. This prevents old `ExploreScreen.java` and duplicate launcher PNGs from remaining while retaining unrelated repository files. Custom signing configuration inside overwritten Gradle files must be reviewed before merging.
5. Version/build notes now describe 0.5.0/code 7, not stale 0.4.0/0.4.1/code 6 results. Older research documentation is retained as historical evidence, not current device verification.
6. The default branch is not force-pushed or overwritten. Other repo directories, credentials and unrelated workflows are retained. The project modules ARE replaced by the checked snapshot; inspect the new branch before merging custom work.

## GitHub visibility limitation

The supplied URL `https://github.com/ihediphilips-hub/YOMI-Reader` returned 404 to unauthenticated access. It may be private, renamed or inaccessible. The live branch/files/Actions settings could not be checked. Authenticate in Termux with a GitHub account having repository write access. The upload script stops if authenticated repository access fails. No changes were pushed by the assistant.

## Platform and signing limitations

Use Termux as the GitHub upload/download terminal. A plain `./gradlew assembleDebug` on a phone is not a supported stock setup: Google's desktop Linux Android SDK tools target desktop platforms rather than Termux's Android environment. GitHub's Ubuntu runner supplies the supported build environment.

GitHub-hosted runners can generate a fresh debug keystore, which may not match this APK or an earlier installation. A higher versionCode alone does not make it update-compatible. Use a securely stored original signing key for stable updates, and do not commit a keystore/password or send tokens in chat. Do not uninstall an app holding valuable reader data to work around a signing mismatch.
