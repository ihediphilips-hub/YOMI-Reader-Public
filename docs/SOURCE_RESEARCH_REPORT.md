# YOMI v0.4.1 source research report

Latest correction audit date: 2026-11-27. Every one of the 300 preserved source IDs has an individual record in `SOURCE_CORRECTION_AUDIT.json`. Records include actual access failures or observed catalogue/detail/reader/navigation evidence where retrievable. **This is not 300 complete implementations or successful workflows.** Blocking, unknown platforms, unavailable domains and missing adapters remain unresolved.

Current final declarations: **27 fixture-backed profiles, 1 experimental ToonGod, 272 with no connector**. Public-JVM sample workflow: 26 complete catalogue-to-first-image signature chains; 27 cover signatures. ToonGod 403 challenge, Tia image HTTP 400. All 300 device workflows NOT RUN. Current counts/matrix and evidence limits are in `SOURCE_COMPATIBILITY_REPORT.md`; changes and reference screenshots in `SOURCE_CORRECTION_REPORT.md`.

The following original batch report is retained for provenance. Its 15-profile/284-pending counts and old ToonGod homepage route are **historical, not current**. Current correction audit, profile configuration, fixture inventory and native smoke evidence supersede old statements. No homepage fingerprint is treated as compatibility, and no blocked site's adapter is invented.

---

# Historical initial v0.4 research snapshot (superseded counts)

Date: 2026-11-27  
Scope: all 300 declared sources  
Method: independent HTTPS requests with certificate verification (no TLS bypass, no CAPTCHA solving, no login), HTML evidence inspection, and a separate public workflow probe for sites showing Madara markup. All results are recorded in `docs/source-audit.csv`, `docs/BATCH_01_EVIDENCE.json`, `docs/SEARCH_REPAIR_EVIDENCE.json` and `tests/results/{access,probe,expanded}.json`.

## 1. Headline result

| Measure | Count |
|---|---|
| Declared sources | 300 |
| Homepage returned HTTP 200 | 172 |
| Madara markup evidence on homepage | 81 |
| Browser challenge / access denial | 78 |
| Homepage unavailable (DNS, TLS, 4xx/5xx) | 87 |
| Reachable but platform not identified | 75 |
| Public workflow probe succeeded, connector pending | 29 |
| Workflow probed but a step failed | 15 |
| Profile-backed connectors implemented in v0.4 | 15 |
| Browser verification pending (experimental ToonGod) | 1 |
| Sources still routed through a guessed generic parser | **0** |

The important correction is that homepage evidence is not compatibility. v0.3 routed 299 sources through `MadaraSource`; v0.4 registers connectors only for sources with observed routes and recorded responses. 284 sources remain without a connector; one additional ToonGod connector is experimental. All 300 remain declared, keep their IDs, pins and base URLs, and now report an honest state instead of silently failing or pretending to be working.

## 2. Method and evidence rules

1. **Access audit.** Each of the 300 base URLs was requested once, recording final URL, HTTP status, content type, title, redirects and challenge markers. DNS/TLS failures were recorded as such, never retried through an insecure channel.
2. **Theme evidence.** A page was tagged `madaraEvidence` only when multiple theme-specific markers were present (for example `wp-manga` body classes, `.page-item-detail`, `.c-tabs-item__content`, `madara` script/config names). A single generic WordPress marker was not enough.
3. **Workflow probe.** For the 81 candidates, the probe exercised catalogue (`/manga/?m_orderby=views`), a details page, the chapter list (including the public `admin-ajax.php` chapter endpoint only when the page itself exposed it), a reading page, one image byte fetch, search and pagination. Each step was independent, so a site can be honest about exactly where it fails.
4. **Profile capture.** For 12 Madara sites, real HTML responses were stored as fixtures (catalogue, details, chapter list, reader, search, pagination where available), together with titles, chapter counts and image byte checks. Three non-WordPress sites (MangaPill, TCB Scans, Assorted Scans) were implemented from their observed markup instead of forcing the Madara model.
5. **No invention.** If a route, selector or endpoint was not observed in a recorded response, it is not in the connector. No guessed `/page/N`, no invented JSON API, no fabricated `style=list` query.
6. **No bypass.** Cloudflare/browser checks, 401/403/429/503 responses and login walls are reported as `ACCESS_RESTRICTED`. YOMI does not solve CAPTCHAs, replay cookies, spoof TLS or bypass paywalls.

## 3. Status definitions

| Status in `sources.json` | Meaning |
|---|---|
| `PARTIALLY_SUPPORTED` | A profiled connector exists and passes recorded-HTML tests; Android end-to-end not yet run. |
| `RESEARCH_COMPLETED_IMPLEMENTATION_PENDING` | Public workflow probe succeeded, but no connector profile/fixture gate was completed. |
| `PARTIALLY_VERIFIED` | Probe ran but at least one required step (details, chapters, pages or image) failed. |
| `BLOCKED` | Browser verification or HTTP access denial. Not bypassed. |
| `UNAVAILABLE` | DNS/TLS failure or non-200 homepage. |
| `NOT_YET_RESEARCHED` | Homepage reachable, platform not identified. |
| `UNSUPPORTED` | Domain repurposed or not a manga catalogue. |

## 4. Implemented connectors (15)

| Source | Engine | Catalogue | Details | Chapters | Pages | Search |
|---|---|---|---|---|---|---|
| `assortedscans` | mangadventure | fixture | fixture | fixture | fixture | not offered |
| `borutoexplorer` | madara | fixture | fixture | fixture | fixture | not offered |
| `decadencescans` | madara | fixture | fixture | fixture | fixture | verified |
| `galaxydegenscans` | madara | fixture | fixture | fixture | fixture | verified |
| `grabberzone` | madara | fixture | fixture | fixture | fixture | not offered |
| `inventariooculto` | madara | fixture | fixture | fixture | fixture | not offered |
| `kamisamaexplorer` | madara | fixture | fixture | fixture | fixture | not offered |
| `ksgroupscans` | madara | fixture | fixture | fixture | fixture | verified |
| `lhtranslation` | madara | fixture | fixture | fixture | fixture | verified |
| `mangapill` | mangapill | fixture | fixture | fixture | fixture | verified |
| `mangareadorg` | madara | fixture | fixture | fixture | fixture | verified |
| `mangasushi` | madara | fixture | fixture | fixture | fixture | verified |
| `manhuaplus` | madara | fixture | fixture | fixture | fixture | not offered |
| `tcbscans` | tcb | project list | fixture | fixture | fixture | not offered |
| `yakshacomics` | madara | fixture | fixture | fixture | fixture | not offered |

The 12 Madara profiles use observed popular/latest/search routes, HTML next links or the observed `madara_load_more` AJAX form, and site-owned path IDs. Chapter URLs are kept exactly as observed. Reader images come from `.reading-content` / `.wp-manga-chapter-img` after lazy-load and `srcset` resolution.

### Per-site workflow evidence

| Source | Title verified | Chapters | Pages in sample |
|---|---|---|---|
| `assortedscans` | — | — | — |
| `borutoexplorer` | Boruto: Naruto Next Generations | 80 | 42 |
| `decadencescans` | Koi to Yobu ni wa Kimochi Warui | 64 | 1 |
| `galaxydegenscans` | Reincarnated • The Hero Marries the Sage | 44 | 34 |
| `grabberzone` | IDW Sonic The Hedgehog (#1-91) | 91 | 28 |
| `inventariooculto` | Jujutsu Kaisen Módulo | 29 | 4 |
| `kamisamaexplorer` | Dragon Ball Super | 104 | 1 |
| `ksgroupscans` | Hell Mode: Yarikomi Suki no Gamer wa Hai Settei no Isekai de Musou Suru | 135 | 14 |
| `lhtranslation` | Maou ni Natta node, Dungeon Tsukutte Jingai Musume to Honobono suru | 140 | 13 |
| `mangapill` | — | — | — |
| `mangareadorg` | Martial Peak | 3864 | 13 |
| `mangasushi` | Lonely Attack on the Different World | 342 | 14 |
| `manhuaplus` | Martial Peak | 3364 | 12 |
| `tcbscans` | — | — | — |
| `yakshacomics` | Infinite Evolution Starting From Zero | 146 | 6 |

## 5. Search findings

A genuine search gate was applied: the public search form had to return manga cards, not blog posts or an empty page. Six Madara sites passed (`decadencescans`, `galaxydegenscans`, `ksgroupscans`, `lhtranslation`, `mangareadorg`, `mangasushi`); the remaining Madara profiles keep search off because the observed generic search returned empty results or unrelated posts. MangaPill provides fixture-tested search. Assorted Scans search is disabled because its recorded response contains no manga entries. Total search-capable connectors: 7. Evidence: `docs/SEARCH_REPAIR_EVIDENCE.json`.

## 6. Blocked and unavailable sources

These are not defects that can be repaired in parser code. Representative examples:

- Browser verification / Cloudflare: 78 sources (recorded examples include `allporncomic` and `amuy`). A browser would be required; the app reports `ACCESS_RESTRICTED` and does not retry.
- DNS/TLS/HTTP failure: 87 sources. Some domains are parked, expired, geo-blocked or return 401/404. Base URLs were not silently rewritten.
- Reachable but unidentified: 75 sources. They may be custom themes or JavaScript apps; no connector was invented.
- Probe succeeded but implementation pending: 29 sources. They are the next batch candidates, not claimed as working.

## 7. Compatibility limitations

- Android runtime verification is **not** included: no device or emulator was available in this environment. Fixture tests prove parsing against recorded HTML, not live Android rendering or site changes after capture.
- Sites change markup, add Cloudflare, rotate domains or rate-limit. A fixture-backed connector can regress without code changes.
- Image hotlink rules differ; some CDNs require a Referer and some block it. The engine sends the site's own Referer and reports failures rather than hiding them.
- Dynamic JavaScript readers (for example encrypted image endpoints) are out of scope for this batch.

## 8. Full audit table (300)

| Source | Name | HTTP | Madara evidence | State | Implemented evidence |
|---|---|---|---|---|---|
| `adultwebtoon` | adultwebtoon | ConnectionError | no | UNAVAILABLE | — |
| `allporncomic` | allporncomic | 200 | yes | BLOCKED | — |
| `alonescanlator` | alonescanlator | 401 | no | BLOCKED | — |
| `amuy` | amuy | 403 | challenge | BLOCKED | — |
| `anisascans` | anisascans | ConnectionError | no | UNAVAILABLE | — |
| `apcomics` | apcomics | 200 | yes | RESEARCH_COMPLETED_IMPLEMENTATION_PENDING | — |
| `apollcomics` | apollcomics | 200 | yes | RESEARCH_COMPLETED_IMPLEMENTATION_PENDING | — |
| `aquamanga` | aquamanga | 403 | challenge | BLOCKED | — |
| `arabtoons` | arabtoons | 200 | challenge | BLOCKED | — |
| `araznovel` | araznovel | 200 | challenge | BLOCKED | — |
| `arcanescans` | arcanescans | 200 | no | NOT_YET_RESEARCHED | — |
| `arcrelight` | arcrelight | 200 | no | NOT_YET_RESEARCHED | — |
| `armageddon` | Armageddon | 200 | challenge | BLOCKED | — |
| `arthurscan` | arthurscan | 200 | yes | PARTIALLY_VERIFIED | — |
| `artlapsa` | artlapsa | 200 | no | NOT_YET_RESEARCHED | — |
| `arvencomics` | arvencomics | ReadTimeout | no | UNAVAILABLE | — |
| `aryascans` | aryascans | 403 | challenge | BLOCKED | — |
| `asmotoon` | asmotoon | 200 | no | NOT_YET_RESEARCHED | — |
| `assortedscans` | assortedscans | 200 | no | PARTIALLY_SUPPORTED | profiled mangadventure |
| `asura` | asura | 200 | challenge | BLOCKED | — |
| `atsumaru` | atsumaru | 403 | challenge | BLOCKED | — |
| `azora` | azora | 200 | no | NOT_YET_RESEARCHED | — |
| `battleinfivesecondsaftermeeting` | battleinfivesecondsaftermeeting | 200 | yes | NOT_YET_RESEARCHED | — |
| `begatranslation` | begatranslation | 403 | challenge | BLOCKED | — |
| `bibliopanda` | bibliopanda | 401 | no | BLOCKED | — |
| `bokugentranslation` | bokugentranslation | 403 | challenge | BLOCKED | — |
| `boratscans` | boratscans | 403 | challenge | BLOCKED | — |
| `borutoexplorer` | borutoexplorer | 200 | yes | PARTIALLY_SUPPORTED | profiled madara; details "Boruto: Naruto Next Generations"; 80 chapters; 42 pages |
| `brainrotcomics` | brainrotcomics | 403 | challenge | BLOCKED | — |
| `catmanhwas` | catmanhwas | 200 | no | NOT_YET_RESEARCHED | — |
| `cbhentai` | cbhentai | 200 | no | NOT_YET_RESEARCHED | — |
| `cocomic` | cocomic | 200 | yes | BLOCKED | — |
| `coffeemanga` | coffeemanga | ConnectionError | no | UNAVAILABLE | — |
| `coffeemangaink` | coffeemangaink | ConnectionError | no | UNAVAILABLE | — |
| `covenscan` | covenscan | 200 | yes | RESEARCH_COMPLETED_IMPLEMENTATION_PENDING | — |
| `culturedworks` | CulturedWorks | 526 | no | UNAVAILABLE | — |
| `darkscans` | darkscans | 200 | no | NOT_YET_RESEARCHED | — |
| `decadencescans` | decadencescans | 200 | yes | PARTIALLY_SUPPORTED | profiled madara; details "Koi to Yobu ni wa Kimochi Warui"; 64 chapters; 1 pages |
| `dragontea` | dragontea | 403 | challenge | BLOCKED | — |
| `dragontranslationorg` | dragontranslationorg | 200 | yes | NOT_YET_RESEARCHED | — |
| `dynasty` | dynasty | 200 | no | NOT_YET_RESEARCHED | — |
| `elftoon` | ElfToon | 200 | no | NOT_YET_RESEARCHED | — |
| `emperorscan` | emperorscan | 200 | no | NOT_YET_RESEARCHED | — |
| `empirewebtoon` | empirewebtoon | 200 | yes | RESEARCH_COMPLETED_IMPLEMENTATION_PENDING | — |
| `erosscans` | ErosScans | ConnectTimeout | no | UNAVAILABLE | — |
| `euphoriascan` | euphoriascan | 200 | yes | RESEARCH_COMPLETED_IMPLEMENTATION_PENDING | — |
| `evascans` | EvaScans | 200 | no | NOT_YET_RESEARCHED | — |
| `evilflowers` | evilflowers | 500 | challenge | BLOCKED | — |
| `firescans` | firescans | SSLError | no | UNAVAILABLE | — |
| `firstkissmanhua` | firstkissmanhua | ConnectTimeout | no | UNAVAILABLE | — |
| `flamecomics` | flamecomics | 200 | challenge | BLOCKED | — |
| `flowermangadotnet` | flowermangadotnet | 523 | no | UNAVAILABLE | — |
| `freecomiconline` | freecomiconline | SSLError | no | UNAVAILABLE | — |
| `freemanga` | freemanga | 200 | no | NOT_YET_RESEARCHED | — |
| `freemangatop` | freemangatop | 200 | yes | NOT_YET_RESEARCHED | — |
| `galaxydegenscans` | galaxydegenscans | 200 | yes | PARTIALLY_SUPPORTED | profiled madara; details "Reincarnated • The Hero Marries the Sage"; 44 chapters; 34 pages |
| `galaxymanga` | GalaxyManga | SSLError | no | UNAVAILABLE | — |
| `garciamanga` | garciamanga | 200 | no | NOT_YET_RESEARCHED | — |
| `gedecomix` | gedecomix | 200 | yes | BLOCKED | — |
| `ghostscan` | ghostscan | ConnectionError | no | UNAVAILABLE | — |
| `gourmetscans` | gourmetscans | 200 | yes | BLOCKED | — |
| `grabberzone` | grabberzone | 200 | yes | PARTIALLY_SUPPORTED | profiled madara; details "IDW Sonic The Hedgehog (#1-91)"; 91 chapters; 28 pages |
| `haremdekira` | haremdekira | ConnectionError | no | UNAVAILABLE | — |
| `harimanga` | harimanga | 200 | no | NOT_YET_RESEARCHED | — |
| `harmonyscan` | harmonyscan | ConnectionError | no | UNAVAILABLE | — |
| `hayalistic` | hayalistic | ConnectionError | no | UNAVAILABLE | — |
| `hentai20` | Hentai20 | 200 | no | NOT_YET_RESEARCHED | — |
| `hentai4free` | hentai4free | 200 | yes | BLOCKED | — |
| `hentaimanga` | hentaimanga | 200 | no | NOT_YET_RESEARCHED | — |
| `hentaiorigines` | hentaiorigines | ConnectTimeout | no | UNAVAILABLE | — |
| `hentairead` | hentairead | 403 | challenge | BLOCKED | — |
| `hentaiteca` | hentaiteca | 403 | challenge | BLOCKED | — |
| `hentaivnplus` | hentaivnplus | 530 | no | UNAVAILABLE | — |
| `hentaiwebtoon` | hentaiwebtoon | 200 | no | NOT_YET_RESEARCHED | — |
| `hentaixcomic` | hentaixcomic | 200 | yes | RESEARCH_COMPLETED_IMPLEMENTATION_PENDING | — |
| `hentaixdickgirl` | hentaixdickgirl | 200 | yes | RESEARCH_COMPLETED_IMPLEMENTATION_PENDING | — |
| `hentaixyuri` | hentaixyuri | 200 | yes | RESEARCH_COMPLETED_IMPLEMENTATION_PENDING | — |
| `hipercool` | hipercool | ConnectionError | no | UNAVAILABLE | — |
| `hiperdex` | hiperdex | 200 | challenge | BLOCKED | — |
| `histoiredhentai` | histoiredhentai | ConnectionError | no | UNAVAILABLE | — |
| `hm2d` | hm2d | 200 | yes | PARTIALLY_VERIFIED | — |
| `hotcabaretscan` | hotcabaretscan | 200 | yes | RESEARCH_COMPLETED_IMPLEMENTATION_PENDING | — |
| `imperioscans` | imperioscans | ConnectionError | no | UNAVAILABLE | — |
| `inventariooculto` | inventariooculto | 200 | yes | PARTIALLY_SUPPORTED | profiled madara; details "Jujutsu Kaisen Módulo"; 29 chapters; 4 pages |
| `isekaiscanmanga` | isekaiscanmanga | SSLError | no | UNAVAILABLE | — |
| `isekaiscantop` | isekaiscantop | ReadTimeout | no | UNAVAILABLE | — |
| `jeazscans` | jeazscans | 200 | challenge | BLOCKED | — |
| `jimanga` | jimanga | ConnectionError | no | UNAVAILABLE | — |
| `kagane` | kagane | 200 | challenge | BLOCKED | — |
| `kamisamaexplorer` | kamisamaexplorer | 200 | yes | PARTIALLY_SUPPORTED | profiled madara; details "Dragon Ball Super"; 104 chapters; 1 pages |
| `kappabeast` | KappaBeast | 200 | no | NOT_YET_RESEARCHED | — |
| `kedito` | kedito | ConnectionError | no | UNAVAILABLE | — |
| `kirascans` | KiraScans | 520 | no | UNAVAILABLE | — |
| `kissmangain` | kissmangain | 403 | challenge | BLOCKED | — |
| `klikmanga` | klikmanga | 200 | yes | BLOCKED | — |
| `ksgroupscans` | ksgroupscans | 200 | yes | PARTIALLY_SUPPORTED | profiled madara; details "Hell Mode: Yarikomi Suki no Gamer wa Hai Settei no Isekai de Musou Suru"; 135 chapters; 14 pages |
| `kunmanga` | kunmanga | 200 | challenge | BLOCKED | — |
| `kuroimanga` | kuroimanga | 200 | yes | BLOCKED | — |
| `lagoonscans` | LagoonScans | 200 | challenge | BLOCKED | — |
| `laviniafansub` | laviniafansub | SSLError | no | UNAVAILABLE | — |
| `lectormangalat` | lectormangalat | 200 | no | NOT_YET_RESEARCHED | — |
| `leemiau` | LeeMiau | 200 | no | NOT_YET_RESEARCHED | — |
| `lhtranslation` | lhtranslation | 200 | yes | PARTIALLY_SUPPORTED | profiled madara; details "Maou ni Natta node, Dungeon Tsukutte Jingai Musume to Honobono suru"; 140 chapters; 13 pages |
| `likemanga` | likemanga | 403 | challenge | BLOCKED | — |
| `likemangain` | likemangain | SSLError | no | UNAVAILABLE | — |
| `lilymanga` | lilymanga | 200 | yes | NOT_YET_RESEARCHED | — |
| `linewebtoon` | linewebtoon | 200 | no | NOT_YET_RESEARCHED | — |
| `littletyrant` | littletyrant | ConnectionError | no | UNAVAILABLE | — |
| `lmtos` | lmtos | ConnectionError | no | UNAVAILABLE | — |
| `madaradex` | madaradex | 200 | yes | BLOCKED | — |
| `madarascans` | madarascans | 200 | no | NOT_YET_RESEARCHED | — |
| `maidsecret` | maidsecret | SSLError | no | UNAVAILABLE | — |
| `manga18free` | manga18free | 200 | yes | PARTIALLY_VERIFIED | — |
| `manga18fx` | manga18fx | 200 | no | NOT_YET_RESEARCHED | — |
| `manga18x` | manga18x | 200 | yes | BLOCKED | — |
| `manga3asq` | manga3asq | 200 | yes | RESEARCH_COMPLETED_IMPLEMENTATION_PENDING | — |
| `manga3s` | manga3s | SSLError | no | UNAVAILABLE | — |
| `mangabin` | mangabin | SSLError | no | UNAVAILABLE | — |
| `mangaclash` | mangaclash | ConnectionError | no | UNAVAILABLE | — |
| `mangacrab` | mangacrab | 200 | challenge | BLOCKED | — |
| `mangacrazy` | mangacrazy | 200 | yes | RESEARCH_COMPLETED_IMPLEMENTATION_PENDING | — |
| `mangadass` | mangadass | 200 | yes | PARTIALLY_VERIFIED | — |
| `mangadex` | mangadex | 200 | no | NOT_YET_RESEARCHED | — |
| `mangadistrict` | mangadistrict | 200 | yes | RESEARCH_COMPLETED_IMPLEMENTATION_PENDING | — |
| `mangafire` | mangafire | 200 | challenge | BLOCKED | — |
| `mangaforfreecom` | mangaforfreecom | 200 | yes | RESEARCH_COMPLETED_IMPLEMENTATION_PENDING | — |
| `mangaforfreefactorymultilanguage` | mangaforfreefactorymultilanguage | 200 | yes | PARTIALLY_VERIFIED | — |
| `mangafox` | mangafox | 200 | no | NOT_YET_RESEARCHED | — |
| `mangafoxfull` | mangafoxfull | 200 | no | NOT_YET_RESEARCHED | — |
| `mangafreakonline` | mangafreakonline | ConnectionError | no | UNAVAILABLE | — |
| `mangagg` | mangagg | 200 | yes | PARTIALLY_VERIFIED | — |
| `mangago` | mangago | 200 | no | NOT_YET_RESEARCHED | — |
| `mangagojo` | MangaGojo | ConnectionError | no | UNAVAILABLE | — |
| `mangahentai` | mangahentai | 200 | no | NOT_YET_RESEARCHED | — |
| `mangahub` | mangahub | 200 | challenge | BLOCKED | — |
| `mangakatana` | mangakatana | 200 | no | NOT_YET_RESEARCHED | — |
| `mangalc` | mangalc | 200 | yes | RESEARCH_COMPLETED_IMPLEMENTATION_PENDING | — |
| `mangalek` | mangalek | 200 | yes | NOT_YET_RESEARCHED | — |
| `mangaleveling` | mangaleveling | 200 | no | NOT_YET_RESEARCHED | — |
| `mangalink` | mangalink | 403 | challenge | BLOCKED | — |
| `mangamaniacs` | mangamaniacs | 200 | yes | RESEARCH_COMPLETED_IMPLEMENTATION_PENDING | — |
| `manganato` | manganato | 200 | no | NOT_YET_RESEARCHED | — |
| `mangaonlineteam` | mangaonlineteam | SSLError | no | UNAVAILABLE | — |
| `mangaowlio` | mangaowlio | 200 | yes | BLOCKED | — |
| `mangapill` | mangapill | 200 | no | PARTIALLY_SUPPORTED | profiled mangapill |
| `mangaread` | mangaread | 521 | no | UNAVAILABLE | — |
| `mangareader` | mangareader | ReadTimeout | no | UNAVAILABLE | — |
| `mangareadorg` | mangareadorg | 200 | yes | PARTIALLY_SUPPORTED | profiled madara; details "Martial Peak"; 3864 chapters; 13 pages |
| `mangaromance` | mangaromance | ConnectTimeout | no | UNAVAILABLE | — |
| `mangasehri` | mangasehri | ConnectionError | no | UNAVAILABLE | — |
| `mangasnosekai` | mangasnosekai | 403 | challenge | BLOCKED | — |
| `mangasushi` | mangasushi | 200 | yes | PARTIALLY_SUPPORTED | profiled madara; details "Lonely Attack on the Different World"; 342 chapters; 14 pages |
| `mangataro` | mangataro | 200 | no | NOT_YET_RESEARCHED | — |
| `mangatone` | mangatone | ConnectionError | no | UNAVAILABLE | — |
| `mangatrnet` | mangatrnet | SSLError | no | UNAVAILABLE | — |
| `mangatuk` | mangatuk | 200 | no | NOT_YET_RESEARCHED | — |
| `mangatxunoriginal` | mangatxunoriginal | 200 | no | NOT_YET_RESEARCHED | — |
| `mangatyrant` | mangatyrant | ConnectTimeout | no | UNAVAILABLE | — |
| `mangawow` | mangawow | 200 | yes | PARTIALLY_VERIFIED | — |
| `manhastro` | manhastro | 200 | challenge | BLOCKED | — |
| `manhatic` | manhatic | 200 | no | NOT_YET_RESEARCHED | — |
| `manhuaaz` | manhuaaz | ConnectTimeout | no | UNAVAILABLE | — |
| `manhuaes` | manhuaes | SSLError | no | UNAVAILABLE | — |
| `manhuafast` | manhuafast | 403 | challenge | BLOCKED | — |
| `manhuafastnet` | manhuafastnet | 403 | challenge | BLOCKED | — |
| `manhuaga` | manhuaga | 401 | no | BLOCKED | — |
| `manhuahot` | manhuahot | 200 | yes | RESEARCH_COMPLETED_IMPLEMENTATION_PENDING | — |
| `manhuanext` | manhuanext | 200 | yes | PARTIALLY_VERIFIED | — |
| `manhuaplus` | manhuaplus | 200 | yes | PARTIALLY_SUPPORTED | profiled madara; details "Martial Peak"; 3364 chapters; 12 pages |
| `manhuarm` | manhuarm | ConnectionError | no | UNAVAILABLE | — |
| `manhuascanus` | ManhuaScanUS | ConnectionError | no | UNAVAILABLE | — |
| `manhuatop` | manhuatop | 200 | challenge | BLOCKED | — |
| `manhuaus` | manhuaus | 403 | challenge | BLOCKED | — |
| `manhuazonghe` | manhuazonghe | 503 | challenge | BLOCKED | — |
| `manhwa18org` | manhwa18org | SSLError | no | UNAVAILABLE | — |
| `manhwa68` | manhwa68 | 503 | challenge | BLOCKED | — |
| `manhwaden` | manhwaden | 200 | yes | RESEARCH_COMPLETED_IMPLEMENTATION_PENDING | — |
| `manhwahentai` | manhwahentai | SSLError | no | UNAVAILABLE | — |
| `manhwahentaime` | manhwahentaime | 200 | no | NOT_YET_RESEARCHED | — |
| `manhwamanhua` | manhwamanhua | ConnectionError | no | UNAVAILABLE | — |
| `manhwaread` | manhwaread | 403 | challenge | BLOCKED | — |
| `manhwasmen` | manhwasmen | ConnectTimeout | no | UNAVAILABLE | — |
| `manhwatoon` | manhwatoon | 200 | yes | NOT_YET_RESEARCHED | — |
| `manhwatop` | manhwatop | 200 | yes | RESEARCH_COMPLETED_IMPLEMENTATION_PENDING | — |
| `manhwax` | ManhwaX | 200 | no | NOT_YET_RESEARCHED | — |
| `manycomic` | manycomic | 200 | no | NOT_YET_RESEARCHED | — |
| `manytoon` | manytoon | 200 | no | NOT_YET_RESEARCHED | — |
| `manytoonme` | manytoonme | 200 | no | NOT_YET_RESEARCHED | — |
| `mihentai` | MiHentai | 200 | no | NOT_YET_RESEARCHED | — |
| `milftoon` | milftoon | 200 | challenge | BLOCKED | — |
| `millascan` | millascan | 403 | challenge | BLOCKED | — |
| `montetai` | montetai | 200 | no | NOT_YET_RESEARCHED | — |
| `mryaoi` | mryaoi | 200 | no | NOT_YET_RESEARCHED | — |
| `mugiwarasoficial` | mugiwarasoficial | 403 | challenge | BLOCKED | — |
| `mundomanhwa` | mundomanhwa | 200 | yes | PARTIALLY_VERIFIED | — |
| `murimscan` | murimscan | 403 | challenge | BLOCKED | — |
| `nikatoons` | NikaToons | ReadTimeout | no | UNAVAILABLE | — |
| `ninjascan` | ninjascan | 200 | yes | PARTIALLY_VERIFIED | — |
| `niverafansub` | niverafansub | 200 | yes | NOT_YET_RESEARCHED | — |
| `noblessetranslations` | noblessetranslations | 523 | no | UNAVAILABLE | — |
| `nocturnesummer` | nocturnesummer | 200 | yes | BLOCKED | — |
| `noindexscan` | noindexscan | 200 | no | NOT_YET_RESEARCHED | — |
| `novelcrow` | novelcrow | 403 | challenge | BLOCKED | — |
| `novelmic` | novelmic | SSLError | no | UNAVAILABLE | — |
| `noxenscans` | NoxenScans | SSLError | no | UNAVAILABLE | — |
| `omegascans` | omegascans | 200 | no | NOT_YET_RESEARCHED | — |
| `pantheonscan` | pantheonscan | 200 | yes | PARTIALLY_VERIFIED | — |
| `paradisebl` | paradisebl | 403 | challenge | BLOCKED | — |
| `paritehaber` | paritehaber | 521 | no | UNAVAILABLE | — |
| `pawmanga` | pawmanga | 200 | no | NOT_YET_RESEARCHED | — |
| `petrotechsociety` | petrotechsociety | 200 | yes | RESEARCH_COMPLETED_IMPLEMENTATION_PENDING | — |
| `piedpiperfansubyy` | piedpiperfansubyy | ReadTimeout | no | UNAVAILABLE | — |
| `platinumcrown` | platinumcrown | 200 | no | NOT_YET_RESEARCHED | — |
| `plutoscans` | plutoscans | SSLError | no | UNAVAILABLE | — |
| `pomanga` | pomanga | ConnectionError | no | UNAVAILABLE | — |
| `rackusreads` | RackusReads | 200 | no | NOT_YET_RESEARCHED | — |
| `ragnarokscanlation` | ragnarokscanlation | 200 | yes | BLOCKED | — |
| `ravenscans` | RavenScans | 403 | challenge | BLOCKED | — |
| `rawdex` | rawdex | 200 | yes | NOT_YET_RESEARCHED | — |
| `razure` | Razure | 200 | no | NOT_YET_RESEARCHED | — |
| `rdscans` | rdscans | 200 | yes | PARTIALLY_VERIFIED | — |
| `readfreecomics` | readfreecomics | 200 | no | NOT_YET_RESEARCHED | — |
| `resetscans` | resetscans | ConnectionError | no | UNAVAILABLE | — |
| `restscans` | RestScans | 526 | no | UNAVAILABLE | — |
| `retsu` | retsu | SSLError | no | UNAVAILABLE | — |
| `richtoscan` | richtoscan | 200 | yes | RESEARCH_COMPLETED_IMPLEMENTATION_PENDING | — |
| `rizzcomic` | RizzComic | ConnectTimeout | no | UNAVAILABLE | — |
| `rizzfables` | RizzFables | 200 | no | NOT_YET_RESEARCHED | — |
| `rokaricomics` | RokariComics | 200 | no | NOT_YET_RESEARCHED | — |
| `rosesquadscans` | rosesquadscans | 200 | no | NOT_YET_RESEARCHED | — |
| `ruyamanga` | ruyamanga | 200 | yes | RESEARCH_COMPLETED_IMPLEMENTATION_PENDING | — |
| `s2manga` | s2manga | 401 | no | BLOCKED | — |
| `sectscans` | sectscans | ConnectTimeout | no | UNAVAILABLE | — |
| `seitacelestial` | seitacelestial | SSLError | no | UNAVAILABLE | — |
| `seraphicdeviltryfactorymultilanguage` | seraphicdeviltryfactorymultilanguage | 200 | yes | RESEARCH_COMPLETED_IMPLEMENTATION_PENDING | — |
| `setsuscans` | setsuscans | 403 | challenge | BLOCKED | — |
| `shibamanga` | shibamanga | 200 | no | NOT_YET_RESEARCHED | — |
| `shootingstarscans` | shootingstarscans | 521 | no | UNAVAILABLE | — |
| `sitemanga` | sitemanga | ConnectTimeout | no | UNAVAILABLE | — |
| `skymanga` | SkyManga | ConnectionError | no | UNAVAILABLE | — |
| `sleepytranslations` | sleepytranslations | 200 | yes | RESEARCH_COMPLETED_IMPLEMENTATION_PENDING | — |
| `spanishseraphicdeviltrycom` | spanishseraphicdeviltrycom | 200 | yes | RESEARCH_COMPLETED_IMPLEMENTATION_PENDING | — |
| `spiderscans` | spiderscans | ConnectTimeout | no | UNAVAILABLE | — |
| `spmanhwa` | spmanhwa | 200 | no | NOT_YET_RESEARCHED | — |
| `stonescape` | stonescape | 200 | no | NOT_YET_RESEARCHED | — |
| `summanga` | summanga | SSLError | no | UNAVAILABLE | — |
| `summertoon` | summertoon | ReadTimeout | no | UNAVAILABLE | — |
| `tankouhentai` | tankouhentai | 200 | yes | RESEARCH_COMPLETED_IMPLEMENTATION_PENDING | — |
| `tapas` | tapas | 200 | no | NOT_YET_RESEARCHED | — |
| `tappytoonnet` | tappytoonnet | 200 | no | NOT_YET_RESEARCHED | — |
| `tatakaescan` | tatakaescan | ConnectionError | no | UNAVAILABLE | — |
| `tcbscans` | tcbscans | 200 | no | PARTIALLY_SUPPORTED | profiled tcb |
| `templescanesp` | templescanesp | SSLError | no | UNAVAILABLE | — |
| `tercoscans` | TercoScans | 200 | no | NOT_YET_RESEARCHED | — |
| `territoriolealtad` | territoriolealtad | 200 | no | NOT_YET_RESEARCHED | — |
| `theblank` | theblank | 403 | challenge | BLOCKED | — |
| `tiamanhwa` | tiamanhwa | 200 | yes | BLOCKED | — |
| `timenaight` | timenaight | SSLError | no | UNAVAILABLE | — |
| `tonizutoon` | tonizutoon | 200 | yes | PARTIALLY_VERIFIED | — |
| `toonchill` | toonchill | ConnectTimeout | no | UNAVAILABLE | — |
| `toongod` | ToonGod | 403 | challenge | BROWSER_VERIFICATION_PENDING | experimental runtime gate |
| `toonily` | Toonily | 200 | yes | BLOCKED | — |
| `toonizy` | toonizy | 200 | yes | PARTIALLY_VERIFIED | — |
| `topcomicporno` | topcomicporno | 200 | yes | RESEARCH_COMPLETED_IMPLEMENTATION_PENDING | — |
| `topmanhua` | topmanhua | 200 | yes | RESEARCH_COMPLETED_IMPLEMENTATION_PENDING | — |
| `topmanhuanet` | topmanhuanet | 200 | yes | BLOCKED | — |
| `topreadmanhwa` | topreadmanhwa | 200 | no | NOT_YET_RESEARCHED | — |
| `tritiniascans` | tritiniascans | 200 | yes | RESEARCH_COMPLETED_IMPLEMENTATION_PENDING | — |
| `truyentranhdammy` | truyentranhdammy | 200 | yes | BLOCKED | — |
| `truyenvn` | truyenvn | ReadTimeout | no | UNAVAILABLE | — |
| `turkcemangaoku` | turkcemangaoku | 200 | yes | RESEARCH_COMPLETED_IMPLEMENTATION_PENDING | — |
| `utoon` | utoon | 200 | no | NOT_YET_RESEARCHED | — |
| `vermanhwas` | vermanhwas | 403 | challenge | BLOCKED | — |
| `voyceme` | voyceme | 200 | no | NOT_YET_RESEARCHED | — |
| `vyvymangaorg` | vyvymangaorg | ConnectionError | no | UNAVAILABLE | — |
| `wearehunger` | wearehunger | ConnectTimeout | no | UNAVAILABLE | — |
| `webdexscans` | webdexscans | 200 | challenge | BLOCKED | — |
| `webniichan` | webniichan | 200 | challenge | BLOCKED | — |
| `webtoonhatti` | webtoonhatti | 403 | challenge | BLOCKED | — |
| `webtoonscan` | webtoonscan | ConnectionError | no | UNAVAILABLE | — |
| `webtoontr` | webtoontr | 200 | yes | PARTIALLY_VERIFIED | — |
| `webtoonxyz` | WebtoonXYZ | 200 | no | NOT_YET_RESEARCHED | — |
| `weebcentral` | weebcentral | 200 | challenge | BLOCKED | — |
| `whalemanga` | whalemanga | 200 | challenge | BLOCKED | — |
| `witchscans` | WitchScans | ConnectionError | no | UNAVAILABLE | — |
| `woopread` | woopread | 200 | challenge | BLOCKED | — |
| `wuxiaworld` | wuxiaworld | 503 | challenge | BLOCKED | — |
| `xmanga` | xmanga | 403 | challenge | BLOCKED | — |
| `yakshacomics` | yakshacomics | 200 | yes | PARTIALLY_SUPPORTED | profiled madara; details "Infinite Evolution Starting From Zero"; 146 chapters; 6 pages |
| `yakshascans` | yakshascans | 403 | challenge | BLOCKED | — |
| `yaoibar` | yaoibar | ConnectionError | no | UNAVAILABLE | — |
| `yaoihub` | yaoihub | 523 | no | UNAVAILABLE | — |
| `yaoiscan` | yaoiscan | 403 | challenge | BLOCKED | — |
| `yaoitoon` | yaoitoon | 200 | no | NOT_YET_RESEARCHED | — |
| `zandynofansub` | zandynofansub | ConnectionError | no | UNAVAILABLE | — |
| `zeroscans` | zeroscans | 200 | no | NOT_YET_RESEARCHED | — |
| `zinchanmanga` | zinchanmanga | SSLError | no | UNAVAILABLE | — |
| `zinchanmangacom` | zinchanmangacom | SSLError | no | UNAVAILABLE | — |
| `zinmanga` | zinmanga | 200 | yes | BLOCKED | — |
| `zinmangacom` | zinmangacom | 525 | no | UNAVAILABLE | — |

Machine-readable: `tests/results/source-audit.csv`.

Later search recaptures supersede the older search hashes in `BATCH_01_EVIDENCE.json`; current fixture hashes are in `tests/results/fixture-inventory.json`.

## Browser verification update

The original unsupported ToonGod rationale was incorrect as an architectural claim and is superseded. Fresh HTTP still returns a Cloudflare challenge; no legitimate challenge was completed here. The additional adapter is experimental and runtime-gated. The 15 existing fixture-backed profiles are unchanged. See `BROWSER_VERIFICATION.md`, `BROWSER_ACCESS_INVESTIGATION.json` and the real-device acceptance checklist. Research snapshots below do not prove a native Android session or cleared ToonGod parser.
