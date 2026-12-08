# 0.7.16 verification results

## Executed

- Final standard build, Android-test APK assembly, app/source-engine/database/yomi-engine/extension-runtime checks: BUILD SUCCESSFUL.
- Preview debug APK: BUILD SUCCESSFUL.
- Recorded official index: 14,103 assertions; 2,817 API-1.6 source entries parsed. This is index coverage, not 2,817 working sources.
- Real official MangaPill APK: production signature verifier accepted its v2/v3 signature; wrong signer and modified dex were rejected.
- Real MangaDex and MangaPill APK certificates were independently checked with Android build tools; both matched the pinned repository certificate.
- Standard and Preview APK signatures verified; application IDs and certificate match their respective delivered 0.7.15 APKs.

### New JVM suites (debug and release)

- app/testDebugUnitTest: ExtensionSignatureTest — 3 tests, 0 failures, 0 errors, 0 skipped.
- app/testDebugUnitTest: LegacyRoutingSourceTest — 1 tests, 0 failures, 0 errors, 0 skipped.
- app/testReleaseUnitTest: ExtensionSignatureTest — 3 tests, 0 failures, 0 errors, 0 skipped.
- app/testReleaseUnitTest: LegacyRoutingSourceTest — 1 tests, 0 failures, 0 errors, 0 skipped.
- extension-runtime/testDebugUnitTest: MihonSourceBridgeTest — 4 tests, 0 failures, 0 errors, 0 skipped.
- extension-runtime/testReleaseUnitTest: MihonSourceBridgeTest — 4 tests, 0 failures, 0 errors, 0 skipped.

## Structural review, not device evidence

- Source identity includes normalized website path and language; ambiguous matches fail closed.
- Source registry replaces the existing connector under its canonical ID.
- Database source metadata sync updates names/URLs/capabilities without changing existing enabled state; installation code does not rewrite library, history or progress rows.
- Android API compatibility lint errors discovered during validation were fixed; no lint baseline was introduced to hide them. Existing app lint warnings remain.

## Not executed

No connected Android device/emulator tests, live extension execution, screenshot/layout check, populated-database upgrade comparison, or production reading/download acceptance test. Android instrumentation APK assembly is not instrumentation execution.

## Checksums (SHA-256)

- `Yomi_0.7.16_Keiyoushi_Experimental.apk`: `d63b1114d129d1926699275a1922b20a6ef2a65e777f7d41cc537cc2ed14e00b`
- `Yomi_Preview_0.7.16_Keiyoushi_Experimental.apk`: `c0e67df8ef193f278f228ce182669e2969e9f5cd94f4cb039ae945e2b52970ad`

APK signing certificate SHA-256: `a7d43f68f4f108a321307045b01acc35bc78ce2bd4ba23ed6eece23ea766551d`.
Recorded index SHA-256: `e213bada49e79258dd1889ef55f132dfecb74ea64fd315644ad86a572a56892e`.
