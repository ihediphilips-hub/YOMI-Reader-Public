# 0.6.3 regression repair — final results

## Scope and acceptance

This is a repaired copy of the uploaded 2026-11-28 full handoff, not a fetched or verified GitHub main checkout. Local regression/build acceptance: **PASS**. GitHub-hosted run and hosted artifact acceptance: **PENDING / inaccessible repository**. Android device execution: **NOT RUN**; existing instrumentation tests compile and their APK assembles. No live-source availability claim is made.

Six existing files changed, one production-metadata test added. No parser implementation, shared selector, source ID, asset fixture, UI/navigation, database/storage schema, dependency/build-tool version or app version changed. All original handoff files are retained. See preservation.json for hash evidence and changed-files.json for patch hashes.

## Confirmed root causes and repairs

| File | Evidence / repair |
|---|---|
| `app/src/main/java/com/kage/reader/core/SourceConfig.java` | Optional asset `contentType` was ignored. Read it without changing assets or inventing types for untyped legacy declarations. |
| `yomi-engine/src/main/kotlin/com/kage/reader/yomi/bridge/YomiEngine.kt` | Authoritative generated enum content type never reached SourceInfo. Populate it; preserve matched legacy logo, attribution and note. Constructor exceptions previously disappeared; record parser identity/type/message in registry problems. |
| `yomi-engine/src/test/kotlin/com/kage/reader/yomi/bridge/YomiEngineSelfTest.kt` | Unknown fixture URLs previously returned catalogue HTML; absent capture IDs silently used first manga/last chapter. Enforce source host, HTTPS, explicit methods/paths/query/action constraints and captured manga/chapter identities. Keep existing assertions, add exact chapter/page counts and unique catalogue IDs. Save route/result JSON before final failure. Catch assertion failures per workflow to collect all results without making the task succeed on failures. |
| `source-engine/src/test/java/com/kage/reader/sources/YomiWaveTest.java` | Details were parsed using unrelated first-card IDs. Require the captured manga/chapter identity and parse details against its recorded URL; explicitly audit actual MangaSusuku cards=20 versus retained index=40. |
| `yomi-engine/build.gradle` | Wire the added production metadata self-test into existing `check`; retain engineSelfTest and all other tests. |
| `.github/workflows/android-apk.yml` | Replace compound validation/build step with independent validation and Android-build jobs, individual logged stages, non-cancelled later-stage execution, pipefail, always-upload diagnostics, success-only APK upload. Neither job tolerates failures. No `needs`, exclusions, continue-on-error, concurrency or cancellation changes. All branch pushes, including main, and PR/manual triggers remain. |
| `yomi-engine/src/test/kotlin/com/kage/reader/yomi/bridge/SourceMetadataSelfTest.kt` (new) | Test actual registration and effective SourceInfo metadata for every compiled enum entry; builder default/null handling and absence of duplicate fields/methods; preserve legacy credits/logo/note and avoid false verification flags. |

## Commands and results

Executed the supplied official Gradle wrapper, without task exclusions:

```sh
./gradlew --no-daemon --console=plain :yomi-engine:sourceMetadataSelfTest :yomi-engine:engineSelfTest
./gradlew --no-daemon --console=plain :source-engine:check :yomi-parsers:check :yomi-parser-processor:check :yomi-engine:check :app:assembleDebug :app:assembleDebugAndroidTest
```

Local environment: Java 17, SDK 35, Gradle 8.9, original dependencies. The cached official wrapper distribution and a local Maven mirror for the unchanged R8 coordinate were used; no project build dependency/repository alteration. Local build does not prove a clean hosted runner's dependency resolution.

- Baseline engine: **3,859 checks / 13 workflows PASS** before any corrective edit.
- Final real engine: **3,992 checks / 13 workflows PASS**; includes **65 deliberately invalid requests rejected** across the 13 sources (foreign host, unknown path, wrong method, unexpected/pagination query, non-HTTPS).
- Production metadata: **3,777 checks PASS**, **1,255 actual parser entries registered and types verified**.
- Legacy captured wave: **1,214 checks PASS**, all 13 sources.
- All existing source-engine check dependencies PASS, including loopback transport/cancellation and recorded fixture suites.
- Parser/processor `check` PASS; those modules have no independent parser test sources, so this is not evidence of 1,255 functional source workflows.
- App Java/Kotlin compilation, debug APK, Android test Java compilation/test APK assembly: **PASS**.
- Final combined wrapper run: **BUILD SUCCESSFUL**, 105 actionable tasks (27 executed, 78 up-to-date). This was incremental, not an independently clean-room build.
- APK package `com.kage.reader`, version **0.6.3**, code **17**, min SDK **23**, target SDK **35**. APK signature verification PASS (v1/v2, Android Debug signer). No installation/emulator/device run performed. Debug signer may differ from a future GitHub artifact; do not uninstall existing app/data automatically if installation reports a signing mismatch.

## Real captured engine workflows

| Source | Chapters | Pages | Result |
|---|---:|---:|---|
| lianscans | 1 | 5 | PASS |
| bymichiby | 2 | 18 | PASS |
| tsundoku | 115 | 4 | PASS |
| lelmanga | 1 | 13 | PASS |
| sereinscan | 96 | 10 | PASS |
| lamimanga | 102 | 170 | PASS |
| toomtammanga | 1 | 23 | PASS |
| mangasusuku | 12 | 33 | PASS |
| doujin69 | 1 | 28 | PASS |
| manhwabreakup | 15 | 21 | PASS |
| mangaeclipse | 61 | 30 | PASS |
| tortugaceviri | 479 | 19 | PASS |
| doujinza | 135 | 82 | PASS |

Fixture routing is explicit **offline replay**, not proof that all requests matched original capture transport. Doujin69 parser uses `/doujin/`, whereas historical index popular URL is `/genres/manhwa/`; the alias is recorded rather than changing a working parser without live evidence. MangaEclipse/Tortuga use Madara POST catalogue actions and ManhwaBreakup/Doujinza root search-query catalogues replaying captured HTML. Tag indexes/root favicon HTML are explicitly mapped. No fixture body/index is modified. Inspect fixture-requests.json for every accepted/rejected request and fixture-results.json for actual cards versus historical recorded cards. Exact chapter/page counts and captured item identities are required.

## MangaSusuku historical failure

The reported failure does **not reproduce** with the supplied source, either before or after these repairs. The shared MangaReader selector and source-specific routes remain unchanged. The retained HTML contains **20 unique valid cards**, **12 chapters**, and **33 images**; index.json still records **40 cards**. All three audited catalogue selectors select the same 20 nodes. This discrepancy is documented and asserted separately, not hidden by editing index metadata. The cause of the older failing build cannot be established without its source/fixture/logs.

## Remaining limitations

- Anonymous GitHub repository, main commit and Actions endpoints returned 404; private vs missing cannot be determined. No credentials/authorized push capability supplied. No actual run ID, hosted success, hosted APK URL, push or dispatch has been produced. Exported Actions job logs are required to determine historical cancellation causes; the supplied old YAML alone does not prove any cancellation cause.
- New expected hosted APK artifact name: `Yomi-v0.6.3-debug`. Independent diagnostic artifacts include run ID/attempt. Both jobs must pass for overall workflow success. Branch-protection required-check configuration is a separate repository setting, not changed by YAML.
- Historical catalogue still lists 1,256 including MAIDSECRET; compiled supplied source has **1,255**. No parser was removed or invented. Current source-map.json is authoritative for this build, historical docs retained.
- ManhwaBreakup's dormant packed-script fallback contains corrupt placeholder regex text; direct-image captured path passes. No speculative scramble/regex rewrite or source-wide live-success claim.
- Optional metadata-loader line compiles; the new JVM metadata test tests the production bridge and Java builder, not Android AssetManager execution.

## Applying to GitHub main safely from Termux

The included apply-to-checkout.py checks all six target-file baseline hashes against your fresh checkout before copying any changes; already-corrected target files are accepted. It aborts without edits if main differs, or a new-file path conflicts. This avoids overwriting an unseen newer main. All original source files remain in the full ZIP; the helper only transfers this repair's six modifications, new test and regression evidence docs. Authentication and Git identity must already be configured; do not embed tokens into commands.

```sh
pkg install git python unzip
unzip ~/storage/downloads/YOMI-Reader-0.6.3-regression-corrected.zip -d ~/yomi-regression-handoff
cd ~/yomi-regression-handoff
git clone --branch main --single-branch https://github.com/ihediphilips-hub/YOMI-Reader.git YOMI-Reader-push
python YOMI-Reader/docs/regression-0.6.3/apply-to-checkout.py YOMI-Reader-push
cd YOMI-Reader-push
git diff --check
git diff --stat
git add app/src/main/java/com/kage/reader/core/SourceConfig.java yomi-engine/build.gradle yomi-engine/src/main/kotlin/com/kage/reader/yomi/bridge/YomiEngine.kt yomi-engine/src/test/kotlin/com/kage/reader/yomi/bridge/YomiEngineSelfTest.kt yomi-engine/src/test/kotlin/com/kage/reader/yomi/bridge/SourceMetadataSelfTest.kt source-engine/src/test/java/com/kage/reader/sources/YomiWaveTest.java .github/workflows/android-apk.yml docs/regression-0.6.3
git commit -m "Fix source metadata and strengthen captured regressions; split required CI stages"
git push origin HEAD:main
```

If Termux storage access is not configured, run `termux-setup-storage` first. Stop on any command failure; do not force-push or bypass the hash check. If branch policy requires a PR, push a new branch instead of main. After push, verify both Actions jobs and download the hosted APK artifact; local evidence alone cannot close hosted acceptance.
