> Historical checkpoint. For current 0.6.0 status, see README.md and docs/Yomi-v0.6.0-verification.md.

# Current hotfix status — v0.5.1 / code 8

The confirmed startup DecorView/WindowInsetsController crash is patched. App/test APK assembly and source checks passed. Device startup is not yet tested here. See `STARTUP-FIX.md` for exact diagnosis, certificate comparison and install instructions. The notes below are retained as historical v0.5.0 evidence.

---

# Current build checkpoint — YOMI v0.5.0

2026-11-28: the uploaded v0.5.0 project now passed local source regressions and app/instrumentation APK assembly. APK versionName **0.5.0**, versionCode **7**. No device/emulator or GitHub execution is claimed. The workflow/deployment-only fixes do not change Java source, resources, package identity or app behavior. See `BUILD-VERIFICATION.md`.

## Superseded historical checkpoint

The previous note below refers to the older KAGE/YOMI correction delivery, not this v0.5.0 build. Its "not rebuilt" statements are historical.

# YOMI correction delivery — checkpoint, not final acceptance

## Delivered

- Last successfully compiled debug APK: versionName **0.4.0**, versionCode **6**. This APK was compiled before the final three bundled-logo additions, the source version-name change to 0.4.1 and the subsequent logo-fit adjustment.
- Current editable source snapshot: versionName **0.4.1**, versionCode **6**, including the latest source-engine corrections, reports and 28 logo assets. **These final source changes have not been rebuilt or tested as a combined final APK.**
- Research/compatibility reports and recorded native-JVM smoke evidence are in the source archive and report bundle.

## Verified at the last compiled checkpoint

20,224 fixture assertions, 38 correction checks, 25 browser simulations and 32 HTTP/registry checks passed. Application and instrumentation APK assembly passed. The public native-JVM sample attempted 28 profiles: 27 catalogue/details/chapters/reading-page lists and cover signatures passed; 26 first reading-image signatures passed. No Android execution.

## Outstanding

- Rebuild/test the latest source changes; refresh APK/signature, preservation and CI inventory evidence against that final artifact. Some existing integrity/signature files refer to earlier builds, not this checkpoint.
- Latest logo source uses FIT_CENTER plus an inset rather than the requested full-size edge-to-edge treatment. Final logo presentation needs reconciliation and device review.
- All 300 entries were individually attempted in the audit, but only 27 fixture-backed profiles and one experimental ToonGod connector are registered. **272 have no connector.** No claim that all 300 work.
- ToonGod remains HTTP 403 challenged, with no cleared real-site HTML, legitimate challenge completion or restart/native-session test. Tia first image returned HTTP 400. HotCabaret remains disabled for HTTP-only image delivery.
- No real device/emulator, device upgrade, reader UI test, process-restart test or remote CI was run.
- Some report prose describes the intended/current source configuration, not the delivered older compiled APK. This checkpoint note takes precedence for artifact status.

## Install safely

Debug-signed. In-place installation requires the same application ID and signing certificate as your installed build. Do not uninstall an app with valuable reader data to overcome a signature mismatch. Back up your data and use the original signing key for production upgrades. Final certificate comparison has not been refreshed for this delivery.
