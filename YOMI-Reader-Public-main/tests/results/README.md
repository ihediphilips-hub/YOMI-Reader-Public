# Evidence index — v0.4.1 correction build

- `build.log`: final app + Android-test assembly and regression log; sanitised host paths.
- `live-workflow-correction.json`: dated native-JVM public-site sample evidence; no WebView/Android/CAPTCHA solving. 26 first-page-image and 27 cover-signature passes, Tia image 400, ToonGod catalogue 403.
- `fixture-inventory.json`: final enrolled fixture paths/byte counts/hashes. Assertions are not site certifications.
- `compatibility-summary.json`: final profile/source counts and honest device status.
- `delivery-integrity.json`: preserved IDs/URLs/database source comparisons, APK metadata/signing, UI/security structural checks.
- `apk-signature-verification.txt`, `apk.sha256`: final built APK signature verification and hash.
- Original `access.json`, `probe.json`, `expanded.json`, source-audit CSV: historical external snapshots, not current Android compatibility.

Device test APK is compiled, not executed. No emulator/device was available. CI configuration is preserved and checks before upload; remote CI execution not claimed. No screenshot generated from this APK is included as an actual device capture.
