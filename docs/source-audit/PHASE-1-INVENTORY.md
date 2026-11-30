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

The latest successful CI validation for the inspected commit generated and registered **1,255** parser entries, with 1,190 unique domain strings: 374 marked broken and 881 not marked broken. The checked-in catalogue and `docs/yomi-import-audit.json` therefore appear stale by one non-broken parser row. The exact extra row has not yet been identified.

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
5. The current status model conflates connector registration with working availability and can hide upstream-broken or previously researched states.
6. No source should be removed based on the current inventory alone.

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
