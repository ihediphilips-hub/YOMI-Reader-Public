# Verification — 0.7.19 / code 39

## User-reported failures

Aethon Webcomics catalogue displays “Extension runtime unavailable. Update Yomi.” AllManga's Solo Leveling screen displays its title/cover, but “Details unavailable: Extension runtime unavailable. Update Yomi.” A displayed title/cover is not proof that manga metadata or chapters loaded.

## Definite host problems identified

The 0.7.18 final APK desugared default interface implementations into D8 companion classes. Official independently built extension APKs were not processed with the host, so their classes cannot inherit these host-only rewrites. For Aethon, the expanded final-DEX audit detects ten unimplemented serializer typeParametersSerializers obligations and its source-preferences obligation in the old host. Earlier symbol-only auditing incorrectly passed this APK. Both 0.7.19 APKs retain actual interface defaults and pass these same obligations.

AllManga calls Job.cancel$default, and MangaFire additionally calls BuildersKt.runBlockingK$default. These references are missing from 0.7.18. The new coroutine version and final build configuration preserve both. MangaDex also requires AppInfo, now provided.

## Completed checks

- Standard APK assembly, app debug unit tests and extension-runtime check: passed.
- Preview APK assembly and instrumentation APK assembly: passed. Instrumentation was NOT run.
- App check and database check: passed.
- Extension runtime: 13 JVM tests per debug/release variant, all passed with no skips. Includes API signatures, JVM interface defaults, HTTP/compression, error classification, identifiers and cancellation. JVM default checks alone are not proof of final DEX compatibility.
- Source repository and extension compatibility checks passed: 14,103 assertions across 2,817 captured API-1.6 source entries. These check repository metadata, not execution of those plugins.
- Existing source listing unit tests have no failures; listing, replacement, plugin-detail UI and database source files are byte-identical to the 0.7.18 source archive.
- Final Standard and Preview APKs each pass extended static DEX checks for ten official extension APKs: Aethon Webcomics, AllManga, AchyManga, Asura Scans, Asuratoons (unoriginal), Comic Asura, MangaDex, MangaFire, MangaKatana and MangaPill. Checks cover referenced library symbols and inherited abstract-method obligations. Audit results and extension SHA-256 values are included in tests/plugin-runtime/verification-0.7.19.json.
- Negative regression: the same extended Aethon check correctly fails against the delivered 0.7.18 APK with 11 inheritance failures.
- Final APK signatures verified; signing certificate matches 0.7.18. Package IDs remain com.yomi.reader and com.yomi.reader.preview. Both report versionName 0.7.19, versionCode 39 and minSdk 26.

## Limits and unsuccessful experiment

No Android device/emulator catalogue or details execution was performed. Static auditing is not end-to-end operation and does not establish that all plugins work. It does not validate website changes, account access, anti-bot handling, native execution, images or page descrambling.

An optional JVM experiment using a DEX-to-JAR conversion of Aethon's actual APK failed Java verification due to missing stack-map frames in the converted JAR. It was not used as acceptance evidence; JVM verification was not disabled. The final tests check host API contracts, and the actual unmodified APKs are audited statically. Third-party APKs/JARs are not included in this archive.

The screen layout is unchanged and was not rendered/device-verified in this update.

## Device acceptance

1. Requires Android 8 or newer. Back up the populated app, then install over the matching Standard/Preview variant without uninstalling or clearing data.
2. Force-stop and reopen so the new process loads the updated runtime. Leave installed plugins in place.
3. Test Aethon Popular, Latest and Search; test AllManga Solo Leveling details, chapters and several reading pages.
4. Check other installed plugins at catalogue, details, chapters and reading stages; test covers and one download/cancellation.
5. Confirm library/history/progress, Sources replacement and both plugin-details entry points remain intact.
6. If a failure remains, send the source/plugin version, operation, selected language and visible error. The generic runtime message does not establish the exact missing member.
