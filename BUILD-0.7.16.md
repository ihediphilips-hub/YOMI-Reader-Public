# Build and test 0.7.16

Requirements: JDK 17, Android SDK/platform 35 and build tools 35.0.0. The wrapper uses Gradle 8.9, AGP 8.7.3, Kotlin 2.2.10 and the root project's R8 8.10.21 override. SDK and Java locations belong in your own environment; no local toolchain, signing keys or credentials are included.

Standard debug build and checks:
```sh
./gradlew --no-daemon --max-workers=2 :app:assembleDebug :app:assembleDebugAndroidTest :app:check :source-engine:check :database:check :yomi-engine:check :extension-runtime:check
```
Preview on macOS/Linux (Windows: set the same environment variable first):
```sh
YOMI_SIDE_BY_SIDE=1 ./gradlew --no-daemon --max-workers=2 :app:assembleDebug
```
Copy the standard APK out of `app/build/outputs/apk/debug/` before building Preview; both variants use that output filename. Preview is a separate app and does not automatically import the standard app's data.

Optional real-APK signature regressions:
```sh
YOMI_EXTENSION_APK_FIXTURE=/your/local/official-extension.apk ./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest
```
Use an official API-1.6 APK with signer `9add655a78e96c4ec7a53ef89dccb557cb5d767489fac5e785d671a5a75d4da2`. The verification run used MangaPill 1.6.1, fetched from the captured official index. This third-party APK is not bundled; those three tests are explicitly skipped when the environment variable is absent. Other regressions run offline using included fixtures. Recorded index metadata is a dated snapshot, not a promise of current repository contents.

The delivered APKs are debug builds signed by the same certificate as the prior delivered 0.7.15 builds. That private key is intentionally not included in the source ZIP. A fresh local debug build normally uses a different key and cannot replace those installations without a signing arrangement. Never uninstall a populated app to resolve a signature mismatch. Existing optional signing environment variables in `app/build.gradle` can be set locally; do not paste credentials into chat.

Device acceptance still required: back up a populated 0.7.15 installation; update without uninstalling; record library/history/progress/pins; add the official repository; install one matching website/language; verify one Sources row, preserved records, old-title reading and newly browsed-title reading; update plugin; force-stop/relaunch; test covers/pages/downloads and cancellation; test signature failure and uninstall rollback. This checklist was not executed during this release.
