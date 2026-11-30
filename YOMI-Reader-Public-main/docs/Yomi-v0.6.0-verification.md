# Yomi 0.6.0 — delivery and verification

Date: 2026-11-28. Debug/development build, **not device-certified**.

## Implementation

| Item | Verified result |
|---|---|
| Visible app name | Yomi |
| Package / version | com.kage.reader / 0.6.0 / code 14 |
| Imported parser Kotlin files | 1,341 of 1,341; no missing files |
| Generated catalogue / adapters registered | 1,256 / 1,256 |
| Sources marked broken by upstream | 374, retained with that status |
| Parser namespace | com.kage.reader.yomi |
| Parser modules | yomi-parsers, yomi-parser-processor, yomi-engine |
| Full bridge recorded workflows | 13/13 passed |
| Bridge assertions | 3,862 passed |
| Local app and instrumentation APK build | Passed |
| APK signing verification and 4-byte alignment | Passed |
| Previous 0.5.6 APK signer match | Matched |
| Android installed/runtime tests | Not run |
| Live availability audit for all sources | Not run |

This is the full imported parser implementation, not the previous 71-profile approximation. Each generated parser was constructed; identity, domain configuration and available sort orders were checked. Construction/registration is not a site availability test.

The app package, database implementation and existing UI were retained. Legacy source IDs are matched where possible, with unique yomi-prefixed IDs for additional upstream entries. Actual installed library migration has not been tested.

## Bridge checks

Captured catalogue → detail → chapter → page-list workflows passed for lianscans, bymichiby, tsundoku, lelmanga, sereinscan, lamimanga, toomtammanga, mangasusuku, doujin69, manhwabreakup, mangaeclipse, tortugaceviri and doujinza. Fixture pages are recorded responses; no Android bitmap decoding, live reader rendering or live-source reliability is implied.

A fresh engine instance restored persisted manga/chapter models without network access. Tests also cover pre-cancelled and active coroutine cancellation, HTTP status mapping, browser-required challenge mapping, source image headers and byte transport, exclusion of the internal routing header from website requests, and upstream favicon discovery on captured HTML.

A Madara compatibility fix ignores empty/hash-only placeholder anchors when selecting manga links. Import comparison found only this parser file changed beyond namespace relocation. The processor is included in corresponding source.

Existing source-engine regression suites passed, including 20,224 fixture assertions, 5,600 expansion assertions and the 1,186-assertion wave suite. These exercise the legacy engine and do not certify every new bridge adapter.

## Logos

The application uses real upstream favicon discovery, existing bundled logos and a stable on-device cache. Logo fetching has a dedicated four-worker pool, ten-second work budget, 24-hour miss cache, cancellation and callback-based placeholder removal. **A verified/downloaded logo for every source is not included.** Unavailable sites, challenge pages and unsupported SVG/AVIF/ICO formats can still leave a letter placeholder. Runtime UI behavior has not been device-tested.

## Build/toolchain

JDK 17, Gradle wrapper 8.9, SDK platform 35, build-tools 35.0.0, AGP 8.7.3, Kotlin/KSP 2.2.10. D8/R8 is pinned to 8.10.21 because AGP's bundled version could not parse Kotlin 2.2 metadata. The rebuilt app completed with **no D8 Kotlin-metadata warnings**. Deprecated API/Gradle warnings remain.

Run from the extracted project:

```sh
./gradlew --no-daemon --console=plain :source-engine:check :yomi-engine:check :app:assembleDebug :app:assembleDebugAndroidTest
```

Fresh builds require dependency downloads and an installed Android SDK. The source bundle excludes SDKs, Gradle caches, build outputs and private signing keys.

## APK and upgrade caution

Certificate SHA-256: `63e79333ecab49c1a3a58a05ca86c657bec53852d429a865b3055fc080a4c917`.

It matches the previously delivered 0.5.6 APK. The alternate historical debug keystore did **not** match; the delivered APK was not re-signed with it. Package/code/signature checks support an in-place upgrade from the matched APK, but an installed upgrade has not been exercised. Do not uninstall to resolve a mismatch; preserve and back up your library first. Fresh debug builds on another machine normally use another certificate.

APK signature verification reports standard unsigned META-INF entry warnings; signature verification itself succeeds. This is a debug APK, not a production-signed store release.

## Licensing and evidence

GPL-3.0 LICENSE, upstream attribution, changed-source disclosure and full corresponding application/parser/processor source are included. The app branding is Yomi; legally required Kotatsu attribution remains in notices and historical documentation.

The source archive includes import/catalogue JSON audits and build/test/signature evidence under docs/v0.6.0-evidence. Historical reports in docs concern older versions only. No device screenshots, device success claims, remote Actions run or access-control bypass are claimed.
