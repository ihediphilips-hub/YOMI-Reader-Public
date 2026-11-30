# Asura Scans + Mgeko — source correction report

Baseline: the supplied `YOMI-Reader-Public-e192d7b0a71060c7bb21ea710e9d3bf341c5989a.zip`
(SHA-256 `85b2aa9e39813fc93aca31261d97f85f62ada04d802829d864397e9a1dfbf69e`).
All work is on `main`; no other branch or commit was imported.

## 1. What was wrong

### asurascans (source id `asura`)
* The declared source had `engine: ""` and no connector profile, so it was only ever listed as
  PLANNED — never usable.
* The upstream parser still targeted the retired Next.js layout: `/series?page=N`,
  `div.grid > a[href]`, `gg.<domain>/api/series/filters` and tiled reader images decoded from
  `self.__next_f.push(...)`.
* `asuracomic.net` now 301-redirects to `asurascans.com`, which is an Astro build, and
  `gg.asuracomic.net` no longer resolves (DNS failure), so every one of those calls was dead.

### mgeko (source id `mgeko`)
* Catalogue paging used `/jumbo/manga/?page=N`. The site ignores `?page=` — page 2 returned the
  identical card set as page 1, so "load more" silently repeated page one.
* Search used `/search/?search=` and the browse list used `/browse-comics/?results=N`; both are
  now a JavaScript-only shell (`Mgeko Browser`) with zero server-rendered cards.
* Series pages are unchanged, but the old code threw when an optional field disappeared
  (`selectFirstOrThrow` for status/alternative title), which broke details whenever those blocks
  moved.

## 2. What was changed

| File | Change |
| --- | --- |
| `yomi-parsers/.../site/en/AsuraScansParser.kt` | Rewritten for `asurascans.com`: `/browse` listing (`page`, `q`, `genres`, `order`), series pages `/comics/<slug>` (`h1`, `#description-text`, `#alt-titles`, `og:image`, genre links, chapter links), reader pages from the `ChapterReader` island `props.pages` array in reading order. Domain `asuracomic.net` → `asurascans.com`; dead `gg.` filter API and Next.js decoding removed. |
| `yomi-parsers/.../site/en/MangaGeko.kt` | Catalogue now pages through `/browse-comics/data/?page=N` (JSON envelope: `results_html`, `num_pages`, `page`) with `sort`, `q`, `include_genres`, `exclude_genres`; cards parsed from `article.comic-card`; genre chips from `button.chip--include[data-value]`; details/chapters made tolerant of moved optional fields; reader keeps `#chapter-reader img.mgr-page`. |
| `source-engine/.../MgekoSource.java` | `updatesUrl()` now uses `?results=N&filter=All` (the parameter the site actually honours) and the "has more" flag accepts `results=`/`page=` links. |
| `app/src/main/assets/sources.json` | `asura` → name "Asura Scans", `engine: yomi-parser`, capabilities POPULAR/LATEST/DETAILS/CHAPTERS/PAGES/SEARCH/FILTERS, current domain and honest note. `mgeko` → SEARCH and FILTERS added, note records the new data endpoint. |
| `docs/yomi-source-catalogue.json` | `asura` domain corrected to `asurascans.com`. |
| `yomi-engine/src/test/.../YomiEngineSelfTest.kt` | Mapping expectation updated from `yomi_asurascans`/`asuracomic.net` to `asura`/`asurascans.com` — the parser now merges onto the existing declared source id instead of creating a duplicate. |
| `docs/asura-mgeko-audit.json` | New machine-readable evidence file. |

Capabilities were not invented: search and genre filters are only declared where the endpoint
actually answered (see evidence file).

## 3. Live evidence (2026-11-30, public HTTP, parser request headers)

**asurascans.com**
* `/browse?page=1` → 40 series cards; `?page=2` → 40 different cards (real pagination).
* `?q=eleceed` → 2 matching cards; `?genres=action` → 40 Action cards;
  `?order=popular|rating|title` → distinct orderings.
* `/comics/eleceed-ce13e3a9` → `h1` "Eleceed", description, alt titles, cover, 430 chapter links.
* `/comics/eleceed-ce13e3a9/chapter/428` → `ChapterReader` props with 21 ordered
  `cdn.asurascans.com` WebP page URLs.

**mgeko.cc**
* `/browse-comics/data/?page=2&sort=popular_daily` → `num_pages: 299`, `total_results: 7165`,
  24 cards. `q=necro` → 46 results / 2 pages. `include_genres=Action` → 4481 results / 187 pages.
  `sort=rating` → served.
* Series, all-chapters (`#chapters ul.chapter-list`) and reader (`#chapter-reader img.mgr-page`,
  15 images on `imgsrv5.com`) all return complete server-rendered pages.

## 4. Known limitation (not hidden)

Asura Scans content pages sit behind Cloudflare. Repeated automated requests and mobile user
agents receive the `Just a moment...` interstitial. The app therefore needs its existing
user-operated "Verify in browser, then retry" session for series/chapter pages. No solver,
fingerprint forgery, proxy or TLS weakening was added.

## 5. Checks that could NOT be run here

* Gradle / JVM suites: the environment has no Gradle distribution, no JDK 17 toolchain and no
  Kotlin compiler (the parser module is a Kotlin JVM library built with toolchain 17 and KSP).
* Android compilation / APK assembly: no Android SDK installed.
* On-device reader verification: no device or emulator.

These are environment limits, not claimed successes. The changes are therefore verified at the
HTTP level against the real sites, not by compiling or running the app.

## 6. Removal decision

Nothing was removed in this pass. Both sources are usable after the connector fixes, so the
"remove unavailable sources" rule does not apply to them.
