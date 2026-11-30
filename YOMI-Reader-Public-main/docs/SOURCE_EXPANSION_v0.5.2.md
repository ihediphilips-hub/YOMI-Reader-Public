# YOMI v0.5.2 — measured source expansion

**Research/build date:** 2026-11-28. **Application:** `com.kage.reader`, version 0.5.2, versionCode 9.

## Result

This is a completed, limited expansion batch—not a claim that all 300 sources work. The original 28 connector profiles remain unchanged. Eleven existing declarations now have additional explicit connectors, bringing the configured total to **39 of 300**. **261 declarations still lack a connector.** No new site was counted merely because its homepage responded successfully.

The additions have recorded-response regressions and native-JVM public HTTP smoke evidence. All eleven passed a sampled series workflow: catalogue, details, chapter list, reader page extraction, and first-image HTTP retrieval/signature verification. This is **not Android device certification**, an exhaustive chapter audit, or a guarantee of future site availability. The source grid's existing “working” status means a connector is registered, not that every chapter is certified.

The v0.5.1 startup fix is preserved byte-for-byte in `MainActivity.java` and `Ui.java`. No existing UI Java or resources, database source, application ID, or storage schema changed. The APK uses the same debug signing certificate as the v0.5.1 APK.

## Implemented batch and measured limitations

Counts below describe one sampled live series per site. These are not whole-site catalogue totals. “Page 2” means the smoke test obtained a nonempty second catalogue page; no full multi-page traversal was certified.

| Source | Implementation | Sample chapters | Reader pages | Catalogue page 2 | Search | Latest |
|---|---|---:|---:|---|---|---|
| Manga3asq / العاشق | Explicit Madara profile, observed chapter AJAX; current host `3asq.online` | 50 | 17 | Not available in observed HTML | Disabled | Disabled |
| MangaCrazy | Explicit Madara profile and observed chapter AJAX | 116 | 17 | Pass | Disabled | Pass |
| Coven Scan | Explicit Madara profile and observed chapter AJAX | 19 | 7 | Pass | Disabled | Disabled |
| Euphoria Scan | Explicit Madara profile and observed chapter AJAX | 52 | 10 | Pass | Disabled | Disabled |
| ManhwaDen | Explicit Madara profile and observed chapter AJAX | 50 | 7 | Pass | Disabled | Pass |
| ManhwaTop | Explicit Madara profile and observed chapter AJAX | 3,869 | 12 | Pass | Disabled | Pass |
| TopManhua / MangaTop | Explicit Madara profile and observed chapter AJAX | 30 | 78 | Pass | Disabled | Pass |
| Tritinia Scans | Explicit Madara profile and observed chapter AJAX | 212 | 18 | Pass | Disabled | Pass |
| Türkçe Manga Oku | Explicit Madara profile and observed chapter AJAX | 305 | 20 | Pass | Disabled | Pass |
| Dynasty Scans | Independent HTML parser, full JSON reader-page list | 18 | 21 | Pass | Pass, series results only | Disabled |
| MangaDex | Independent read-only public JSON API connector | 96 | 35 | Pass | Pass | Pass |

### Important scope details

- **Manga3asq:** stores source paths under its existing identity; the current observed catalogue redirects from `3asq.org` to `3asq.online`. Only the observed catalogue is exposed. The sample's 50 chapter links are what the public response supplied; this does not imply a complete One Piece archive. The second-page smoke check is recorded as a failure/nonavailable operation, not silently counted as success.
- **Madara additions:** routes and chapter AJAX were captured from each site, including script evidence for the AJAX endpoint. Existing theme code was reused only after real workflow captures. Search forms did not yield verified results through this parser, so search remains disabled for these nine additions. Catalogue links are followed as provided; unobserved routes are not manufactured.
- **ManhwaTop:** the sampled chapter label was `Chapter 3862`, while its provided image path contained `chapter_3868`. The connector preserves the site's actual label/URL rather than inventing a correction. Image retrieval does not establish that those pages are semantically the right chapter.
- **TopManhua:** the sampled response exposed 30 chapter links even though its first displayed chapter was 145. No claim of archive completeness is made.
- **Dynasty:** the Browse catalogue is the site's alphabetical series directory, not a popularity ranking. Series with an empty hosted chapter list remain empty. Chapter order is oldest-first, matching the sampled source response. Reader extraction parses the site's complete JSON image list rather than returning only its single visible page. Search returns series only; chapter search and search-result pagination are not exposed. Latest is not falsely mapped to an alphabetical directory.
- **MangaDex:** English catalogue/chapter results; safe and suggestive catalogue ratings only. Explicit/pornographic catalogue ratings are not enabled. The connector excludes external publisher links, empty/unavailable chapters and chapters lacking scanlation-group credit. Credits are visible in chapter names and MangaDex credit is appended to series descriptions. Feed pagination is implemented with a clear error at the API's result limit; catalogue pagination is bounded to that limit. Saved chapter resumption validates chapter ownership and availability using the public chapter endpoint when needed.
- Some new sources and sample titles may contain mature material. The source count is a technical compatibility result, not a content recommendation or suitability rating.

## Candidates deliberately not enabled

### Previously pending declarations inspected in this batch

| Candidate | Decision | Evidence/reason |
|---|---|---|
| ApollComics | Remains unconfigured | Catalogue/details responded, but no usable chapter links were extracted; no invented chapter endpoint. |
| Seraphic Deviltry multilingual | Remains unconfigured | No usable chapter links in the captured detail response. |
| Sleepy Translations | Remains unconfigured | No usable chapter links in this capture. Older research had mistaken a Patreon promotional image for a reading page on a novel; that is insufficient comic-reader evidence. |
| Spanish Seraphic Deviltry | Remains unconfigured | The reader initially displayed one cover image and a preloaded multi-page list. The existing connector would return only the cover; full-page support was therefore withheld. The captured page also requests not sharing outside its site. |

Nine of the thirteen previously pending candidates examined were implemented. Two additional formerly unconfigured declarations—MangaDex and Dynasty—bring the batch to eleven. Other pending, blocked, unavailable or unknown declarations remain as before; this batch did not individually re-audit the entire remaining 261.

### Popular missing platforms checked

A homepage HTTP 200 is not proof that a reader connector works. Direct response evidence is in `POPULAR_CANDIDATES_v0.5.2.json`.

| Candidate | Observation | Decision |
|---|---|---|
| MangaBuddy | `mangabuddy.com` redirected to `comizy.io`; page title was COMIZY.io | Not implemented; the changed platform needs its own catalogue/chapter API evidence. Redirect alone does not establish mirror identity or compatibility. |
| MangaPark | `mangapark.net` redirected to `mangapark.me`, whose title indicated a resources/information landing page | Not implemented; landing page is not a usable manga catalogue. |
| ComicK | `comick.io` page said it had moved to `comick.dev`; tested `api.comick.dev/search` returned 404 | Not implemented; the old API route is not working and the new workflow is unverified. This is not a claim that ComicK itself is down. |
| MANGA Plus | Official homepage responded but is a JavaScript application shell | Not implemented; no verified reader API or unrestricted full-chapter workflow. |
| VIZ / Shonen Jump | Official catalogue page responded | Not implemented; catalogue availability does not justify claiming authenticated/subscription chapters are readable. |
| WEBTOON | Official mobile catalogue and a series detail page responded; no usable chapter links were observed in the sampled detail HTML | Not implemented; chapter/reader workflow still unverified. No locked/paid episode bypass. |
| MangaReader | Public homepage probe timed out | Not implemented; a timeout in this environment is not proof of permanent site failure. |
| MangaKakalot | Public homepage probe timed out | Not implemented; no verified workflow obtained. |

Search-result snippets about possible mirrors were treated only as leads. Low-quality directory/review pages were not accepted as authority for domain ownership or connector routes.

## Verification

### Recorded responses and synthetic negative tests

- **20,224 existing fixture assertions:** pass.
- **5,600 expansion assertions:** pass. Includes exact sampled titles, full observed chapter counts/order, page counts, first-image URLs, second-page identities, English title selection, group credits, source-owned identifiers, API error rejection, hosted/external chapter filtering and saved-chapter ownership validation.
- **38 existing correction checks:** pass.
- **25 browser/session simulations:** pass; these simulate consent/session behavior and do not certify real production challenges.
- **32 existing HTTP/registry checks:** pass.
- Existing 28 connector profiles are unchanged; all original 300 declaration IDs retain their ordering and identity.

### Live evidence

`LIVE_EXPANSION_v0.5.2.json` records **85 successful operation checks and one unavailable/failed second-catalogue-page check** across eleven sampled sources. It was obtained by the actual Java connector methods over public native HTTP, not from fixture replay. Fixture IDs only selected a series sample; its responses were retrieved live.

Image success means an HTTP response with a recognized JPEG/PNG/WebP signature. JPEG/PNG responses were also decoded where Java ImageIO supports them. WebP signature checks do not mean Java decoded the pixels. **No image was Android-decoded and no device reading session was executed.** Covers and only the first page image were fetched, not every extracted page.

### Build and update verification

- `:source-engine:check`, `:app:assembleDebug`, and `:app:assembleDebugAndroidTest` succeeded with Gradle 8.9, JDK 17 and Android SDK 35.
- Application APK metadata verified: `com.kage.reader`, 0.5.2, code 9, minSdk 23, targetSdk 35, label YOMI.
- APK signature verified using v1/v2; certificate SHA-256: `1c7db87c00f89dd9c3a07736d97d6945cfe81038b2b2df4003e6f6f0042bc499`.
- Embedded APK source metadata matches the final source tree, and both new independent connector classes are present in its DEX.
- Startup fix, existing app Java/resources, database source and existing Madara parser preserved. Instrumentation tests were compiled, **not run**. No emulator/device was available here. No new UI visual verification is claimed because the UI was not modified.
- No repository push, GitHub Actions execution or remote artifact download is claimed. This APK was assembled locally. GitHub's independently generated debug key may differ from the installed key.

## MangaDex usage obligations

The public API requires MangaDex credit, scanlation-group credit/removal-request compliance, and no ads or paid access to API-provided material. Those requirements remain applicable to anyone distributing a modified build. The connector adds credits; it does not automate processing group removal requests. Operators must honor those requests and must recheck the current policy before distribution. No CAPTCHA solving, challenge bypass, login bypass, certificate-validation weakening or paywall bypass was used.

A shared cancellable throttle spaces API requests by at least 300 ms and At-Home server requests by at least 1.6 seconds. HTTP 429 is surfaced as restricted, not solved or infinitely retried. This does not guarantee availability on shared IPs, because other users can consume the IP quota.

Official references:
1. [MangaDex API documentation and acceptable usage](https://api.mangadex.org/).
2. [MangaDex limitations and requirements](https://api.mangadex.org/docs/2-limitations/): general allowance approximately five requests/second per IP, and At-Home endpoint 40 requests/minute.
3. [Dynasty directory](https://dynasty-scans.com/series?view=cover) and [series search](https://dynasty-scans.com/search?q=love).

Documentation fetching through the web reader encountered browser verification, while ordinary public API JSON routes responded successfully. Official search-indexed documentation excerpts supplied policy context; the connector's workflow evidence came from actual successful JSON responses. No verification challenge was defeated.

## Installation and next device checks

Install the supplied **0.5.2 APK over v0.5.1**. **Do not uninstall or clear app data.** The application ID and local signing key match; Android should treat it as an update. Back up your library first if you want an additional safeguard.

On your phone:
1. Confirm startup and the same library/history/settings are present.
2. Open Browse and confirm the configured connector count is 39.
3. Try MangaDex and Dynasty: browse, search, open a series, select a chapter, scroll through several images, then close/reopen to test saved progress.
4. Try a new Madara source; note that most do not show Search because it is unverified. Manga3asq does not promise a second catalogue page.
5. If a source fails, send its name, series/chapter, exact error, and whether the site also works in your browser. Do not send account cookies or personal data.

## Evidence files in the source archive

- `docs/SOURCE_EXPANSION_v0.5.2.md` — this report.
- `docs/EXPANSION_EVIDENCE_v0.5.2.json` — route/status/timestamp/hash and sampled-count records.
- `docs/LIVE_EXPANSION_v0.5.2.json` — Java native-HTTP smoke results.
- `docs/POPULAR_CANDIDATES_v0.5.2.json` — extra platform observations.
- `source-engine/src/test/resources/expansion/` — recorded parser inputs and expected metadata.
- `ExpansionSelfTest.java` and `ExpansionLiveCheck.java` — reproducible recorded/live checks.

Recorded fixtures are test data, not independently rendered websites. Prior reports remain in the source tree as historical evidence; this report and the final connector-profile file define the current expansion scope.
