# Stage 4 — Verification report (2026-11-28)

## Actual execution results

| Check | Result | Meaning / limitation |
|---|---|---|
| Complete baseline archive | PASS | ZIP CRC checked and 2,063 source files hashed before editing |
| Preservation regression | PASS: 3,935 assertions | 1,951 protected files byte-identical; selected original navigation/reader/details/source-action method bodies exact; palette-selection code exact. Static/source checks, not runtime |
| Pure Java responsive layout policy | PASS: 5,450 assertions | 240–1600dp fitting/monotonic counts, cover-cell geometry and 72dp source-logo fit. Not Android rendering |
| Existing source-engine checks | PASS | All existing registered deterministic/recorded-fixture suites completed; no live website freshness claim |
| Existing yomi-engine checks | PASS | 3,862 assertions, 13/13 captured workflows; not Android execution |
| Initial app + instrumentation APK build | PASS | Gradle BUILD SUCCESSFUL, 104 tasks executed; 5m 6s |
| Final app + instrumentation APK rebuild | PASS | BUILD SUCCESSFUL, 33s; includes four new device test methods |
| Final APK metadata | PASS | com.kage.reader; Yomi label; versionName 0.6.2; versionCode 16; minSdk 23; target/compile SDK 35 |
| APK signature | PASS | v1/v2 verification succeeded. Debug signing, not Play/release signing |
| Connected Android device/emulator | UNAVAILABLE | adb reported no connected devices |
| Instrumentation execution | NOT RUN | New UiPolishDeviceTest and unchanged StartupDeviceTest/BrowseLayoutDeviceTest/BrowserSessionDeviceTest compiled only |
| Real visual screenshot/render inspection | NOT RUN | No device/emulator; no screenshots are claimed to validate these screens |
| Live search/network/reader/theme workflows | NOT RUN | Existing fixture checks and unchanged backend do not establish runtime correctness on a phone |

### Existing deterministic suite counts

Source HTTP/registry self-test: 32; browser-session simulation: 25; correction fixtures: 38; expansion: 5,600; fixtures: 20,224; MangaStream: 448; mass expansion: 1,908; new platforms: 487; YomiWave: 1,186. Engine captured-workflow checks: 3,862. Combined existing suite assertions: 33,810; zero reported failures. These are not device test counts and not all represent distinct workflows.

### Build warnings

Deprecated Android APIs and Gradle features are reported by the original toolchain. Build is successful; Gradle warns of future Gradle 9 incompatibility. APK verifier also reports unsigned META-INF metadata warnings typical of the built dependencies. These are not silently presented as a warning-free release.

## Signing and data-preserving upgrade

Final 0.6.2 certificate SHA-256:
`1c7db87c00f89dd9c3a07736d97d6945cfe81038b2b2df4003e6f6f0042bc499`

Current comparison confirmed that it matches the previously delivered 0.6.1 APK. The previously delivered 0.6.0 APK certificate is different:
`63e79333ecab49c1a3a58a05ca86c657bec53852d429a865b3055fc080a4c917`

Which version/key is installed on your phone is unknown. Check your installed certificate before updating. If it differs, rebuild with your installed app's original key. **Do not uninstall or clear app data to overcome a signature mismatch.** This source ZIP does not include a key. CI uses its own debug key, so a CI APK is not automatically an in-place upgrade. No schema migration or storage reset is introduced here.

## Required device/manual acceptance matrix

Run on a separate test install/device with the appropriate signing key. Record actual outcomes rather than marking this matrix passed from compilation.

| Area | Acceptance steps | Current status |
|---|---|---|
| Startup/onboarding | Cold start existing data and fresh test install; onboarding finishes without changing brand/theme options | Pending device |
| Five tabs/back stack | Open Library, Updates, History, Browser, More; navigate into source/details/settings; back returns correctly; no replacement routes | Pending device |
| Library/history/bookmarks | Add/remove favourite explicitly; history only from reading (respect incognito); reopen bookmarked page; confirm removal/clear | Pending device |
| Browser scroll | Title/search/chips scroll away together; 72dp logos remain; rotate/narrow/tablet layouts; filters/random and pin/unpin still work | Pending device |
| Search | Pinned multiple sources, keyboard and explicit submission; empty query; repeated query cancellation; per-source failure; Show all preserves source/query | Pending device |
| Catalogue | Popular/latest, real genres/sorts, paging, refresh/retry; restricted source verification retains session | Pending device |
| Details/chapters | Long title/description; favourite footer and Read/Continue; no-chapter disabled state; current/read/date indicators; last-read summary refreshes after reader | Pending device |
| Reader | Vertical/paged, LTR/RTL, fit/original; touch drag and accessibility seek; first/last/single page, chapter load/error disables slider; chapter arrows; bookmark; reopen saved position; hidden controls/insets | Pending device |
| Settings/themes | System/Light/Dark, rose/ocean/dynamic supported device; theme recreation; persistence after restart; return from dark reader restores app theme | Pending device |
| Accessibility/layout | 320/360/411/600/840dp, landscape/cutouts, large font, TalkBack, labels and focus, no overlaps/clipping/garbled content | Pending device |
| Downloads | Honest unsupported state and disabled downloaded-only switch; no fake save-range action | Pending device |

## Remaining known gaps (not silently fixed)

- Offline download engine/save-range dialog does not exist.
- Search-history/suggestion persistence and settings search do not exist.
- Source connectivity depends on upstream websites/security checks; recorded fixtures cannot guarantee current availability.
- Device layout, OEM/large-font behavior, page-seek interaction and live workflow validation remain outstanding.
- Existing reader lifecycle/progress semantics were not rewritten; seeking intentionally uses the same recorded-reading path.

Evidence files contain build completion/suite output, layout assertions, preservation output and final signing metadata. Absolute build-host paths have been redacted. Historical project reports are retained for provenance; use this report for current status.
