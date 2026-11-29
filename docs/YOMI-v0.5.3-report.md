# YOMI v0.5.3 — working catalogues, Mgeko and WEBTOON

**Build date:** 2026-11-28. **Application:** `com.kage.reader`, version 0.5.3, versionCode 10.

## What changed in this build

1. **Two more platforms work end to end:** Mgeko and the official WEBTOON site. Configured connectors are now **53 of 301 declared** (was 39). This is 14 additions, not 53 currently certified working sites; ToonGod remains blocked and Tia Manhwa has a known first-image failure.
2. **MangaDex explains empty hosted lists.** The earlier feed capture for “My Dress-Up Darling” contained 220 external publisher links and 0 hosted chapters; those links cannot be loaded as MangaDex reader pages. The chapter screen now shows a clear explanation rather than the generic unsupported message.
3. **Unavailable sources are no longer a blank wall.** Tapping an unconfigured source tile now shows the recorded reason for that site (connection error, 403, TLS failure, JS-only catalogue, no chapter links, …) and an **Open website** button, so you can try its existing link in your browser (this does not make an unreachable site load).
4. Everything else — application id, database, storage paths, startup fix, and the debug signing key — is unchanged. The unchanged identity, database and signing certificate support an in-place upgrade; installation/data retention was not tested on a device.

## Honest status of the 301 declared sources

| Status | Count | Meaning |
|---|---:|---|
| Connector configured | **53** | Explicit source profiles exist. Most are recorded-response-backed; older blocked or partially working profiles remain configured but are not certified. |
| Reachable, but no verified workflow | 128 | No accepted connector after this sweep. Some are JS-only/custom platforms or incomplete workflows; some require further adapter development. This is not proof they are impossible to implement. |
| Failed the latest probe | 120 | Connection error 28, HTTP 403 31, TLS/SSL error 25, connect timeout 12, read timeout 8, Cloudflare 5xx 14, other 4xx/5xx 2. |

**No source was enabled just because its homepage returned 200.** Claiming “all 300 work” would be false: 120 unconfigured sites failed this sweep, and 128 more still have no accepted adapter. Timeouts/TLS failures do not establish permanent domain death. Every source tile is wired to open its catalogue or an explanation with a website button; this UI behavior was compiled but not exercised on a device.

## The 53 configured sources

allporncomic, apcomics, assortedscans, borutoexplorer, covenscan, decadencescans, Dynasty Scans, euphoriascan, galaxydegenscans, gedecomix, grabberzone, hentaixcomic, hentaixdickgirl, hentaixyuri, hm2d, inventariooculto, kamisamaexplorer, ksgroupscans, lhtranslation, lilymanga, **linewebtoon (WEBTOON)**, manga3asq, mangacrazy, MangaDex, mangadistrict, mangaforfreecom, mangagg, mangalc, mangamaniacs, mangaowlio, mangapill, mangareadorg, mangasushi, mangawow, manhuahot, manhuaplus, manhwaden, manhwatop, **Mgeko**, mundomanhwa, petrotechsociety, richtoscan, ruyamanga, tcbscans, tiamanhwa, ToonGod, Toonily, topcomicporno, topmanhua, tritiniascans, turkcemangaoku, yakshacomics, zinmanga.

### New in v0.5.3 — Mgeko

| Step | Evidence |
|---|---|
| Catalogue | `/jumbo/manga/` returned 72 series cards; the glued rating prefix (`4.8 A Regressor’s Tale of Cultivation`) is stripped from the title. |
| Series page | `h1.novel-title`, synopsis, cover, genres, alt title, status. |
| Chapter list | `/manga/{slug}/all-chapters/` — 41 chapters for the sampled series, newest first. |
| Reader | 23 page images on `imgsrv5.com`; first image HTTP **200 image/jpeg**. |
| Not offered | Search (`/search/` is JavaScript-only) and genre browsing (no server-rendered cards). |

### New in v0.5.3 — WEBTOON (official)

| Step | Evidence |
|---|---|
| Catalogue | 84 daily-ranking cards from the mobile homepage, clean titles and poster covers. |
| Series page | Title, synopsis, genre, author, poster. |
| Chapter list | Public episode API, cursor-paginated, newest first (14 public episodes on the sampled title). |
| Reader | 76 page images from the official viewer; first image HTTP **200 image/jpeg** with the site referer. |
| Not offered | Locked / “Fast Pass” episodes, paid or age-gated chapters. No bypass of any kind is implemented. |

### MangaDex fix in detail

Licensed titles such as “My Dress-Up Darling” publish all 220 chapters as `externalUrl` links to the official publisher. The connector already filtered those (it may not read them), which produced an empty list. It now raises a clear “no hosted English chapters — chapters link to the publisher” state, so the screen explains the situation instead of showing “Chapters (0)” with a disabled button.

## Verification actually performed

| Suite | Result |
|---|---|
| `selfTest` (loopback HTTP) | 32 checks, 0 failures |
| `browserVerificationTest` | 25 checks, 0 failures (simulation only) |
| `correctionTest` | 38 checks, 0 failures |
| `expansionTest` | 5,600 checks, 0 failures |
| `fixtureTest` | 20,224 checks, 0 failures |
| `massTest` (12 recorded Madara sites) | 1,908 checks, 0 failures |
| `newPlatformTest` (Mgeko + WEBTOON) | 487 checks, 0 failures |
| `newPlatformLiveCheck` (public HTTP, native JVM) | Mgeko 72/41/23 pages, WEBTOON 84/14/76 pages, both first images 200 |
| `:app:assembleDebug`, `:app:assembleDebugAndroidTest` | both APKs built |

Interpretation, stated plainly:

- All parser suites run on **recorded site responses**; they prove the parsers match the captured HTML/JSON, not that a site will behave the same tomorrow.
- The live run uses the **real public sites over native HTTP from this machine**. It is not an Android device or emulator run — no device was available, so on-device rendering and scrolling remain unverified.
- Image retrieval proves the first page loads; it does not certify every page of every chapter.

## Build facts

- `com.kage.reader`, versionName 0.5.3, versionCode 10, minSdk 23, targetSdk 35, compileSdk 35.
- Debug certificate SHA-256 `1c7db87c…42bc499` — identical to v0.5.1/v0.5.2, so it upgrades in place.
- `MainActivity.java` and `Ui.java` are byte-identical to the v0.5.1 startup fix; database and storage layout untouched.
- Production changes include: `HttpClient.java` (documented WEBTOON viewer user-agent exception), `MangaDexSource.java` and `SourceException.java` (clear empty-chapter state), `HtmlSource.java` (escape spaces in image URLs), `MgekoSource.java`, `WebtoonSource.java`, `ConnectorFactory.java`, `connector-profiles.json`, `sources.json`, `CatalogScreen.java` (reason + Open website), build files and tests.

## Known limitations

- 120 unconfigured sites failed the latest sweep; 128 further declarations still lack an accepted adapter. They remain unconfigured, not falsely enabled.
- Mgeko has no search; WEBTOON exposes only its daily English ranking page and public episodes.
- HotCabaret Scan was **removed** from the working set: its reader serves `http://` image URLs, which the secure native transport will not load. Its HTTPS copy works, but silently rewriting page links is not something this build does.
- No automated CAPTCHA, Cloudflare, paywall or TLS-verification bypass was added. Existing browser verification can be completed normally by the user, where supported.

## All 301 declarations — current implementation and sweep evidence

“Configured” means registered, not all pages tested or currently reachable. Sweep errors are observations, not permanent death verdicts. A reachable homepage does not establish a complete reading workflow.

| Source ID | Implementation | Capabilities | Latest sweep / evidence |
|---|---|---|---|
| adultwebtoon | No connector | None | Latest homepage probe: ConnectionError |
| allporncomic | Configured: madara | CHAPTERS, DETAILS, PAGES, POPULAR | New recorded parser + Python public workflow and first-image sample; device unverified |
| alonescanlator | No connector | None | Latest homepage probe: HTTP 401 |
| amuy | No connector | None | Latest homepage probe: HTTP 403 |
| anisascans | No connector | None | Latest homepage probe: ConnectionError |
| apcomics | Configured: madara | CHAPTERS, DETAILS, LATEST, PAGES, POPULAR | New recorded parser + Python public workflow and first-image sample; device unverified |
| apollcomics | No connector | None | HTTP workflow probe succeeded; connector fixture and Android tests pending |
| aquamanga | No connector | None | Latest homepage probe: HTTP 403 |
| arabtoons | No connector | None | Access restricted (browser verification or HTTP denial); not bypassed |
| araznovel | No connector | None | Access restricted (browser verification or HTTP denial); not bypassed |
| arcanescans | No connector | None | Homepage reachable; platform workflow not yet identified |
| arcrelight | No connector | None | Homepage reachable; platform workflow not yet identified |
| armageddon | No connector | None | Access restricted (browser verification or HTTP denial); not bypassed |
| arthurscan | No connector | None | Madara workflow failed at: image; pending adapter |
| artlapsa | No connector | None | Homepage reachable; platform workflow not yet identified |
| arvencomics | No connector | None | Latest homepage probe: ReadTimeout |
| aryascans | No connector | None | Latest homepage probe: HTTP 403 |
| asmotoon | No connector | None | Homepage reachable; platform workflow not yet identified |
| assortedscans | Configured: mangadventure | CHAPTERS, DETAILS, PAGES, POPULAR | Earlier fixture/profile evidence; not a refreshed whole-site certification |
| asura | No connector | None | Access restricted (browser verification or HTTP denial); not bypassed |
| atsumaru | No connector | None | Latest homepage probe: HTTP 403 |
| azora | No connector | None | Homepage reachable; platform workflow not yet identified |
| battleinfivesecondsaftermeeting | No connector | None | Homepage reachable; platform workflow not yet identified |
| begatranslation | No connector | None | Latest homepage probe: HTTP 403 |
| bibliopanda | No connector | None | Access restricted (browser verification or HTTP denial); not bypassed |
| bokugentranslation | No connector | None | Latest homepage probe: HTTP 403 |
| boratscans | No connector | None | Latest homepage probe: HTTP 403 |
| borutoexplorer | Configured: madara | CHAPTERS, DETAILS, LATEST, PAGES, POPULAR, FILTERS | Earlier fixture/profile evidence; not a refreshed whole-site certification |
| brainrotcomics | No connector | None | Latest homepage probe: HTTP 403 |
| catmanhwas | No connector | None | Homepage reachable; platform workflow not yet identified |
| cbhentai | No connector | None | Homepage reachable; platform workflow not yet identified |
| cocomic | No connector | None | Access restricted (browser verification or HTTP denial); not bypassed |
| coffeemanga | No connector | None | Latest homepage probe: ConnectionError |
| coffeemangaink | No connector | None | Homepage unavailable (ConnectionError); no implementation invented |
| covenscan | Configured: madara | CHAPTERS, DETAILS, PAGES, POPULAR | Earlier fixture/profile evidence; not a refreshed whole-site certification |
| culturedworks | No connector | None | Latest homepage probe: HTTP 526 |
| darkscans | No connector | None | Homepage reachable; platform workflow not yet identified |
| decadencescans | Configured: madara | CHAPTERS, DETAILS, LATEST, PAGES, POPULAR, SEARCH, FILTERS | Earlier fixture/profile evidence; not a refreshed whole-site certification |
| dragontea | No connector | None | Latest homepage probe: HTTP 403 |
| dragontranslationorg | No connector | None | Homepage reachable; platform workflow not yet identified |
| dynasty | Configured: dynasty | CHAPTERS, DETAILS, PAGES, POPULAR, SEARCH | Earlier fixture/profile evidence; not a refreshed whole-site certification |
| elftoon | No connector | None | Homepage reachable; platform workflow not yet identified |
| emperorscan | No connector | None | Homepage reachable; platform workflow not yet identified |
| empirewebtoon | No connector | None | HTTP workflow probe succeeded; connector fixture and Android tests pending |
| erosscans | No connector | None | Latest homepage probe: ConnectTimeout |
| euphoriascan | Configured: madara | CHAPTERS, DETAILS, PAGES, POPULAR | Earlier fixture/profile evidence; not a refreshed whole-site certification |
| evascans | No connector | None | Homepage reachable; platform workflow not yet identified |
| evilflowers | No connector | None | Latest homepage probe: HTTP 500 |
| firescans | No connector | None | Latest homepage probe: SSLError |
| firstkissmanhua | No connector | None | Latest homepage probe: ConnectTimeout |
| flamecomics | No connector | None | Access restricted (browser verification or HTTP denial); not bypassed |
| flowermangadotnet | No connector | None | Latest homepage probe: HTTP 523 |
| freecomiconline | No connector | None | Latest homepage probe: SSLError |
| freemanga | No connector | None | Homepage reachable; platform workflow not yet identified |
| freemangatop | No connector | None | Homepage reachable; platform workflow not yet identified |
| galaxydegenscans | Configured: madara | CHAPTERS, DETAILS, LATEST, PAGES, POPULAR, SEARCH, FILTERS | Earlier fixture/profile evidence; not a refreshed whole-site certification |
| galaxymanga | No connector | None | Latest homepage probe: SSLError |
| garciamanga | No connector | None | Homepage reachable; platform workflow not yet identified |
| gedecomix | Configured: madara | CHAPTERS, DETAILS, PAGES, POPULAR | New recorded parser + Python public workflow and first-image sample; device unverified |
| ghostscan | No connector | None | Latest homepage probe: ConnectionError |
| gourmetscans | No connector | None | Access restricted (browser verification or HTTP denial); not bypassed |
| grabberzone | Configured: madara | CHAPTERS, DETAILS, LATEST, PAGES, POPULAR, FILTERS | Earlier fixture/profile evidence; not a refreshed whole-site certification |
| haremdekira | No connector | None | Homepage unavailable (ConnectionError); no implementation invented |
| harimanga | No connector | None | Homepage reachable; platform workflow not yet identified |
| harmonyscan | No connector | None | Latest homepage probe: ConnectionError |
| hayalistic | No connector | None | Latest homepage probe: ConnectionError |
| hentai20 | No connector | None | Homepage reachable; platform workflow not yet identified |
| hentai4free | No connector | None | Access restricted (browser verification or HTTP denial); not bypassed |
| hentaimanga | No connector | None | Homepage reachable; platform workflow not yet identified |
| hentaiorigines | No connector | None | Latest homepage probe: ConnectTimeout |
| hentairead | No connector | None | Latest homepage probe: HTTP 403 |
| hentaiteca | No connector | None | Latest homepage probe: HTTP 403 |
| hentaivnplus | No connector | None | Latest homepage probe: HTTP 530 |
| hentaiwebtoon | No connector | None | Homepage reachable; platform workflow not yet identified |
| hentaixcomic | Configured: madara | CHAPTERS, DETAILS, LATEST, PAGES, POPULAR | New recorded parser + Python public workflow and first-image sample; device unverified |
| hentaixdickgirl | Configured: madara | POPULAR, DETAILS, CHAPTERS, PAGES, LATEST, UPDATES, SEARCH, FILTERS | Earlier fixture/profile evidence; not a refreshed whole-site certification |
| hentaixyuri | Configured: madara | CHAPTERS, DETAILS, LATEST, PAGES, POPULAR | New recorded parser + Python public workflow and first-image sample; device unverified |
| hipercool | No connector | None | Latest homepage probe: ConnectionError |
| hiperdex | No connector | None | Access restricted (browser verification or HTTP denial); not bypassed |
| histoiredhentai | No connector | None | Latest homepage probe: ConnectionError |
| hm2d | Configured: madara | POPULAR, DETAILS, CHAPTERS, PAGES, FILTERS | Earlier fixture/profile evidence; not a refreshed whole-site certification |
| hotcabaretscan | No connector | None | Reader returns HTTP-only image URLs; HTTPS copy reachable but connector intentionally does not rewrite page links. Native reading not enabled. |
| imperioscans | No connector | None | Latest homepage probe: ConnectionError |
| inventariooculto | Configured: madara | CHAPTERS, DETAILS, LATEST, PAGES, POPULAR, FILTERS | Earlier fixture/profile evidence; not a refreshed whole-site certification |
| isekaiscanmanga | No connector | None | Latest homepage probe: SSLError |
| isekaiscantop | No connector | None | Latest homepage probe: ReadTimeout |
| jeazscans | No connector | None | Access restricted (browser verification or HTTP denial); not bypassed |
| jimanga | No connector | None | Latest homepage probe: ConnectionError |
| kagane | No connector | None | Access restricted (browser verification or HTTP denial); not bypassed |
| kamisamaexplorer | Configured: madara | CHAPTERS, DETAILS, LATEST, PAGES, POPULAR, FILTERS | Earlier fixture/profile evidence; not a refreshed whole-site certification |
| kappabeast | No connector | None | Homepage reachable; platform workflow not yet identified |
| kedito | No connector | None | Latest homepage probe: ConnectionError |
| kirascans | No connector | None | Latest homepage probe: HTTP 520 |
| kissmangain | No connector | None | Latest homepage probe: HTTP 403 |
| klikmanga | No connector | None | Access restricted (browser verification or HTTP denial); not bypassed |
| ksgroupscans | Configured: madara | CHAPTERS, DETAILS, LATEST, PAGES, POPULAR, SEARCH, FILTERS | Earlier fixture/profile evidence; not a refreshed whole-site certification |
| kunmanga | No connector | None | Access restricted (browser verification or HTTP denial); not bypassed |
| kuroimanga | No connector | None | Access restricted (browser verification or HTTP denial); not bypassed |
| lagoonscans | No connector | None | Access restricted (browser verification or HTTP denial); not bypassed |
| laviniafansub | No connector | None | Latest homepage probe: SSLError |
| lectormangalat | No connector | None | Homepage reachable; platform workflow not yet identified |
| leemiau | No connector | None | Homepage reachable; platform workflow not yet identified |
| lhtranslation | Configured: madara | CHAPTERS, DETAILS, LATEST, PAGES, POPULAR, SEARCH, FILTERS | Earlier fixture/profile evidence; not a refreshed whole-site certification |
| likemanga | No connector | None | Access restricted (browser verification or HTTP denial); not bypassed |
| likemangain | No connector | None | Latest homepage probe: SSLError |
| lilymanga | Configured: madara | CHAPTERS, DETAILS, LATEST, PAGES, POPULAR | New recorded parser + Python public workflow and first-image sample; device unverified |
| linewebtoon | Configured: webtoon | POPULAR, DETAILS, CHAPTERS, PAGES | New recorded parser + native JVM workflow / image HTTP 200 |
| littletyrant | No connector | None | Latest homepage probe: ConnectionError |
| lmtos | No connector | None | Latest homepage probe: ConnectionError |
| madaradex | No connector | None | Access restricted (browser verification or HTTP denial); not bypassed |
| madarascans | No connector | None | Homepage reachable; platform workflow not yet identified |
| maidsecret | No connector | None | Latest homepage probe: SSLError |
| manga18free | No connector | None | Madara workflow failed at: chapters, pages, image; pending adapter |
| manga18fx | No connector | None | Homepage reachable; platform workflow not yet identified |
| manga18x | No connector | None | Access restricted (browser verification or HTTP denial); not bypassed |
| manga3asq | Configured: madara | CHAPTERS, DETAILS, PAGES, POPULAR | Earlier fixture/profile evidence; not a refreshed whole-site certification |
| manga3s | No connector | None | Latest homepage probe: SSLError |
| mangabin | No connector | None | Latest homepage probe: SSLError |
| mangaclash | No connector | None | Latest homepage probe: ConnectionError |
| mangacrab | No connector | None | Access restricted (browser verification or HTTP denial); not bypassed |
| mangacrazy | Configured: madara | CHAPTERS, DETAILS, LATEST, PAGES, POPULAR | Earlier fixture/profile evidence; not a refreshed whole-site certification |
| mangadass | No connector | None | Madara workflow failed at: chapters, pages, image; pending adapter |
| mangadex | Configured: mangadex | CHAPTERS, DETAILS, LATEST, PAGES, POPULAR, SEARCH | Earlier fixture/profile evidence; not a refreshed whole-site certification |
| mangadistrict | Configured: madara | POPULAR, DETAILS, CHAPTERS, PAGES, FILTERS | Earlier fixture/profile evidence; not a refreshed whole-site certification |
| mangafire | No connector | None | Access restricted (browser verification or HTTP denial); not bypassed |
| mangaforfreecom | Configured: madara | CHAPTERS, DETAILS, PAGES, POPULAR | New recorded parser + Python public workflow and first-image sample; device unverified |
| mangaforfreefactorymultilanguage | No connector | None | Madara workflow failed at: chapters, pages, image; pending adapter |
| mangafox | No connector | None | Homepage reachable; platform workflow not yet identified |
| mangafoxfull | No connector | None | Homepage reachable; platform workflow not yet identified |
| mangafreakonline | No connector | None | Latest homepage probe: ConnectionError |
| mangagg | Configured: madara | CHAPTERS, DETAILS, LATEST, PAGES, POPULAR | New recorded parser + Python public workflow and first-image sample; device unverified |
| mangago | No connector | None | Homepage reachable; platform workflow not yet identified |
| mangagojo | No connector | None | Latest homepage probe: ConnectionError |
| mangahentai | No connector | None | Homepage reachable; platform workflow not yet identified |
| mangahub | No connector | None | Access restricted (browser verification or HTTP denial); not bypassed |
| mangakatana | No connector | None | Homepage reachable; platform workflow not yet identified |
| mangalc | Configured: madara | POPULAR, DETAILS, CHAPTERS, PAGES, FILTERS | Earlier fixture/profile evidence; not a refreshed whole-site certification |
| mangalek | No connector | None | Homepage reachable; platform workflow not yet identified |
| mangaleveling | No connector | None | Homepage reachable; platform workflow not yet identified |
| mangalink | No connector | None | Latest homepage probe: HTTP 403 |
| mangamaniacs | Configured: madara | POPULAR, DETAILS, CHAPTERS, PAGES, FILTERS | Earlier fixture/profile evidence; not a refreshed whole-site certification |
| manganato | No connector | None | Homepage reachable; platform workflow not yet identified |
| mangaonlineteam | No connector | None | Latest homepage probe: SSLError |
| mangaowlio | Configured: madara | CHAPTERS, DETAILS, LATEST, PAGES, POPULAR | New recorded parser + Python public workflow and first-image sample; device unverified |
| mangapill | Configured: mangapill | CHAPTERS, DETAILS, LATEST, PAGES, POPULAR, SEARCH | Earlier fixture/profile evidence; not a refreshed whole-site certification |
| mangaread | No connector | None | Latest homepage probe: HTTP 521 |
| mangareader | No connector | None | Latest homepage probe: ReadTimeout |
| mangareadorg | Configured: madara | CHAPTERS, DETAILS, LATEST, PAGES, POPULAR, SEARCH, FILTERS | Earlier fixture/profile evidence; not a refreshed whole-site certification |
| mangaromance | No connector | None | Latest homepage probe: ConnectTimeout |
| mangasehri | No connector | None | Latest homepage probe: ConnectionError |
| mangasnosekai | No connector | None | Latest homepage probe: HTTP 403 |
| mangasushi | Configured: madara | CHAPTERS, DETAILS, LATEST, PAGES, POPULAR, SEARCH, FILTERS | Earlier fixture/profile evidence; not a refreshed whole-site certification |
| mangataro | No connector | None | Homepage reachable; platform workflow not yet identified |
| mangatone | No connector | None | Latest homepage probe: ConnectionError |
| mangatrnet | No connector | None | Latest homepage probe: SSLError |
| mangatuk | No connector | None | Homepage reachable; platform workflow not yet identified |
| mangatxunoriginal | No connector | None | Homepage reachable; platform workflow not yet identified |
| mangatyrant | No connector | None | Latest homepage probe: ConnectTimeout |
| mangawow | Configured: madara | CHAPTERS, DETAILS, LATEST, PAGES, POPULAR | New recorded parser + Python public workflow and first-image sample; device unverified |
| manhastro | No connector | None | Access restricted (browser verification or HTTP denial); not bypassed |
| manhatic | No connector | None | Homepage reachable; platform workflow not yet identified |
| manhuaaz | No connector | None | Latest homepage probe: ConnectTimeout |
| manhuaes | No connector | None | Latest homepage probe: SSLError |
| manhuafast | No connector | None | Latest homepage probe: HTTP 403 |
| manhuafastnet | No connector | None | Latest homepage probe: HTTP 403 |
| manhuaga | No connector | None | Access restricted (browser verification or HTTP denial); not bypassed |
| manhuahot | Configured: madara | POPULAR, DETAILS, CHAPTERS, PAGES, LATEST, UPDATES, FILTERS | Earlier fixture/profile evidence; not a refreshed whole-site certification |
| manhuanext | No connector | None | Madara workflow failed at: pages, image; pending adapter |
| manhuaplus | Configured: madara | CHAPTERS, DETAILS, LATEST, PAGES, POPULAR, FILTERS | Earlier fixture/profile evidence; not a refreshed whole-site certification |
| manhuarm | No connector | None | Latest homepage probe: ConnectionError |
| manhuascanus | No connector | None | Latest homepage probe: ConnectionError |
| manhuatop | No connector | None | Access restricted (browser verification or HTTP denial); not bypassed |
| manhuaus | No connector | None | Latest homepage probe: HTTP 403 |
| manhuazonghe | No connector | None | Latest homepage probe: HTTP 503 |
| manhwa18org | No connector | None | Latest homepage probe: SSLError |
| manhwa68 | No connector | None | Latest homepage probe: HTTP 503 |
| manhwaden | Configured: madara | CHAPTERS, DETAILS, LATEST, PAGES, POPULAR | Earlier fixture/profile evidence; not a refreshed whole-site certification |
| manhwahentai | No connector | None | Latest homepage probe: SSLError |
| manhwahentaime | No connector | None | Homepage reachable; platform workflow not yet identified |
| manhwamanhua | No connector | None | Latest homepage probe: ConnectionError |
| manhwaread | No connector | None | Latest homepage probe: HTTP 403 |
| manhwasmen | No connector | None | Latest homepage probe: ConnectTimeout |
| manhwatoon | No connector | None | Homepage reachable; platform workflow not yet identified |
| manhwatop | Configured: madara | CHAPTERS, DETAILS, LATEST, PAGES, POPULAR | Earlier fixture/profile evidence; not a refreshed whole-site certification |
| manhwax | No connector | None | Homepage reachable; platform workflow not yet identified |
| manycomic | No connector | None | Homepage reachable; platform workflow not yet identified |
| manytoon | No connector | None | Homepage reachable; platform workflow not yet identified |
| manytoonme | No connector | None | Homepage reachable; platform workflow not yet identified |
| mihentai | No connector | None | Homepage reachable; platform workflow not yet identified |
| milftoon | No connector | None | Access restricted (browser verification or HTTP denial); not bypassed |
| millascan | No connector | None | Latest homepage probe: HTTP 403 |
| montetai | No connector | None | Homepage reachable; platform workflow not yet identified |
| mryaoi | No connector | None | Homepage reachable; platform workflow not yet identified |
| mugiwarasoficial | No connector | None | Latest homepage probe: HTTP 403 |
| mundomanhwa | Configured: madara | POPULAR, DETAILS, CHAPTERS, PAGES, FILTERS | Earlier fixture/profile evidence; not a refreshed whole-site certification |
| murimscan | No connector | None | Latest homepage probe: HTTP 403 |
| nikatoons | No connector | None | Latest homepage probe: ReadTimeout |
| ninjascan | No connector | None | Madara workflow failed at: search; pending adapter |
| niverafansub | No connector | None | Homepage reachable; platform workflow not yet identified |
| noblessetranslations | No connector | None | Latest homepage probe: HTTP 523 |
| nocturnesummer | No connector | None | Access restricted (browser verification or HTTP denial); not bypassed |
| noindexscan | No connector | None | Homepage reachable; platform workflow not yet identified |
| novelcrow | No connector | None | Latest homepage probe: HTTP 403 |
| novelmic | No connector | None | Latest homepage probe: SSLError |
| noxenscans | No connector | None | Latest homepage probe: SSLError |
| omegascans | No connector | None | Homepage reachable; platform workflow not yet identified |
| pantheonscan | No connector | None | Madara workflow failed at: chapters, pages, image; pending adapter |
| paradisebl | No connector | None | Latest homepage probe: HTTP 403 |
| paritehaber | No connector | None | Latest homepage probe: HTTP 521 |
| pawmanga | No connector | None | Homepage reachable; platform workflow not yet identified |
| petrotechsociety | Configured: madara | POPULAR, DETAILS, CHAPTERS, PAGES, FILTERS | Earlier fixture/profile evidence; not a refreshed whole-site certification |
| piedpiperfansubyy | No connector | None | Latest homepage probe: ReadTimeout |
| platinumcrown | No connector | None | Homepage reachable; platform workflow not yet identified |
| plutoscans | No connector | None | Latest homepage probe: SSLError |
| pomanga | No connector | None | Latest homepage probe: SSLError |
| rackusreads | No connector | None | Homepage reachable; platform workflow not yet identified |
| ragnarokscanlation | No connector | None | Access restricted (browser verification or HTTP denial); not bypassed |
| ravenscans | No connector | None | Latest homepage probe: HTTP 403 |
| rawdex | No connector | None | Homepage reachable; platform workflow not yet identified |
| razure | No connector | None | Latest homepage probe: ReadTimeout |
| rdscans | No connector | None | Madara workflow failed at: chapters, pages, image; pending adapter |
| readfreecomics | No connector | None | Homepage reachable; platform workflow not yet identified |
| resetscans | No connector | None | Latest homepage probe: ConnectionError |
| restscans | No connector | None | Latest homepage probe: HTTP 526 |
| retsu | No connector | None | Latest homepage probe: SSLError |
| richtoscan | Configured: madara | POPULAR, DETAILS, CHAPTERS, PAGES, LATEST, UPDATES, FILTERS | Earlier fixture/profile evidence; not a refreshed whole-site certification |
| rizzcomic | No connector | None | Latest homepage probe: ConnectTimeout |
| rizzfables | No connector | None | Homepage reachable; platform workflow not yet identified |
| rokaricomics | No connector | None | Homepage reachable; platform workflow not yet identified |
| rosesquadscans | No connector | None | Homepage reachable; platform workflow not yet identified |
| ruyamanga | Configured: madara | POPULAR, DETAILS, CHAPTERS, PAGES, LATEST, UPDATES, FILTERS | Earlier fixture/profile evidence; not a refreshed whole-site certification |
| s2manga | No connector | None | Access restricted (browser verification or HTTP denial); not bypassed |
| sectscans | No connector | None | Latest homepage probe: ConnectTimeout |
| seitacelestial | No connector | None | Latest homepage probe: SSLError |
| seraphicdeviltryfactorymultilanguage | No connector | None | HTTP workflow probe succeeded; connector fixture and Android tests pending |
| setsuscans | No connector | None | Latest homepage probe: HTTP 403 |
| shibamanga | No connector | None | Homepage reachable; platform workflow not yet identified |
| shootingstarscans | No connector | None | Latest homepage probe: HTTP 521 |
| sitemanga | No connector | None | Latest homepage probe: ConnectTimeout |
| skymanga | No connector | None | Latest homepage probe: ConnectionError |
| sleepytranslations | No connector | None | HTTP workflow probe succeeded; connector fixture and Android tests pending |
| spanishseraphicdeviltrycom | No connector | None | HTTP workflow probe succeeded; connector fixture and Android tests pending |
| spiderscans | No connector | None | Latest homepage probe: ConnectTimeout |
| spmanhwa | No connector | None | Homepage reachable; platform workflow not yet identified |
| stonescape | No connector | None | Homepage reachable; platform workflow not yet identified |
| summanga | No connector | None | Latest homepage probe: SSLError |
| summertoon | No connector | None | Latest homepage probe: ReadTimeout |
| tankouhentai | No connector | None | HTTP workflow probe succeeded; connector fixture and Android tests pending |
| tapas | No connector | None | Homepage reachable; platform workflow not yet identified |
| tappytoonnet | No connector | None | Homepage reachable; platform workflow not yet identified |
| tatakaescan | No connector | None | Homepage unavailable (ConnectionError); no implementation invented |
| tcbscans | Configured: tcb | CHAPTERS, DETAILS, PAGES, POPULAR | Earlier fixture/profile evidence; not a refreshed whole-site certification |
| templescanesp | No connector | None | Latest homepage probe: SSLError |
| tercoscans | No connector | None | Homepage reachable; platform workflow not yet identified |
| territoriolealtad | No connector | None | Homepage reachable; platform workflow not yet identified |
| theblank | No connector | None | Latest homepage probe: HTTP 403 |
| tiamanhwa | Configured: madara | POPULAR, DETAILS, CHAPTERS, PAGES, FILTERS | Recorded parser; known first-image HTTP 400 unresolved |
| timenaight | No connector | None | Latest homepage probe: SSLError |
| tonizutoon | No connector | None | Madara workflow failed at: search; pending adapter |
| toonchill | No connector | None | Homepage unavailable (ConnectTimeout); no implementation invented |
| toongod | Configured: toongod | POPULAR, LATEST, SEARCH, DETAILS, CHAPTERS, PAGES, FILTERS | Experimental profile; known 403/browser verification unresolved |
| toonily | Configured: madara | POPULAR, DETAILS, CHAPTERS, PAGES, LATEST, UPDATES, SEARCH, FILTERS | Earlier fixture/profile evidence; not a refreshed whole-site certification |
| toonizy | No connector | None | Madara workflow failed at: details; pending adapter |
| topcomicporno | Configured: madara | CHAPTERS, DETAILS, LATEST, PAGES, POPULAR, SEARCH | New recorded parser + Python public workflow and first-image sample; device unverified |
| topmanhua | Configured: madara | CHAPTERS, DETAILS, LATEST, PAGES, POPULAR | Earlier fixture/profile evidence; not a refreshed whole-site certification |
| topmanhuanet | No connector | None | Access restricted (browser verification or HTTP denial); not bypassed |
| topreadmanhwa | No connector | None | Homepage reachable; platform workflow not yet identified |
| tritiniascans | Configured: madara | CHAPTERS, DETAILS, LATEST, PAGES, POPULAR | Earlier fixture/profile evidence; not a refreshed whole-site certification |
| truyentranhdammy | No connector | None | Access restricted (browser verification or HTTP denial); not bypassed |
| truyenvn | No connector | None | Latest homepage probe: ReadTimeout |
| turkcemangaoku | Configured: madara | CHAPTERS, DETAILS, LATEST, PAGES, POPULAR | Earlier fixture/profile evidence; not a refreshed whole-site certification |
| utoon | No connector | None | Homepage reachable; platform workflow not yet identified |
| vermanhwas | No connector | None | Latest homepage probe: HTTP 403 |
| voyceme | No connector | None | Homepage reachable; platform workflow not yet identified |
| vyvymangaorg | No connector | None | Latest homepage probe: ConnectionError |
| wearehunger | No connector | None | Latest homepage probe: ConnectTimeout |
| webdexscans | No connector | None | Access restricted (browser verification or HTTP denial); not bypassed |
| webniichan | No connector | None | Access restricted (browser verification or HTTP denial); not bypassed |
| webtoonhatti | No connector | None | Latest homepage probe: HTTP 403 |
| webtoonscan | No connector | None | Latest homepage probe: ConnectionError |
| webtoontr | No connector | None | Madara workflow failed at: pages, image; pending adapter |
| webtoonxyz | No connector | None | Homepage reachable; platform workflow not yet identified |
| weebcentral | No connector | None | Access restricted (browser verification or HTTP denial); not bypassed |
| whalemanga | No connector | None | Access restricted (browser verification or HTTP denial); not bypassed |
| witchscans | No connector | None | Latest homepage probe: ConnectionError |
| woopread | No connector | None | Access restricted (browser verification or HTTP denial); not bypassed |
| wuxiaworld | No connector | None | Latest homepage probe: HTTP 503 |
| xmanga | No connector | None | Latest homepage probe: HTTP 403 |
| yakshacomics | Configured: madara | CHAPTERS, DETAILS, LATEST, PAGES, POPULAR, FILTERS | Earlier fixture/profile evidence; not a refreshed whole-site certification |
| yakshascans | No connector | None | Latest homepage probe: HTTP 403 |
| yaoibar | No connector | None | Latest homepage probe: ConnectionError |
| yaoihub | No connector | None | Latest homepage probe: HTTP 523 |
| yaoiscan | No connector | None | Latest homepage probe: HTTP 403 |
| yaoitoon | No connector | None | Homepage reachable; platform workflow not yet identified |
| zandynofansub | No connector | None | Latest homepage probe: ConnectionError |
| zeroscans | No connector | None | Homepage reachable; platform workflow not yet identified |
| zinchanmanga | No connector | None | Latest homepage probe: SSLError |
| zinchanmangacom | No connector | None | Latest homepage probe: SSLError |
| zinmanga | Configured: madara | CHAPTERS, DETAILS, LATEST, PAGES, POPULAR | New recorded parser + Python public workflow and first-image sample; device unverified |
| zinmangacom | No connector | None | Latest homepage probe: HTTP 525 |
| mgeko | Configured: mgeko | POPULAR, DETAILS, CHAPTERS, PAGES, LATEST | New recorded parser + native JVM workflow / image HTTP 200 |
