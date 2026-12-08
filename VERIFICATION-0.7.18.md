# Verification — 0.7.18 / code 38

## What was established

The screenshot contains no diagnostic error text: the UI discarded the supplied message and rendered only the chibi and Retry. An empty state alone does not prove CAPTCHA.

The official AchyManga 1.6.1 APK (extension API 1.6, package eu.kanade.tachiyomi.extension.all.achymanga, version code 106001) was inspected directly. Its entry class is keiyoushi.source.Generated. APK SHA-256: ba06f509584a9a44d8e5d7e3bf9d577a65f49e98ead5322a281cefaaefea230e. Verified official signer: 9add655a78e96c4ec7a53ef89dccb557cb5d767489fac5e785d671a5a75d4da2. The third-party APK is not included in the source archive.

Its embedded KeiSource client checks for the three named application interceptors before creating its HTTP client. The previous NetworkHelper provided a bare client. Thus this is a definite pre-request host-runtime failure, independent of website availability. The APK also references compression and JSON/Okio libraries absent from 0.7.17 and requests Application from Injekt for filter caching; the old host registered only Context.

Static DEX comparison against the actual delivered 0.7.17 host found 16 missing library type/member references. The actual new Standard and Preview APKs both pass the same audit: 306 external library member references checked, zero missing. The audit checks definitions, inherited members and signatures, not just strings. It is not execution of the extension.

Public website catalogue endpoints returned HTTP 200 during this session. The same upstream catalogue selectors found 13 Spanish and 3 English non-novel title cards. Only catalogue card nodes are retained in test fixtures. Browser/server availability is not proof of the Android HTTP path.

## Tests/builds completed

- Standard build plus app, source-engine, extension-runtime, database and yomi-engine checks: passed.
- Preview build and updated Android instrumentation APK assembly: passed. Instrumentation was NOT executed.
- Extension runtime: 11 JVM unit tests per debug/release test variant, all passed. Tests include old-client failure before HTTP, new host contract, Application/JSON registration, gzip and Brotli response decoding, header preservation, recorded AchyManga selectors, explicit challenge handling and preserved HTTP 503, cancellation, identifier translation, missing-runtime classification and plain 403 handling.
- Actual official extension APK signature, wrong signer and tampering regressions: three per app debug/release variant, passed without skips.
- Five production plugin source listing/identity tests passed, including the existing website/language replacement behavior. Relevant 0.7.17 listing, replacement and plugin details source files are byte-identical to the prior source archive.
- Both final APKs reopened: expected package IDs, versionName 0.7.18, versionCode 38 and matching prior signing certificate verified. Both contain Zstandard native libraries for armeabi-v7a, arm64-v8a, x86 and x86_64.

## Not verified

No Android device or emulator was connected. The official installed extension was NOT executed here. The unit tests use production host networking with local responses and upstream selectors; they do not emulate DexClassLoader, Android WebView, native Zstandard execution or AchyManga image descrambling. Zero missing static ABI references does not prove end-to-end operation. Final error-message UI was not screenshot-verified.

## Device acceptance

1. Back up the populated 0.7.17 app, then update Standard over Standard or Preview over Preview without uninstalling/clearing data.
2. Leave the installed AchyManga plugin in place. Force-stop/reopen if needed to reload the runtime. Open Popular for the installed language and check it returns titles; test Latest and Search.
3. Open details, chapters, several pages and covers; check descrambled pages visually and test a download/cancellation.
4. Check the existing plugin detail entry points and single-row website/language replacement. Verify library/history/progress/pins remain.
5. If anything fails, capture the now-visible short error message and the selected language/plugin version. Do not infer CAPTCHA from Retry alone.
