# Yomi 0.6.3 — source, reader and browser-verification hotfix

This update hardens the full upstream parser bridge and the source-to-reader path. Random discovery now searches registered, non-upstream-broken catalogue sources independently of the pinned feed/search list and skips empty or failing sources. Chapter loading cancels stale chapter requests. The upstream parser HTTP bridge now recognizes Cloudflare's `cf-mitigated: challenge` response and opens the website's own in-app verification page for an idempotent GET; it retries that GET once after user approval. POST requests are never automatically replayed. The verification screen is a minimal full-screen `Just a moment...` browser view, and the session probe supports both catalogue HTML and chapter-image responses.

Cloudflare verification remains website-controlled: the user must complete any human checkbox/challenge. Some websites reject embedded WebViews or native HTTP clients, and upstream-broken or structurally changed sources still require individual fixes. Registering all 1,256 parser adapters does not certify that all 1,256 live sites work.

Build and test with Java 17, Android SDK 35 and Gradle 8.9:

```sh
./gradlew --no-daemon --console=plain :source-engine:check :yomi-engine:check :app:assembleDebug :app:assembleDebugAndroidTest
```

Version code 17. Existing database and application identity are preserved. A fresh debug build may have a different signing key; do not uninstall an installed app or clear its data to resolve a signature mismatch. Device verification is still required for actual Cloudflare behavior and live source reading.

---

# Yomi 0.6.2 — targeted UI refinement

Incremental changes on the complete 0.6.1 source; native Android UI only, no replacement application or backend rewrite. Library / Updates / History / Browser / More remain in the same order and route to the original screens. Existing Yomi name, logos, themes, source definitions, database and reader service paths are retained.

Start here: [audit and scoped reference plan](docs/UI-UX-v0.6.2/01-audit-and-reference-plan.md), [screen explanations](docs/UI-UX-v0.6.2/02-screen-changes.md), [verification and limitations](docs/UI-UX-v0.6.2/03-verification.md), and [changed-file inventory](docs/UI-UX-v0.6.2/04-modified-files.md). Full change patch and hashes accompany the delivery. Build with Java 17, Android SDK 35 and the existing Gradle wrapper. Run the existing source/engine checks, build both APKs, then run instrumentation on your test device.

**Upgrade safety:** compare the APK signing certificate to your installed build. 0.6.0 and 0.6.1 previously delivered APKs have different debug certificates. Do not uninstall or clear app data to solve a mismatch; rebuild with your installed version's original key. VersionCode is 16. This ZIP contains no keystore. CI creates its own ephemeral debug certificate and is not automatically an in-place upgrade.

Offline downloads are still not implemented; no fake download dialog was added. Settings search and saved search suggestions do not exist in the baseline. Device tests and UI render checks must not be inferred from a successful compile. Historical notes below describe earlier versions, not the current run.

---

# Yomi 0.6.1 — Browse layout update

Version code 15. Source logos are 72 × 72 dp, images fill their rounded boxes, and the Browse title/search/filters scroll with the source grid. Bottom navigation stays fixed.

**Signing warning:** the delivered 0.6.1 debug APK does not share the 0.6.0 certificate. Do not uninstall your existing app; rebuild the source with your installed app's signing key for a data-preserving update.

Build and source-level checks passed; device layout/scroll tests compiled but were not run. See `docs/Yomi-v0.6.1-browse-layout-notes.md` for current status.

## Underlying 0.6.0 engine documentation (historical release/signature details)

# Yomi 0.6.0 — full parser-engine integration

Android manga reader. Application ID: `com.kage.reader`. Display name: **Yomi**. Version code: **14**. GPL-3.0; see LICENSE and THIRD-PARTY-NOTICES.md.

## What is included

- All **1,341 Kotlin parser files** from the imported KotatsuApp/kotatsu-parsers snapshot. No parser files omitted. The namespace is `com.kage.reader.yomi`.
- `yomi-parser-processor`: renamed source processor that generates the catalogue and parser factories.
- `yomi-parsers`: complete parser/model/filter/favicon implementation, not a profile table.
- `yomi-engine`: bridge into the existing reader, model persistence, cancellation, HTTP error mapping and source-aware image requests.
- **1,256 generated catalogue entries; 1,256 registered adapters**, including **374 marked broken by upstream**. Registration does not establish live availability. See `docs/yomi-source-catalogue.json` and `docs/yomi-import-audit.json`.
- Android platform adapter for parser JavaScript evaluation and image redraw operations. These paths compile but were not device-tested.
- Existing application package, database and reader UI retained. Upstream entries matched to legacy IDs where possible. This is not evidence of an installed database migration.
- Upstream favicon discovery, existing bundled branding and an asynchronous on-device logo cache: four dedicated workers, a ten-second work budget, 24-hour negative cache, cancellation and callback-based placeholder removal. There is no bundled/verified logo for every site; blocked sites and unsupported image formats may retain a letter placeholder.

## Build

Use JDK 17, Android SDK platform 35, build-tools 35.0.0 and the included Gradle 8.9 wrapper. Internet access is required to download dependencies on a fresh machine. Kotlin/KSP 2.2.10; AGP 8.7.3; D8/R8 overridden to 8.10.21 for Kotlin 2.2 metadata compatibility.

```sh
chmod +x gradlew
./gradlew --no-daemon --console=plain :source-engine:check :yomi-engine:check :app:assembleDebug :app:assembleDebugAndroidTest
```

App APK: `app/build/outputs/apk/debug/app-debug.apk`.

The delivered debug APK has the same signer as the previous 0.5.6 APK. A fresh build on another computer normally uses a different debug key. No private signing key is distributed. Do not uninstall an existing app to resolve a signer mismatch; first back up the library and obtain the appropriate signing setup.

## Verification, 2026-11-28

- Local app and instrumentation APK assembly: passed.
- Full upstream bridge self-test: **3,862 assertions; 13/13 captured catalogue → details → chapters → page-list workflows passed**.
- Every generated parser constructed; identities, configured domains and sort availability checked.
- Persisted manga/chapter models loaded by a new engine instance without a network request.
- Pre-cancelled and in-flight coroutine cancellation, HTTP/challenge mapping, source image header transport, internal header confinement and captured-HTML favicon discovery checked.
- Existing `source-engine:check` regression tasks passed. These do not establish the full bridge's live availability.
- No device/emulator, installed upgrade test, Android screenshots, GitHub Actions run or live audit of 1,256 sites was performed.
- Kotlin metadata D8 warnings resolved in the rebuilt APK. Deprecated Android API/Gradle warnings remain.

Only namespace relocation and a Madara anchor-selection compatibility fix differ from the imported upstream Kotlin parser files. GPL attribution to Kotatsu's authors is preserved; attribution is not app branding.

Older documents under `docs` and historical changelog entries describe previous versions and are not current release certification. `docs/Yomi-v0.6.0-verification.md` is the current report.
