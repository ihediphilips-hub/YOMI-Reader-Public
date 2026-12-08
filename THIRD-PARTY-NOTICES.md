# Third-party notices

Yomi incorporates KotatsuApp/kotatsu-parsers (GPL-3.0), retrieved 2026-11-28 from https://github.com/KotatsuApp/kotatsu-parsers . Original copyright and attribution remain with its authors.

Modifications: parser package relocated to com.kage.reader.yomi; processor/module names renamed; Android adapter, persistence, HTTP/session integration and asynchronous favicon cache added for Yomi. Combined distribution is provided under GPL-3.0; full corresponding application source and build instructions accompany this release. Other dependencies retain their respective licenses. Kotatsu branding is not used as the application name.


The `extension-runtime` source API is adapted from mihonapp/mihon commit `200ec95c0f7ef7316244fb7c1b61ea9a0ef99ed2`, Apache License 2.0. Its original license is included at `extension-runtime/LICENSE-UPSTREAM`; modifications and attribution are recorded in `extension-runtime/UPSTREAM.md`. Network adapters, private APK verification/loading, identity matching and Yomi model bridges are local modifications. This release is not an official Mihon or Keiyoushi product.

The recorded Keiyoushi index fixture contains official public repository metadata captured for parser tests; actual third-party extension APKs are not bundled in this source distribution. Extension authors retain their licenses and copyrights. Runtime dependencies (including RxJava, Injekt, OkHttp, kotlinx libraries and Android APK signature verification) retain their respective upstream licenses.

0.7.18 adds OkHttp Brotli/Zstandard and kotlinx-serialization-json-okio runtime dependencies under their upstream licenses. Catalogue test fixtures retain selected public AchyManga card markup solely for parser regression testing; series and artwork remain with their respective rights holders. Third-party extension executable code is not bundled.
