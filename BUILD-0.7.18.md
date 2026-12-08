# Build 0.7.18

Use JDK 17, Android SDK 35, build tools 35.0.0 and the included Gradle 8.9 wrapper. Set your own SDK location/environment. Existing AGP/Kotlin/R8 settings are unchanged.

Standard:
```sh
./gradlew --no-daemon --max-workers=2 :app:assembleDebug :app:assembleDebugAndroidTest :app:check :extension-runtime:check :source-engine:check :database:check :yomi-engine:check
```
Copy the Standard APK from app/build/outputs/apk/debug/ before building Preview:
```sh
YOMI_SIDE_BY_SIDE=1 ./gradlew --no-daemon --max-workers=2 :app:assembleDebug :app:assembleDebugAndroidTest
```

Optional local official-APK tests (no third-party APK bundled):
```sh
YOMI_EXTENSION_APK_FIXTURE=/your/local/official-extension.apk ./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest
python tests/plugin-runtime/apk_abi_audit.py /your/local/official-extension.apk /your/local/app.apk
```
The included ABI audit uses Python 3 and the standard library. It checks library references, not Android execution. Signature tests expect the signer documented in VERIFICATION-0.7.18.md. Host network fixtures and tests run without that optional APK.

The source archive contains no signing keys, credentials or local toolchain. Fresh local debug builds generally have a different signer and cannot replace the delivered APKs. Never uninstall a populated app to resolve a signing mismatch. Existing optional signing environment variables may be configured locally; do not paste secrets into chat.

Install the supplied APK over its matching previous variant. Back up first. See VERIFICATION-0.7.18.md for unexecuted device acceptance.
