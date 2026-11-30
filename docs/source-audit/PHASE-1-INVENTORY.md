# YOMI Reader Source Audit — Phase 1 Inventory

**Audit date:** 2026-11-30  
**Repository:** `ihediphilips-hub/YOMI-Reader-Public`  
**Inspected branch:** `ui/changes-1-3-b401ae6`  
**Inspected commit:** `7c6ab9f0ce8abf969a7c48b319a91c29ba97c4ec`  
**Audit branch:** `audit/phase-1-source-inventory`

## Scope and safety

This phase is a read-only architecture and inventory audit. No source entries, parser implementations, domains, connector profiles, or application behaviour were changed. No live source probes were performed. No source is recommended for deletion based only on this phase.

## Executive findings

YOMI has two related source systems:

1. A Java connector registry declared by `app/src/main/assets/sources.json`, with explicitly configured profiles in `connector-profiles.json`.
2. The Kotlin Yomi parser engine, whose parser catalogue is generated from annotated parser implementations and registered at startup.

These collections overlap and must not be added together as if every row were a distinct source.

## Inventory counts

| Collection | Records | Meaning |
|---|---:|---|
| `sources.json` | 314 | Declared application source records |
| `connector-profiles.json` | 73 | Explicit profiles for the Java connector factory |
| `default-repository.json` | 14 | Bundled repository definitions; not 14 automatically installed connectors |
| `docs/yomi-source-catalogue.json` | 1,256 | Checked-in generated/import catalogue snapshot |
| Current generated parser catalogue in CI | 1,255 | Actual parser enum entries and runtime registrations verified by CI |

### Bundled source declarations

- 314 records; 314 unique IDs.
- 313 unique base URLs; `brainrotcomics.com` occurs twice under different source IDs.
- 73 records have a non-empty `engine`; 241 have a blank `engine`.
- All 73 profile IDs exist in `sources.json`, and each profile type matches its source declaration's engine.
- 52 records have the legacy `status: "working"` field.
- 20 records have `verified: true`.
- No record currently has `unsupported: true`.
- Research-status values are mixed: 84 `UNAVAILABLE`, 63 `BLOCKED`, 61 `NOT_YET_RESEARCHED`, 36 `FIXTURE_BACKED_DEVICE_UNVERIFIED`, 26 `PARTIALLY_SUPPORTED`, 11 `PARTIALLY_VERIFIED`, 7 `WORKING`, 5 `RESEARCH_COMPLETED_IMPLEMENTATION_PENDING`, plus smaller categories. The legacy `status`, `verified`, and `researchStatus` fields are not interchangeable.

### Java connector profiles

There are 73 profile records across 10 factory types:

- `madara`: 51
- `mangastream`: 14
- `dynasty`, `mangadventure`, `mangadex`, `mangapill`, `mgeko`, `tcb`, `toongod`, `webtoon`: one each

The Java `ConnectorFactory` has a constructor for each of these 10 types. Separately, user-added repository definitions are restricted by `RepositoryIndex.ENGINES` to `madara` and `mangastream`. These are different mechanisms and should not be conflated.

The bundled default repository contains 14 entries, all using the Madara engine. `PluginManager.loadInstalled()` loads saved installed plugins; the bundled JSON is parsed as a built-in repository definition and is not evidence that all 14 entries are independently installed or live.

### Upstream Yomi parser catalogue

The checked-in catalogue has 1,256 rows, 1,256 unique source IDs, 1,191 unique domain strings, 374 `broken: "true"` rows and 882 `broken: "false"` rows. The `broken` values in this JSON are strings, not JSON booleans.

The latest successful CI validation for the inspected commit generated and registered **1,255** parser entries, with 1,190 unique domain strings: 374 marked broken and 881 not marked broken. The checked-in catalogue is not simply one extra row: the 1,256-row snapshot has 11 source IDs absent from the current runtime map, while the runtime map has 10 source IDs absent from the snapshot. Parser identity comparison shows 1,249 parser IDs in common, seven static parser IDs no longer generated, and six current parser IDs not represented in the static snapshot. Four parser IDs remain present but now map to different source IDs. This is identity/catalogue drift, not a reason to delete or merge entries automatically.

The upstream `@Broken` annotation explicitly means “mark this parser as broken instead of removing it.” It is an upstream parser-maintenance flag, not proof that a domain is permanently dead or that a normal user cannot access it.

## Startup and registration flow

The inspected `KageApp.onCreate()` sequence is:

1. `SourceConfig.load()` reads the 314 declarations from `sources.json`.
2. `Connectors.registerAll()` loads the 73 connector profiles and registers matching, supported Java connectors.
3. `YomiEngine.register()` iterates the generated upstream parser enum, constructs parser adapters, maps them to existing source IDs by parser-name/domain matching where possible, and otherwise assigns IDs of the form `yomi_<parser>`.
4. Repository-installed plugins are loaded.
5. Browser sessions are created and connected to the HTTP and image clients.

The CI self-test, using the 314 source declarations, reports:

- `upstreamCatalogue=1255`
- `registered=1255`
- `MERGED_SOURCE_COUNT=1332`
- 4,046 Yomi engine checks passed
- 13 of 13 captured source workflows passed against recorded fixtures
- Android device testing: **not performed**

The merged count implies 237 parser IDs reuse an existing declared source ID: 314 + 1,255 - 1,332 = 237.

The generated CI source map contains 1,255 unique source IDs. Comparing it with the 73 configured profile IDs shows that 65 profile IDs also occur in the parser source map; eight do not:

`apcomics`, `hm2d`, `inventariooculto`, `manga3asq`, `rizzfables`, `tcbscans`, `tiamanhwa`, `yakshacomics`.

Because production startup registers Java connectors before Yomi parser adapters, the 65 overlapping IDs are candidates for replacement by Yomi adapters with the same IDs. The other eight profile IDs are not present in the generated parser map and are expected to retain their Java connector. This is a code-and-CI-artifact inference, not a test of the complete Android startup path.

**Important test limitation:** the CI `YomiEngineSelfTest` builds a registry from `sources.json` declarations but does not call `Connectors.registerAll()` first. Its `legacyRetained=0` result therefore does not prove that production startup removes all Java connectors. Do not use that value as a production connector count.

## Confirmed classification problem to address later

`YomiEngine.register()` registers parser adapters even when the upstream parser is marked broken, setting `researchStatus` to `UPSTREAM_BROKEN`. `SourceRegistry.statusOf()`, however, returns `WORKING` whenever a connector object exists, before checking research status.

The CI self-test visibly reports examples such as:

`UPSTREAM_BROKEN | WORKING | unsupported=false`

The source list UI uses `statusOf() == WORKING` to show the pin/search control. The catalogue's `UPSTREAM_BROKEN` explanatory state is only used when there is no connector. Consequently, an upstream-broken parser can appear connector-available and pinnable even though its metadata says it is broken. “Connector registered” and “source currently works” need separate meanings.

The Yomi engine also replaces metadata for mapped source IDs with generated parser metadata. Its generic `IMPLEMENTED_DEVICE_UNVERIFIED` or `UPSTREAM_BROKEN` status can replace the original source record's more specific research status and note. This can obscure earlier evidence such as a confirmed outage, a 403 requiring manual WebView verification, or an unresolved domain migration. Provenance and prior audit evidence should be preserved during later reconciliation.

## Verification versus live availability

The successful CI run is useful evidence of compilation, parser construction, metadata mapping, and recorded-fixture behaviour. It is not a live availability audit:

- The 13 passing workflows use captured fixtures, not current live websites.
- CI reports `Android not tested`.
- Parser registration does not prove that catalogue, details, chapters, pages, image delivery, or authentication currently work on a device.
- A browser 403, Cloudflare challenge, DNS error, TLS error, timeout, 5xx response, parked domain, or upstream `@Broken` flag must remain distinct evidence categories.

The Yomi parser network layer already has browser-session/cookie handoff and explicit browser-required error handling. Later work should preserve normal user-completable WebView verification and must not attempt to bypass Cloudflare or other human checks.

## Phase 1 conclusions

1. The source audit scope is not simply “1,330 sources.” There are 314 Java source declarations and 1,255 currently generated upstream parser entries, with substantial ID overlap.
2. The checked-in 1,256-row catalogue is one row ahead of the current generated parser catalogue. Reconcile this before using the static file as the canonical count.
3. All 73 Java profile records are structurally matched to source declarations; 65 profile IDs also appear in the current parser source map, while eight do not.
4. The current CI validates all 1,255 parser registrations and 13 fixture workflows, but does not establish current live availability or Android end-to-end behaviour.
5. The current `SourceStatus.WORKING` value means that a connector object is registered (as its enum comment states); it is not a live-availability result. The source list uses it to enable pinning/search, while `CatalogScreen` shows its unavailable/research explanation only when no connector exists. Since Yomi adapters are registered even when the upstream parser is marked broken, that marker and the original research evidence can be hidden in the normal catalogue experience. This is a status/provenance presentation gap, not proof that every upstream-broken site is offline; later work should expose implementation state, upstream maintenance flags, and live verification evidence separately.
6. No source should be removed based on the current inventory alone.

## Device verification gate (implementation update)

The app availability gate now requires all of the following: a registered connector, `verified=true`, `deviceVerified=true`, `researchStatus=WORKING`, and POPULAR, DETAILS, CHAPTERS, and PAGES capabilities. `deviceVerified` defaults to false when absent from `sources.json`; fixture-backed or desktop/browser evidence cannot silently promote a source into the user-facing app. The seven metadata candidates listed above still explicitly state that Android device verification is pending, so they remain hidden until their complete on-device workflows are verified and the field is deliberately set true. This is a conservative safety gate, not a claim that those sites are broken.

## Recommended next phases

### Phase 2 — Reconcile identity and audit metadata

- Compare the checked-in catalogue with the generated 1,255-entry source map and identify the one stale catalogue row.
- Produce one canonical crosswalk containing parser ID, source ID, domain/host, language/content type, Java profile ID/type, and provenance.
- Preserve original research status and notes when parser metadata is merged.
- Separate implementation/registration state from live availability and manual-verification state.
- Do not change source domains or remove entries in this phase without evidence.

### Phase 3 — Evidence-based live verification

Test sources in controlled batches and record timestamp, network result, redirects, final host, HTTP status, challenge type, and whether a normal manual WebView session can complete verification. Recheck transient DNS/TLS/timeouts. Use first-party site announcements or official redirects for domain migrations. Never classify a source as dead from one failed probe.

### Phase 4 — Repairs and retirement decisions

Repair only confirmed implementation/domain problems. Preserve sources that work after normal human verification. Retire or remove an entry only after repeated checks, first-party migration/closure evidence, and a reference/ID-impact review. Keep a reversible change log.

### Phase 5 — Regression and delivery

Add tests for status/provenance handling, source mapping, verification-session reuse, and repaired parsers. Run source-engine, parser, engine, and Android build validation through GitHub Actions. Deliver changes on a separate branch and review them before merging.

## Evidence references

- Inspected commit: https://github.com/ihediphilips-hub/YOMI-Reader-Public/commit/7c6ab9f0ce8abf969a7c48b319a91c29ba97c4ec
- Successful GitHub Actions run: https://github.com/ihediphilips-hub/YOMI-Reader-Public/actions/runs/46403694880
- Startup order: `app/src/main/java/com/kage/reader/KageApp.java`
- Source declarations: `app/src/main/java/com/kage/reader/core/SourceConfig.java`
- Java profile registration: `app/src/main/java/com/kage/reader/core/Connectors.java`
- Parser registration and ID mapping: `yomi-engine/src/main/kotlin/com/kage/reader/yomi/bridge/YomiEngine.kt`
- Runtime status semantics: `source-engine/src/main/java/com/kage/reader/sources/SourceRegistry.java`
- Upstream broken marker: `yomi-parsers/src/main/kotlin/com/kage/reader/yomi/parsers/Broken.kt`
- Static catalogue: `docs/yomi-source-catalogue.json`
- Static import audit: `docs/yomi-import-audit.json`



## Manual verification implementation details

The current Android verification flow is deliberately user-operated:

- `HttpClient` detects challenge responses and can request an interactive verification session only for an eligible user-initiated request.
- `VerificationActivity` opens the actual source URL in a WebView using the installed WebView user agent. It does not automate CAPTCHA interaction, inject challenge-solving scripts, or ignore TLS errors. Navigation outside the registered source host group is blocked.
- Completion requires a stable non-challenge WebView page and a second request through YOMI's own HTTP stack. For reader-page URLs, the check accepts a valid image response instead of requiring HTML.
- `BrowserSessions` shares WebView cookies with the HTTP/image clients for registered source and returned CDN hosts. The Yomi engine self-test includes a browser-cookie-to-CDN test.
- Persisted `cf_clearance` cookies are deliberately cleared once per source on first use in an app process. Manual verification is then remembered process-locally. The current code permits at most one interactive challenge per source per process; if clearance expires after that verification, it does not reopen the browser during that same process.

This is evidence that a normal manual verification path exists, not proof that every challenged source succeeds on Android. The one-challenge-per-process and clearance-expiry behaviour should be explicitly considered in later device testing. Do not weaken TLS validation, automate challenges, or treat a failed browser probe as proof that a source is dead.


## Phase 2 — Identity reconciliation findings (read-only)

The first CI-generated crosswalk was downloaded and inspected. It confirms:

- 314 declared Java source IDs.
- 1,255 runtime parser IDs.
- 1,332 merged declared/runtime IDs.
- 1,256 static catalogue IDs.
- 1,337 unique rows are present in the expanded complete crosswalk when catalogue-only IDs are retained (see the expanded CI addendum below).
- 237 declared IDs map to runtime parsers; 77 declared IDs do not.
- 65 of the 73 Java profile IDs also occur in the parser source map; eight do not.
- 28 declared source records have a declared base URL host different from the generated parser domain. This is a review queue, not proof of an error: some entries may be legitimate migrations, subdomains, aliases, or stale declarations.

### Static catalogue versus generated parser identity

The expanded CI crosswalk shows that only `MAIDSECRET` is static-only at the parser-ID level; there are no runtime-only parser IDs. Several entries previously counted as parser-ID mismatches are actually source-ID remappings. The ten runtime-only and eleven static-only figures below refer to source IDs, not parser IDs.

Examples of parser IDs that occur in both snapshots but use different source IDs (the expanded crosswalk reports additional remappings):

| Parser ID | Static source ID | Current runtime source ID | Parser domain |
|---|---|---|---|
| `RIZZCOMIC` | `rizzfables` | `rizzcomic` | `rizzfables.com` |
| `TOPMANHUA` | `manhuatop` | `topmanhua` | `manhuatop.org` |
| `ASURASCANS` | `asura` | `yomi_asurascans` | `asuracomic.net` |
| `AZORAMOON` | `azora` | `yomi_azoramoon` | `azoramoon.com` |

These differences are especially important because the existing declarations do not always use the same base URL as the parser domain. For example, the `rizzcomic` declaration points at `rizzcomic.com`, while its mapped parser uses `rizzfables.com`; `topmanhua` declares `mangatop.org`, while its parser uses `manhuatop.org`. The Asura and Azora entries also have prior research notes describing domain relationships. These are candidates for careful first-party domain and identity review, not automatic source merges.

The ten current runtime source IDs absent from the static catalogue are:

- `rizzcomic` — parser `RIZZCOMIC`, domain `rizzfables.com`, upstream marked broken.
- `topmanhua` — parser `TOPMANHUA`, domain `manhuatop.org`.
- `yomi_asurascans` — parser `ASURASCANS`, domain `asuracomic.net`.
- `yomi_azoramoon` — parser `AZORAMOON`, domain `azoramoon.com`.
- `yomi_mangarbic` — parser `MANGARBIC`, domain `lekmanga.net`, upstream marked broken.
- `yomi_mangareadco` — parser `MANGAREADCO`, domain `mangaread.co`.
- `yomi_mangazin` — parser `MANGAZIN`, domain `mangazin.org`.
- `yomi_manhwahentaito` — parser `MANHWAHENTAITO`, domain `manhwahentai.to`.
- `yomi_romantikmanga` — parser `ROMANTIKMANGA`, domain `webtoonhatti.club`.
- `yomi_xmanhwa` — parser `XMANHWA`, domain `www.manhwaden.com`.

### Identity and URL safety rules for the next audit pass

1. Keep every static-only, declared-only, runtime-only, and profile-only record in the crosswalk until its references and history have been checked.
2. Compare source IDs, parser IDs, declared URLs, profile hosts, static domains, and runtime parser domains independently. Never infer equivalence from a similar name alone.
3. Preserve bookmarks and reading history when investigating possible source ID changes. Any eventual migration needs an explicit alias/migration plan and reversible mapping.
4. Do not replace a declared URL merely because a parser uses another domain. Require a verified redirect, official site notice, or other first-party evidence.
5. Keep upstream `broken` metadata separate from live availability. It is not a live HTTP test.

The inventory generator has been updated to include static-only rows and to emit both declared and parser domains, static and runtime parser IDs, identity-presence classification, and domain-mismatch reports. The updated CI run must pass before its expanded artifact is treated as the current canonical crosswalk.


### First-party domain evidence reviewed during Phase 2

These are useful leads for the next repair phase. They do not authorize automatic source deletion or merging.

- **Asura Scans:** its own March 26, 2026 announcement says the site fully transitioned and moved back from `asuracomic.net` to `asurascans.com`, and that images moved to a CDN. The bundled `AsuraScansParser.kt` still hard-codes `asuracomic.net` and uses the older site's page/API structure. The domain is demonstrably stale; the parser may need a route/reader rewrite as well as a domain update. Official announcement: https://asurascans.com/announcement/project-asura-revival
- **Azora:** opening `https://azoramoon.com` redirects to `https://azorafly.com/`, whose live homepage identifies itself as Azora Manga and contains current catalogue content. The `AzoraMoon.kt` parser still hard-codes `azoramoon.com`, while the declared `azora` record already uses `azorafly.com`. This is a confirmed domain redirect, but the Madara parser's route compatibility still needs checking before changing the parser configuration. Evidence: https://azoramoon.com/ and https://azorafly.com/
- **RizzComic / RizzFables:** the current RizzComic parser is configured for `rizzfables.com` and marked `@Broken`. The RizzFables homepage is live. A Keiyoushi extension issue records the RizzComic domain change to RizzFables, but this is community-maintained evidence rather than a first-party migration announcement. The repository also has a separate `rizzfables` Java connector profile. Preserve both IDs while testing; do not merge or overwrite user history. Evidence: https://rizzfables.com/ and https://github.com/keiyoushi/extensions-source/issues/2590
- **ManhuaTop:** the parser is configured for `manhuatop.org`, and that domain currently serves a ManhuaTop catalogue. The declared `topmanhua` URL is `mangatop.org`, which did not load in the web check. No first-party redirect or migration notice connecting those two domains was established, so keep this as an unresolved mismatch. Evidence: https://manhuatop.org/ and https://wp.manhuatop.org/contact/

The Asura and Azora cases are strong parser-domain repair candidates. RizzComic and ManhuaTop remain identity/compatibility review cases. None has been modified yet, and web-page availability is not equivalent to successful YOMI catalogue, chapter, page, or image parsing.

## Phase 2 — Expanded CI crosswalk and persistence-safety addendum

The expanded inventory generator was validated by GitHub Actions run
https://github.com/ihediphilips-hub/YOMI-Reader-Public/actions/runs/46425186394
(commit `03ea5856ce71817c585fee41f7ef13288a9debb2`). Both required validation and
Android compilation jobs passed. The run's `Yomi-validation-46425186394-1`
artifact contains the canonical generated CSV, JSON crosswalk, and summary.

The generated summary resolves an earlier estimate in this report: the complete
crosswalk contains **1,337 unique source-ID rows**, not 1,343. The 1,332 merged
declared/runtime IDs are supplemented by five catalogue-only IDs. The arithmetic
is based on the union of IDs, not the sum of collection sizes:

- 314 declared source records.
- 1,255 runtime parser source IDs.
- 1,256 static catalogue source IDs.
- 1,332 unique IDs across declared sources and runtime parsers.
- 1,337 unique IDs after adding catalogue-only records.
- 11 static catalogue IDs have no same-ID runtime parser; six of those still
  exist in the declared-source collection, leaving five absent from both declared
  sources and runtime parser IDs.
- At the parser-ID level, 1,255 parser IDs are present in both static and runtime
  snapshots; only `MAIDSECRET` is static-only, and there are no runtime-only
  parser IDs. Several apparent parser/source mismatches are source-ID remaps,
  not missing parser implementations.
- 237 declared IDs map to runtime parsers; 77 do not.
- 65 of 73 connector-profile IDs occur in the runtime parser map; eight do not.
- 28 declared source records have a declared base URL host different from the
  generated parser domain. This remains a review queue, not proof of an error.

The generated artifact is authoritative for these counts. In particular, do not
interpret the older lists of seven static-only parser IDs and six runtime-only
parser IDs as current parser-ID counts; those were derived from an earlier,
less complete comparison. The ten runtime source IDs absent from the static
catalogue and eleven static catalogue source IDs absent from the runtime map
remain valid source-ID-level review queues.

### Reading-data key inspection

The local database model confirms that a manga is uniquely stored by
`(source_id, source_manga_id)`. Favourites, history, chapter progress,
bookmarks, and downloads reference the manga row's local numeric primary key.
Therefore:

1. Merely changing a parser's generated source ID can cause the same manga to be
   inserted as a second local manga record rather than reconnecting to the
   existing one. Existing favourites and reading data would remain attached to
   the old row and appear missing from the new source entry.
2. Updating the existing manga row's `source_id` can preserve its dependent
   records when there is no unique-key collision, because those records refer to
   its local primary key.
3. If the target `(source_id, source_manga_id)` already exists, migration needs
   an explicit duplicate-row reconciliation plan before any update. It must
   merge dependent records without losing bookmarks, progress, history,
   favourites, or downloads.
4. Source IDs are also persisted in the local `sources` table. Any migration
   must account for that row and for installed/pinned source references as well.

No database, source ID, parser domain, or user data was changed during this
inspection. This confirms that ID aliases and reversible migration must be
designed before attempting to consolidate Asura, Azora, RizzComic/RizzFables,
TopManhua, or any other apparent duplicate/migrated source.
