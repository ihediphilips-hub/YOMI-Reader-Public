# 0.7.16 (version code 36): experimental Keiyoushi compatibility

## Implemented
- Add Keiyoushi through the Repositories shortcut, `keiyoushi`, `keiyoushi/extensions`, or its official index link. Older official JSON index links are upgraded to `index.pb`.
- Read the current gzip-compressed protobuf index (embedded extension list, schema field 101; source field 8). Unsupported extension API versions are rejected rather than advertised as usable.
- Download API-1.6 APKs into app-private storage after an explicit executable-code trust confirmation. Verify APK integrity, repository certificate, package, version and API metadata before loading. APK files are read-only before dynamic loading. The official repository certificate is pinned; changes fail closed.
- Website path + language identity reuses the existing source ID. Display names alone never merge sources. Ambiguous existing matches are rejected instead of creating another source. Another installed plugin cannot silently take over that identity.
- Updates keep the saved canonical ID and identifier style; failed registration/save restores the active connector and previous replacement mapping. Updates with a different signing key or lower version code are rejected.
- Browsing uses the extension; legacy opaque manga/chapter IDs retain the original connector instead of guessing a destructive migration. Path-style generic IDs retain their format. Uninstall restores the original connector when available.
- Extension catalogue, details, chapter/page models, cancellation and HTTP challenge errors bridge to Yomi. Known extension image URLs use its HTTP client and headers; existing parser images retain their original path when identifiable.
- Added recorded-index, identity, signature-tampering, legacy-routing and runtime-adapter regressions. Fixed validation that incorrectly required v1 signatures from v2/v3-signed Android-26 extensions.

## Data and upgrade expectations
Install the standard APK over the previously delivered standard APK, or Preview over Preview. Both packages retain their existing application ID and debug signing certificate; version code rises from 35 to 36. Do not uninstall or clear app storage. Keep a backup before testing.

Matching a source does not rewrite library/history/progress tables. Source metadata updates retain existing enabled/pinned state. Old opaque identifiers are not converted to new extension identifiers, so existing titles may continue to depend on the old connector. This preserves records but is not a guarantee that a broken original website will become readable.

## Explicit limitations
This is an experimental compatibility implementation, NOT demonstrated full Mihon/Keiyoushi support. No Android device/emulator installation, actual APK class loading, production browsing, image rendering, UI interaction, or populated-library upgrade test was run. Passing recorded/JVM checks and successful APK builds do not prove those workflows.

Extensions require Android 8/API 26 or newer; built-in reader support remains API 23. Not every API-1.6 extension is compatible: optional host services such as JavaScriptEngine/AppInfo, helper injection, settings screens, activity callbacks and newer library APIs are not comprehensively implemented. Unsupported linkage is reported rather than treated as successful loading. Cloudflare/CAPTCHA still needs ordinary authorized user verification; there is no bypass.

Only embedded-list protobuf indexes and existing Yomi JSON repositories are supported. Website/domain changes need explicit mapping; unknown language and ambiguous existing identities are not guessed. Image URL provenance is in memory, so covers restored after restart can fall back to the original parser until details/page loading identifies them. Plugins run inside Yomi with its permissions; signature verification establishes integrity and identity, not a security sandbox. Refreshing an index alone does not execute its APKs.
