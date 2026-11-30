# Pre-edit audit — uploaded 0.6.3 handoff

Archive CRC passed: 2,090 file entries, 82,871,149 uncompressed bytes. All files inventoried/hashes saved before project edits. Six existing modules: app, database, source-engine, yomi-engine, yomi-parsers, yomi-parser-processor. App uses existing Java/native views and Kotlin bridge; SQLite storage is an Android module. Pure JVM parser/bridge modules use Kotlin 2.2.10, KSP 2.2.10-2.0.2, Java 17. Gradle 8.9, AGP 8.7.3 plus existing R8 8.10.21 override; app version 0.6.3/code 17 confirmed. No version or architecture change planned.

Reviewed directory/module tree and all build files; workflow; SourceInfo, SourceConfig, registry, connector factories/profiles; KSP annotation/factory generation; all engine-test code; deterministic source-suite entry points and manifests; shared MangaReader/Madara/network/URL/response/date paths; MangaSusuku parser and four captured fixture bodies; metadata consumers; prior hotfix notes. All 1,448 Java/Kotlin source files scanned for registrations, placeholder corruption and merge-conflict markers; this structural scan is not functional coverage of every parser.

## Baseline commands executed before corrective edits

1. Official Gradle wrapper :yomi-engine:engineSelfTest --no-daemon: **PASS**, 3,859 assertions, 13/13 captured workflows. MangaSusuku catalogue non-empty, 12 chapters, 33 reading pages. Registration: 1,255 upstream enum entries / 1,255 adapters; all constructors/domain/sort checks passed.
2. Official wrapper :app:assembleDebug --no-daemon: **PASS**, Java/Kotlin compilation and APK assembly successful.
3. Existing :source-engine:check :yomi-parsers:check :yomi-parser-processor:check :yomi-engine:test :app:assembleDebugAndroidTest: **PASS**. Parser/processor have no separate test sources; their check tasks are not claimed to be full parser fixtures.

Local wrapper uses the official cached Gradle 8.9 distribution, existing workspace Java 17 and SDK35; an external local Maven mirror supplies the same R8 coordinate. No project repository/dependency change and no task exclusion. This is not a GitHub-hosted workflow run.

## Confirmed defects and evidence

1. **Content-type metadata is structurally present but never populated.** SourceInfo has exactly one public field, constructor assignment, builder field and builder method. YomiEngine.register does not call that builder method. SourceConfig.load does not read an optional contentType asset field. All 314 current asset declarations omit it. UI type filters/subtitles therefore cannot work correctly even though Java compiles. Fix: populate authoritative generated enum type at bridge registration; preserve optional asset metadata in loader; test every enum entry and Java builder/null behavior.
2. **Fixture transport matches nearly any request to catalogue HTML.** Engine self-test only distinguishes chapter and detail paths; all other host/path/method combinations return catalogue HTML. Wrong domains/paths can pass. It ignores actual expected capture identity by falling back to the first manga/last chapter. Fix: explicit source-specific allowed route checks, reject unhandled URLs, require expected manga/chapter capture IDs, save diagnostics before the final failure. Keep existing assertions and real fixtures intact.
3. **MangaSusuku recorded count discrepancy.** index.json says cards=40, but actual DOM has exactly 20 .bsx manga cards, 20 unique valid same-origin anchors and 20 cover images. All three selectors (.postbody .listupd .bs .bsx, .postbody .listupd .bsx, .listupd .bsx) select the same 20 nodes in this ZIP. Details contain 12 chapter nodes; reader declares 33 images. Existing Java regression also reports cards=20. Do not change the fixture or the index's 40; report both the actual unique-card count and retained recorded metadata. The historical mangasusuku catalogue failure is **not reproduced** with this uploaded source, so the cause of that older failure cannot be asserted from these passing results.
4. **Parser registration swallows initialization exceptions.** Catch-and-continue yields only a count discrepancy with no named source diagnostic. Fix: add registry problem with parser identity and exception type; keep all source registrations and assert an empty initialization-problem list in tests.
5. **Workflow obscures stage outcomes/loses failure evidence.** One job and a single compound Gradle step has no separate validation/build outcomes; normal step success gating prevents artifact/report steps after a failure. It has no needs/matrix/concurrency and no cancel-in-progress configuration: supplied YAML does NOT prove cancellations were caused by configuration. Fix: separate validation and build jobs without cross-job prerequisites, both required for overall success; explicit task steps, bash pipefail logs, always-upload diagnostics and success-only APK upload. No tests disabled/continue-on-error. Trigger main push and pull_request/workflow_dispatch; retain full validation.
6. **Historical registration report stale.** docs/yomi-source-catalogue.json lists 1,256 entries including MAIDSECRET, but supplied source contains 1,255 annotations and no MAIDSECRET implementation. No existing source is removed in this repair. Report current compiled registration and preserve historical catalogue as provenance; do not invent a missing parser/domain implementation.
7. **Dormant unrelated packed-script fallback is corrupt.** ManhwaBreakup.unpackScript contains literal KATEX_INLINE_OPEN/CLOSE placeholders instead of regex parentheses; current supplied reader still has 21 direct image URLs and its fixture path passes. A complete scrambling reconstruction is not supported by current implementation (no corresponding redraw interceptor). Do not make a speculative one-line replacement that would add duplicate/unrenderable pages to the valid fixture. Record this unverified alternate rendering path as remaining work, not a green-source claim.

## GitHub evidence/access boundary

Anonymous GitHub repository page, REST repository, main commit, and actions-run endpoints return HTTP 404 for ihediphilips-hub/YOMI-Reader. Could be private/inaccessible or absent; cannot determine which. No authenticated repository capability supplied. Cannot read run/job cancellation logs, push/dispatch or retrieve an actual hosted artifact. GitHub Actions final acceptance must remain pending. Exported run logs or authenticated repository access are needed to confirm historical cancellation reasons and the new run. android-actions/setup-android v4 currently resolves to a real tag; it is not changed speculatively.

## Target files

- app/src/main/java/com/kage/reader/core/SourceConfig.java — optional metadata loading.
- yomi-engine/src/main/kotlin/com/kage/reader/yomi/bridge/YomiEngine.kt — enum content type/metadata preservation and initialization diagnostics only.
- yomi-engine/src/test/kotlin/com/kage/reader/yomi/bridge/YomiEngineSelfTest.kt — strengthen actual fixture routes/identity/metadata and failure evidence.
- yomi-engine/build.gradle — targeted additional regression tasks wired into existing check.
- source-engine/src/test/java/com/kage/reader/sources/YomiWaveTest.java — assert catalogue capture identity and audit retained 40 vs actual DOM count without replacing expected metadata.
- .github/workflows/android-apk.yml — explicit independent required jobs/stages/report collection.
- Add narrow regression tests and current audit/result documentation.

Preserve shared MangaReader selector, MangaSusuku selector/path/date settings, all fixture bytes and recorded index values, every existing parser/registration, UI/navigation, storage, network behavior, build tool/dependency versions and versionCode/name.
