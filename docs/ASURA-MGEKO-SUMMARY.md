# Asura Scans & Mgeko — Source Fix Summary

**Document type:** Source correction summary (documentation record)
**Date:** 2026-11-30
**Branch:** `main`
**Baseline:** `YOMI-Reader-Public-e192d7b0a71060c7bb21ea710e9d3bf341c5989a.zip`
**Baseline SHA-256:** `85b2aa9e39813fc93aca31261d97f85f62ada04d802829d864397e9a1dfbf69e`
**Related artifacts:** `docs/asura-mgeko-audit.json`, `docs/ASURA-MGEKO-FIX-REPORT.md`

---

## Executive summary

Two English sources were reported broken and are now corrected at the connector level:

| Source | ID before | ID after | Status before | Status after |
| --- | --- | --- | --- | --- |
| Asura Scans | `asura` (declared only, no connector) + orphan `yomi_asurascans` | `asura` | **Unavailable** — no engine, dead API host, retired page layout | **Available** — listing, details, chapters, reader pages, search, genre filters |
| Mgeko | `mgeko` | `mgeko` | **Partially broken** — pagination repeated page 1, search/filters returned a JS shell | **Available** — catalogue, paging, sorting, search, genre include/exclude, details, chapters, reader pages |

No sources were removed in this pass. Both are usable after the fixes, so the project's
"remove unavailable sources" rule did not apply to them.

The fixes are verified against the live sites over public HTTP. They are **not** yet verified by a
compiler, a JVM test run, an APK build, or a device — see [§6](#6-what-was-not-verified).

---

## 1. Scope and method

* Inspect the real source data (`sources.json`, `connector-profiles.json`, `yomi-source-catalogue.json`),
  the connector layer (`SourceRegistry`, `ConnectorFactory`, `Connectors`) and the parser layer
  (`yomi-parsers`, `YomiEngine`).
* Determine how a source becomes *working*: a declaration is only a listing; a source is usable only
  when a connector or Yomi parser is registered for its id.
* Probe each site with the parser's own request headers, then replay the extraction logic against the
  recorded responses (selectors, JSON paths, pagination, ordering).
* Distinguish a temporary outage from a persistent, app-side defect before changing anything.

---

## 2. Root causes

### 2.1 Asura Scans — unavailable for three independent reasons

1. **No connector.** `sources.json` declared `asura` with `engine: ""` and there is no matching
   profile in `connector-profiles.json`, so `Connectors.registerAll` skipped it. The entry was only
   ever shown as *planned*.
2. **Retired API host.** The parser called `https://gg.<domain>/api/series/filters`. `gg.asuracomic.net`
   no longer resolves (DNS failure), so genre loading failed outright.
3. **Retired page layout.** The parser expected the old Next.js site — `/series?page=N`,
   `div.grid > a[href]`, and reader images decoded from `self.__next_f.push(...)`. The site is now an
   Astro build: `/browse`, `/comics/<slug>`, `/comics/<slug>/chapter/<n>`.

A side effect: because the parser's domain (`asuracomic.net`) no longer matched the declared
`baseUrl` (`asurascans.com`), the engine registered a **second** source (`yomi_asurascans`) instead of
merging onto the existing `asura` entry — a duplicate, half-broken listing.

### 2.2 Mgeko — pages, search and filters silently wrong

1. **Pagination parameter ignored.** The connector paged with `/jumbo/manga/?page=N`. The site
   accepts the request but always serves page one, so page 2 returned the *same* 63 titles.
   The real parameter is `results`.
2. **Server-rendered browse removed.** `/browse-comics/?results=N` now returns a JavaScript shell
   (`Mgeko Browser`) with zero cards. Search (`/search/?search=`) is a shell too.
3. **Brittle details parsing.** Status and alternative-title blocks were read with `selectFirstOrThrow`,
   so a moved block threw and broke the whole details screen.

Series pages, all-chapters pages and reader pages were **not** broken and were left structurally
intact.

---

## 3. Changes

### 3.1 Code

| File | Change |
| --- | --- |
| `yomi-parsers/src/main/kotlin/.../site/en/AsuraScansParser.kt` | Rewritten for `asurascans.com`: `/browse` listing (`page`, `q`, `genres`, `order`), series pages (`h1`, `#description-text`, `#alt-titles`, `og:image`, genre links, chapter links), reader pages from the `ChapterReader` island `props.pages` array in reading order. Dead `gg.` filter API and Next.js tile decoding removed. Domain → `asurascans.com`. |
| `yomi-parsers/src/main/kotlin/.../site/en/MangaGeko.kt` | Catalogue now pages through `/browse-comics/data/?page=N` (JSON envelope with `results_html`, `num_pages`, `page`) plus `sort`, `q`, `include_genres`, `exclude_genres`; cards from `article.comic-card`; genre chips from `button.chip--include[data-value]`; details/chapters made tolerant of moved optional blocks; reader keeps `#chapter-reader img.mgr-page`. |
| `source-engine/src/main/java/.../sources/MgekoSource.java` | `updatesUrl()` uses `?results=N&filter=All`; "has more" detection accepts `results=`/`page=` links. |

### 3.2 Data and metadata

| File | Change |
| --- | --- |
| `app/src/main/assets/sources.json` | `asura`: name *Asura Scans*, `engine: yomi-parser`, capabilities POPULAR/LATEST/DETAILS/CHAPTERS/PAGES/SEARCH/FILTERS, current domain, honest Cloudflare note. `mgeko`: SEARCH + FILTERS added, note records the new data endpoint. |
| `docs/yomi-source-catalogue.json` | `asura` domain corrected to `asurascans.com`. |
| `yomi-engine/src/test/kotlin/.../YomiEngineSelfTest.kt` | Mapping expectation moved from `yomi_asurascans`/`asuracomic.net` to `asura`/`asurascans.com`, so the parser merges onto the declared id instead of creating a duplicate. |

### 3.3 Documentation

| File | Purpose |
| --- | --- |
| `docs/asura-mgeko-audit.json` | Machine-readable evidence: every probe, status code, byte count and extracted count. |
| `docs/ASURA-MGEKO-FIX-REPORT.md` | Detailed fix report (root cause, changes, evidence, limits). |
| `docs/ASURA-MGEKO-SUMMARY.md` | This summary. |

---

## 4. Behaviour after the fix

### Asura Scans

| Operation | Endpoint | Result |
| --- | --- | --- |
| Popular / Latest | `/browse?page=N&order=popular\|update` | 40 cards per page |
| Search | `/browse?q=<query>` | Matching series |
| Genre filter | `/browse?genres=<slug>` | 40 Action cards for `action` |
| Details | `/comics/<slug>-<token>` | Title, description, alt titles, cover, genres, author, status |
| Chapters | same page | Full chapter list, newest first |
| Reader pages | `/comics/<slug>/chapter/<n>` | `ChapterReader` props → ordered CDN WebP URLs |

### Mgeko

| Operation | Endpoint | Result |
| --- | --- | --- |
| Popular / Latest / Newest / Rating / A–Z | `/browse-comics/data/?page=N&sort=…` | 24 cards per page, `num_pages` respected |
| Search | `/browse-comics/data/?q=<query>` | 46 results / 2 pages for `necro` |
| Genre include / exclude | `/browse-comics/data/?include_genres=…&exclude_genres=…` | 4481 Action results / 187 pages |
| Details | `/manga/<slug>/` | Title, alt titles, description, status, genres, author |
| Chapters | `/manga/<slug>/all-chapters/` | `#chapters ul.chapter-list` |
| Reader pages | `/reader/en/<slug>-chapter-<n>-eng-li/` | `#chapter-reader img.mgr-page` |

---

## 5. Verification log (2026-11-30, public HTTP)

| Source | Check | Observed |
| --- | --- | --- |
| Asura | `asuracomic.net` | 200 via redirect to `asurascans.com` (780,720 B) |
| Asura | `gg.asuracomic.net` | DNS does not resolve |
| Asura | `/browse?page=1` / `?page=2` | 40 cards each, different sets |
| Asura | `?q=eleceed` | 2 matching cards |
| Asura | `?genres=action` | 40 Action cards |
| Asura | `?order=popular\|rating\|title` | 200 each, distinct orderings |
| Asura | `/comics/eleceed-ce13e3a9` | `h1` Eleceed, description, alt titles, cover, 430 chapter links |
| Asura | `/comics/eleceed-ce13e3a9/chapter/428` | 21 ordered `cdn.asurascans.com` WebP pages |
| Mgeko | `/jumbo/manga/?page=2` | 200, **same** 63 slugs as page 1 (defect reproduced) |
| Mgeko | `/browse-comics/data/?page=2&sort=popular_daily` | `num_pages: 299`, `total_results: 7165`, 24 cards |
| Mgeko | `…?q=necro` | 46 results / 2 pages |
| Mgeko | `…?include_genres=Action` | 4481 results / 187 pages |
| Mgeko | `/manga/catastrophic-necromancer/` | Title, alt titles, description, status, genres |
| Mgeko | `/manga/…/all-chapters/` | Chapter list with `datetime` attributes |
| Mgeko | `/reader/en/…-chapter-327-eng-li/` | 15 page images on `imgsrv5.com` |

Machine-readable form: `docs/asura-mgeko-audit.json`.

---

## 6. What was not verified

| Check | Why it could not run |
| --- | --- |
| Gradle / JVM test suites | No Gradle distribution, no JDK 17 toolchain, no Kotlin compiler in the environment (`yomi-parsers` is a Kotlin JVM library built with toolchain 17 + KSP) |
| Android compilation / APK assembly | No Android SDK installed |
| On-device reader verification | No device or emulator |

These are environment limits, not claimed successes. Recommended follow-up:

```bash
./gradlew :yomi-parsers:compileKotlin :yomi-engine:test :source-engine:test
./gradlew assembleDebug
```

---

## 7. Known limitation

Asura Scans content pages (series and chapter) sit behind Cloudflare. Repeated automated requests and
mobile user agents receive the `Just a moment...` interstitial. The app therefore relies on its
existing user-operated **verify-in-browser, then retry** session for those pages. No solver,
fingerprint forgery, proxy or TLS weakening was introduced. Listing pages are not challenged.

---

## 8. Rollback

The change set is additive and localised to two parsers, one legacy connector and two data files.
To roll back, restore the four files listed in §3.1–§3.2 from the baseline archive while keeping the
baseline SHA-256 above as the reference point. No database migration, no schema change and no
removal of shared infrastructure is involved.
