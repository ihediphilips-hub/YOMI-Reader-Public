# YOMI v0.5.4 — five more sources, and an honest answer about the rest

**Build date:** 2026-11-28. **Application:** `com.kage.reader`, 0.5.4, versionCode 11. **Configured: 58 of 301.**

## 1. What I actually fixed in this build

I built one more theme adapter — **MangaStream / MangaThemesia**, a very common WordPress manga theme (`.listupd`/`.bsx` cards, `#chapterlist`, `#readerarea`) — and audited it site by site. Five sites now work end to end:

| Site | Cards | Chapters sampled | Reader pages | First image | Search |
|---|---:|---:|---:|---|---|
| Rokari Comics (rokaricomics) | 40 | 25 | 17 | 200 image/jpeg | yes |
| Rackus Reads | 58 | 90 | 9 | 200 image/webp | yes |
| Rizz Fables | 174 | 127 | 21 | 200 image/webp | not offered |
| Hentai20 (18+) | 60 | 30 | 25 | 200 image/jpeg | yes |
| Mihentai (18+) | 60 | 1 | 31 | 200 image/webp | yes |

Each one has recorded catalogue/details/chapters/reader fixtures plus 448 assertions, and the live capture above was taken from the real sites today. This is evidence of a working parser, not a promise that a site will not change.

Total moved from 53 to **58** configured sources.

## 2. The 120 failed requests — why code cannot fix most of them

I re-probed all 120 with a real desktop browser identity (not the app's agent string) and inspected their TLS certificates. Result:

| Cause | Count | Can a client fix it? |
|---|---:|---|
| HTTP 403 (WAF / geo / hotlink protection) | 30 | **No** from here. The server refuses this network. A phone on a different network may be allowed — that is testable only from your device. |
| Connection refused / host down (ConnectionError) | 28 | **No.** The domain does not accept connections. |
| TLS certificate not verifiable | 25 | **No, and must not be.** 22 send an incomplete certificate chain, 1 is self-signed, 2 fail the handshake. Bypassing that is exactly the attack TLS prevents. |
| Connect timeout | 12 | **No.** No response in 8 s. |
| Read timeout | 7 | **No.** Server accepts then stalls. |
| Cloudflare 5xx (520/521/523/525/526/530) | 9 | **No.** The origin is broken or its certificate is invalid at Cloudflare's edge. |
| HTTP 503 | 3 | **No.** Server says unavailable. |
| HTTP 401 / 500 | 2 | **No.** Authentication required / server error. |
| 200 but an empty JavaScript shell (4 sites) | 4 | Only with a real browser engine and a site-specific script reader — no content is served to any HTTP client. |

Concrete proof that these are not parser bugs: several now redirect to parking or casino pages (`webniichan` → expireddomains.com, `shibamanga` → a slot site, `tatakaescan` → mega288, `platinumcrown` → hokiperdana). No connector can make a sold domain serve manga again.

## 3. The 128 with no adapter — what is really needed

I fingerprinted all 128 homepages this build:

| Cluster | Count | Status |
|---|---:|---|
| Madara (`.page-item-detail`, `#manga-chapters-holder`) | 39 | 36 already had profiles; of the rest, 3 parse correctly (manhuanext, klikmanga, hotcabaretscan) but publish `http://` reader image URLs, which the secure reader refuses. |
| MangaStream / MangaThemesia (`.listupd .bsx`) | 11 | **5 enabled in this build.** 6 need a JavaScript `ts_reader.run({...})` image extractor or serve no server-rendered cards. |
| No recognisable theme (custom platforms, JS-only apps, bot walls, parked pages) | 74 | Each needs its own adapter: capture, selector design, fixtures, negative tests. Roughly 1–2 hours of careful work per site. |
| Other known engines (WPManga, Keyoapp, FoolSlide) | 4 | Detected but no site passed a full workflow yet. |

That is the honest arithmetic: **theme adapters scale** (one adapter, N sites, exactly what I did here), **bespoke platforms do not**.

## 4. If you want me to keep going

Best return on effort, in order:

1. **`ts_reader` image extractor** — unlocks up to 6 of the 11 MangaStream sites in one adapter (evascans, lagoonscans, leemiau, madarascans, manga18fx, manhwax).
2. **Documented HTTPS upgrade for reader images** — recovers the 3 Madara sites whose pages link `http://` images while the `https://` copy returns identical bytes (verified for hotcabaretscan).
3. **Your phone's network for the 403 cluster** — if a site opens in your browser but not in YOMI, send me the saved page and I will adapt it. If it does not open in the browser either, no adapter will help.
4. **Bespoke platforms, batch by batch** — I can do 3–5 per delivery with fixtures and tests, not 74 at once.

What I will not do: enable a site because it responded 200, ship a parser that has never seen the real page, or bypass TLS, CAPTCHA, geoblocks or paywalls.

## 5. Verification performed

| Suite | Result |
|---|---|
| selfTest | 32 checks, 0 failures |
| browserVerificationTest | 25 checks, 0 failures (simulation) |
| correctionTest | 38 checks, 0 failures |
| expansionTest | 5,600 checks, 0 failures |
| fixtureTest | 20,224 checks, 0 failures |
| massTest (12 Madara sites) | 1,908 checks, 0 failures |
| newPlatformTest (Mgeko + WEBTOON) | 487 checks, 0 failures |
| mangaStreamTest (5 new sites) | 448 checks, 0 failures |
| assembleDebug / assembleDebugAndroidTest | both built |

All parser suites run on recorded responses. Live captures were made from this machine over public HTTP; no Android device or emulator was available, so on-device rendering is still unverified. Same debug signing key as v0.5.1–v0.5.3, so it upgrades in place.

## 6. Status of all 301 declarations

“Configured” is not a certification. Sweep results are observations from 2026-11-28, not permanent verdicts.

| Source ID | Implementation | Capabilities | Latest evidence |
|---|---|---|---|
| adultwebtoon | No connector | None | Re-probe ConnectionError |
| allporncomic | Configured: madara | CHAPTERS, DETAILS, PAGES, POPULAR | Configured profile; earlier fixture evidence, not a refreshed certification |
| alonescanlator | No connector | None | Re-probe HTTP 401 |
| amuy | No connector | None | Re-probe HTTP 403 |
| anisascans | No connector | None | Re-probe ConnectionError |
| apcomics | Configured: madara | CHAPTERS, DETAILS, LATEST, PAGES, POPULAR | Configured profile; earlier fixture evidence, not a refreshed certification |
| apollcomics | No connector | None | No accepted connector |
| aquamanga | No connector | None | Re-probe HTTP 403 |
| arabtoons | No connector | None | No accepted connector |
| araznovel | No connector | None | No accepted connector |
| arcanescans | No connector | None | No accepted connector |
| arcrelight | No connector | None | No accepted connector |
| armageddon | No connector | None | No accepted connector |
| arthurscan | No connector | None | No accepted connector |
| artlapsa | No connector | None | No accepted connector |
| arvencomics | No connector | None | 200 but no server-rendered catalogue |
| aryascans | No connector | None | Re-probe HTTP 403 |
| asmotoon | No connector | None | No accepted connector |
| assortedscans | Configured: mangadventure | CHAPTERS, DETAILS, PAGES, POPULAR | Configured profile; earlier fixture evidence, not a refreshed certification |
| asura | No connector | None | No accepted connector |
| atsumaru | No connector | None | Re-probe HTTP 403 |
| azora | No connector | None | No accepted connector |
| battleinfivesecondsaftermeeting | No connector | None | No accepted connector |
| begatranslation | No connector | None | Re-probe HTTP 403 |
| bibliopanda | No connector | None | No accepted connector |
| bokugentranslation | No connector | None | Re-probe HTTP 403 |
| boratscans | No connector | None | Re-probe HTTP 403 |
| borutoexplorer | Configured: madara | CHAPTERS, DETAILS, LATEST, PAGES, POPULAR, FILTERS | Configured profile; earlier fixture evidence, not a refreshed certification |
| brainrotcomics | No connector | None | Re-probe HTTP 403 |
| catmanhwas | No connector | None | No accepted connector |
| cbhentai | No connector | None | No accepted connector |
| cocomic | No connector | None | No accepted connector |
| coffeemanga | No connector | None | Re-probe ConnectionError |
| coffeemangaink | No connector | None | No accepted connector |
| covenscan | Configured: madara | CHAPTERS, DETAILS, PAGES, POPULAR | Configured profile; earlier fixture evidence, not a refreshed certification |
| culturedworks | No connector | None | Re-probe HTTP 526 |
| darkscans | No connector | None | No accepted connector |
| decadencescans | Configured: madara | CHAPTERS, DETAILS, LATEST, PAGES, POPULAR, SEARCH, FILTERS | Configured profile; earlier fixture evidence, not a refreshed certification |
| dragontea | No connector | None | Re-probe HTTP 403 |
| dragontranslationorg | No connector | None | No accepted connector |
| dynasty | Configured: dynasty | CHAPTERS, DETAILS, PAGES, POPULAR, SEARCH | Configured profile; earlier fixture evidence, not a refreshed certification |
| elftoon | No connector | None | No accepted connector |
| emperorscan | No connector | None | No accepted connector |
| empirewebtoon | No connector | None | No accepted connector |
| erosscans | No connector | None | Re-probe ConnectTimeout |
| euphoriascan | Configured: madara | CHAPTERS, DETAILS, PAGES, POPULAR | Configured profile; earlier fixture evidence, not a refreshed certification |
| evascans | No connector | None | No accepted connector |
| evilflowers | No connector | None | Re-probe HTTP 500 |
| firescans | No connector | None | Re-probe SSLError |
| firstkissmanhua | No connector | None | Re-probe ConnectTimeout |
| flamecomics | No connector | None | No accepted connector |
| flowermangadotnet | No connector | None | Re-probe ReadTimeout |
| freecomiconline | No connector | None | Re-probe SSLError |
| freemanga | No connector | None | No accepted connector |
| freemangatop | No connector | None | No accepted connector |
| galaxydegenscans | Configured: madara | CHAPTERS, DETAILS, LATEST, PAGES, POPULAR, SEARCH, FILTERS | Configured profile; earlier fixture evidence, not a refreshed certification |
| galaxymanga | No connector | None | Re-probe SSLError |
| garciamanga | No connector | None | No accepted connector |
| gedecomix | Configured: madara | CHAPTERS, DETAILS, PAGES, POPULAR | Configured profile; earlier fixture evidence, not a refreshed certification |
| ghostscan | No connector | None | Re-probe ConnectionError |
| gourmetscans | No connector | None | No accepted connector |
| grabberzone | Configured: madara | CHAPTERS, DETAILS, LATEST, PAGES, POPULAR, FILTERS | Configured profile; earlier fixture evidence, not a refreshed certification |
| haremdekira | No connector | None | No accepted connector |
| harimanga | No connector | None | No accepted connector |
| harmonyscan | No connector | None | Re-probe ConnectionError |
| hayalistic | No connector | None | Re-probe ConnectionError |
| hentai20 | Configured: mangastream | POPULAR, DETAILS, CHAPTERS, PAGES, SEARCH | MangaStream theme; recorded fixtures + live capture; Android unverified |
| hentai4free | No connector | None | No accepted connector |
| hentaimanga | No connector | None | No accepted connector |
| hentaiorigines | No connector | None | Re-probe ConnectTimeout |
| hentairead | No connector | None | Re-probe HTTP 403 |
| hentaiteca | No connector | None | Re-probe HTTP 403 |
| hentaivnplus | No connector | None | Re-probe HTTP 530 |
| hentaiwebtoon | No connector | None | No accepted connector |
| hentaixcomic | Configured: madara | CHAPTERS, DETAILS, LATEST, PAGES, POPULAR | Configured profile; earlier fixture evidence, not a refreshed certification |
| hentaixdickgirl | Configured: madara | POPULAR, DETAILS, CHAPTERS, PAGES, LATEST, UPDATES, SEARCH, FILTERS | Configured profile; earlier fixture evidence, not a refreshed certification |
| hentaixyuri | Configured: madara | CHAPTERS, DETAILS, LATEST, PAGES, POPULAR | Configured profile; earlier fixture evidence, not a refreshed certification |
| hipercool | No connector | None | Re-probe ConnectionError |
| hiperdex | No connector | None | No accepted connector |
| histoiredhentai | No connector | None | Re-probe ConnectionError |
| hm2d | Configured: madara | POPULAR, DETAILS, CHAPTERS, PAGES, FILTERS | Configured profile; earlier fixture evidence, not a refreshed certification |
| hotcabaretscan | No connector | None | No accepted connector |
| imperioscans | No connector | None | Re-probe ConnectionError |
| inventariooculto | Configured: madara | CHAPTERS, DETAILS, LATEST, PAGES, POPULAR, FILTERS | Configured profile; earlier fixture evidence, not a refreshed certification |
| isekaiscanmanga | No connector | None | Re-probe SSLError |
| isekaiscantop | No connector | None | Re-probe ReadTimeout |
| jeazscans | No connector | None | No accepted connector |
| jimanga | No connector | None | Re-probe ConnectionError |
| kagane | No connector | None | No accepted connector |
| kamisamaexplorer | Configured: madara | CHAPTERS, DETAILS, LATEST, PAGES, POPULAR, FILTERS | Configured profile; earlier fixture evidence, not a refreshed certification |
| kappabeast | No connector | None | No accepted connector |
| kedito | No connector | None | Re-probe ConnectionError |
| kirascans | No connector | None | Re-probe HTTP 520 |
| kissmangain | No connector | None | Re-probe HTTP 403 |
| klikmanga | No connector | None | No accepted connector |
| ksgroupscans | Configured: madara | CHAPTERS, DETAILS, LATEST, PAGES, POPULAR, SEARCH, FILTERS | Configured profile; earlier fixture evidence, not a refreshed certification |
| kunmanga | No connector | None | No accepted connector |
| kuroimanga | No connector | None | No accepted connector |
| lagoonscans | No connector | None | No accepted connector |
| laviniafansub | No connector | None | Re-probe SSLError |
| lectormangalat | No connector | None | No accepted connector |
| leemiau | No connector | None | No accepted connector |
| lhtranslation | Configured: madara | CHAPTERS, DETAILS, LATEST, PAGES, POPULAR, SEARCH, FILTERS | Configured profile; earlier fixture evidence, not a refreshed certification |
| likemanga | No connector | None | No accepted connector |
| likemangain | No connector | None | Re-probe SSLError |
| lilymanga | Configured: madara | CHAPTERS, DETAILS, LATEST, PAGES, POPULAR | Configured profile; earlier fixture evidence, not a refreshed certification |
| linewebtoon | Configured: webtoon | POPULAR, DETAILS, CHAPTERS, PAGES | WEBTOON platform; recorded fixtures + live workflow (84 cards / 14 episodes / 76 pages) |
| littletyrant | No connector | None | Re-probe ConnectionError |
| lmtos | No connector | None | Re-probe ConnectionError |
| madaradex | No connector | None | No accepted connector |
| madarascans | No connector | None | No accepted connector |
| maidsecret | No connector | None | Re-probe SSLError |
| manga18free | No connector | None | No accepted connector |
| manga18fx | No connector | None | No accepted connector |
| manga18x | No connector | None | No accepted connector |
| manga3asq | Configured: madara | CHAPTERS, DETAILS, PAGES, POPULAR | Configured profile; earlier fixture evidence, not a refreshed certification |
| manga3s | No connector | None | Re-probe SSLError |
| mangabin | No connector | None | Re-probe SSLError |
| mangaclash | No connector | None | Re-probe ConnectionError |
| mangacrab | No connector | None | No accepted connector |
| mangacrazy | Configured: madara | CHAPTERS, DETAILS, LATEST, PAGES, POPULAR | Configured profile; earlier fixture evidence, not a refreshed certification |
| mangadass | No connector | None | No accepted connector |
| mangadex | Configured: mangadex | CHAPTERS, DETAILS, LATEST, PAGES, POPULAR, SEARCH | Configured profile; earlier fixture evidence, not a refreshed certification |
| mangadistrict | Configured: madara | POPULAR, DETAILS, CHAPTERS, PAGES, FILTERS | Configured profile; earlier fixture evidence, not a refreshed certification |
| mangafire | No connector | None | No accepted connector |
| mangaforfreecom | Configured: madara | CHAPTERS, DETAILS, PAGES, POPULAR | Configured profile; earlier fixture evidence, not a refreshed certification |
| mangaforfreefactorymultilanguage | No connector | None | No accepted connector |
| mangafox | No connector | None | No accepted connector |
| mangafoxfull | No connector | None | No accepted connector |
| mangafreakonline | No connector | None | Re-probe ConnectionError |
| mangagg | Configured: madara | CHAPTERS, DETAILS, LATEST, PAGES, POPULAR | Configured profile; earlier fixture evidence, not a refreshed certification |
| mangago | No connector | None | No accepted connector |
| mangagojo | No connector | None | Re-probe ConnectionError |
| mangahentai | No connector | None | No accepted connector |
| mangahub | No connector | None | No accepted connector |
| mangakatana | No connector | None | No accepted connector |
| mangalc | Configured: madara | POPULAR, DETAILS, CHAPTERS, PAGES, FILTERS | Configured profile; earlier fixture evidence, not a refreshed certification |
| mangalek | No connector | None | No accepted connector |
| mangaleveling | No connector | None | No accepted connector |
| mangalink | No connector | None | Re-probe HTTP 403 |
| mangamaniacs | Configured: madara | POPULAR, DETAILS, CHAPTERS, PAGES, FILTERS | Configured profile; earlier fixture evidence, not a refreshed certification |
| manganato | No connector | None | No accepted connector |
| mangaonlineteam | No connector | None | Re-probe SSLError |
| mangaowlio | Configured: madara | CHAPTERS, DETAILS, LATEST, PAGES, POPULAR | Configured profile; earlier fixture evidence, not a refreshed certification |
| mangapill | Configured: mangapill | CHAPTERS, DETAILS, LATEST, PAGES, POPULAR, SEARCH | Configured profile; earlier fixture evidence, not a refreshed certification |
| mangaread | No connector | None | Re-probe HTTP 521 |
| mangareader | No connector | None | Re-probe ReadTimeout |
| mangareadorg | Configured: madara | CHAPTERS, DETAILS, LATEST, PAGES, POPULAR, SEARCH, FILTERS | Configured profile; earlier fixture evidence, not a refreshed certification |
| mangaromance | No connector | None | Re-probe ConnectTimeout |
| mangasehri | No connector | None | Re-probe ConnectionError |
| mangasnosekai | No connector | None | Re-probe HTTP 403 |
| mangasushi | Configured: madara | CHAPTERS, DETAILS, LATEST, PAGES, POPULAR, SEARCH, FILTERS | Configured profile; earlier fixture evidence, not a refreshed certification |
| mangataro | No connector | None | No accepted connector |
| mangatone | No connector | None | Re-probe ConnectionError |
| mangatrnet | No connector | None | Re-probe SSLError |
| mangatuk | No connector | None | No accepted connector |
| mangatxunoriginal | No connector | None | No accepted connector |
| mangatyrant | No connector | None | Re-probe ConnectTimeout |
| mangawow | Configured: madara | CHAPTERS, DETAILS, LATEST, PAGES, POPULAR | Configured profile; earlier fixture evidence, not a refreshed certification |
| manhastro | No connector | None | No accepted connector |
| manhatic | No connector | None | No accepted connector |
| manhuaaz | No connector | None | Re-probe ConnectTimeout |
| manhuaes | No connector | None | Re-probe SSLError |
| manhuafast | No connector | None | Re-probe HTTP 403 |
| manhuafastnet | No connector | None | Re-probe HTTP 403 |
| manhuaga | No connector | None | No accepted connector |
| manhuahot | Configured: madara | POPULAR, DETAILS, CHAPTERS, PAGES, LATEST, UPDATES, FILTERS | Configured profile; earlier fixture evidence, not a refreshed certification |
| manhuanext | No connector | None | No accepted connector |
| manhuaplus | Configured: madara | CHAPTERS, DETAILS, LATEST, PAGES, POPULAR, FILTERS | Configured profile; earlier fixture evidence, not a refreshed certification |
| manhuarm | No connector | None | Re-probe ConnectionError |
| manhuascanus | No connector | None | Re-probe ConnectionError |
| manhuatop | No connector | None | No accepted connector |
| manhuaus | No connector | None | Re-probe HTTP 403 |
| manhuazonghe | No connector | None | Re-probe HTTP 503 |
| manhwa18org | No connector | None | Re-probe SSLError |
| manhwa68 | No connector | None | Re-probe HTTP 503 |
| manhwaden | Configured: madara | CHAPTERS, DETAILS, LATEST, PAGES, POPULAR | Configured profile; earlier fixture evidence, not a refreshed certification |
| manhwahentai | No connector | None | Re-probe SSLError |
| manhwahentaime | No connector | None | No accepted connector |
| manhwamanhua | No connector | None | Re-probe ConnectionError |
| manhwaread | No connector | None | Re-probe HTTP 403 |
| manhwasmen | No connector | None | Re-probe ConnectTimeout |
| manhwatoon | No connector | None | No accepted connector |
| manhwatop | Configured: madara | CHAPTERS, DETAILS, LATEST, PAGES, POPULAR | Configured profile; earlier fixture evidence, not a refreshed certification |
| manhwax | No connector | None | No accepted connector |
| manycomic | No connector | None | No accepted connector |
| manytoon | No connector | None | No accepted connector |
| manytoonme | No connector | None | No accepted connector |
| mihentai | Configured: mangastream | POPULAR, DETAILS, CHAPTERS, PAGES, SEARCH | MangaStream theme; recorded fixtures + live capture; Android unverified |
| milftoon | No connector | None | No accepted connector |
| millascan | No connector | None | Re-probe HTTP 403 |
| montetai | No connector | None | No accepted connector |
| mryaoi | No connector | None | No accepted connector |
| mugiwarasoficial | No connector | None | 200 but no server-rendered catalogue |
| mundomanhwa | Configured: madara | POPULAR, DETAILS, CHAPTERS, PAGES, FILTERS | Configured profile; earlier fixture evidence, not a refreshed certification |
| murimscan | No connector | None | Re-probe HTTP 403 |
| nikatoons | No connector | None | Re-probe ReadTimeout |
| ninjascan | No connector | None | No accepted connector |
| niverafansub | No connector | None | No accepted connector |
| noblessetranslations | No connector | None | Re-probe HTTP 523 |
| nocturnesummer | No connector | None | No accepted connector |
| noindexscan | No connector | None | No accepted connector |
| novelcrow | No connector | None | Re-probe HTTP 403 |
| novelmic | No connector | None | Re-probe SSLError |
| noxenscans | No connector | None | Re-probe SSLError |
| omegascans | No connector | None | No accepted connector |
| pantheonscan | No connector | None | No accepted connector |
| paradisebl | No connector | None | Re-probe HTTP 403 |
| paritehaber | No connector | None | Re-probe HTTP 521 |
| pawmanga | No connector | None | No accepted connector |
| petrotechsociety | Configured: madara | POPULAR, DETAILS, CHAPTERS, PAGES, FILTERS | Configured profile; earlier fixture evidence, not a refreshed certification |
| piedpiperfansubyy | No connector | None | 200 but no server-rendered catalogue |
| platinumcrown | No connector | None | No accepted connector |
| plutoscans | No connector | None | Re-probe SSLError |
| pomanga | No connector | None | Re-probe SSLError |
| rackusreads | Configured: mangastream | POPULAR, DETAILS, CHAPTERS, PAGES, SEARCH | MangaStream theme; recorded fixtures + live capture; Android unverified |
| ragnarokscanlation | No connector | None | No accepted connector |
| ravenscans | No connector | None | Re-probe HTTP 403 |
| rawdex | No connector | None | No accepted connector |
| razure | No connector | None | 200 but no server-rendered catalogue |
| rdscans | No connector | None | No accepted connector |
| readfreecomics | No connector | None | No accepted connector |
| resetscans | No connector | None | Re-probe ConnectionError |
| restscans | No connector | None | Re-probe HTTP 526 |
| retsu | No connector | None | Re-probe SSLError |
| richtoscan | Configured: madara | POPULAR, DETAILS, CHAPTERS, PAGES, LATEST, UPDATES, FILTERS | Configured profile; earlier fixture evidence, not a refreshed certification |
| rizzcomic | No connector | None | Re-probe ConnectTimeout |
| rizzfables | Configured: mangastream | POPULAR, DETAILS, CHAPTERS, PAGES | MangaStream theme; recorded fixtures + live capture; Android unverified |
| rokaricomics | Configured: mangastream | POPULAR, DETAILS, CHAPTERS, PAGES, SEARCH | MangaStream theme; recorded fixtures + live capture; Android unverified |
| rosesquadscans | No connector | None | No accepted connector |
| ruyamanga | Configured: madara | POPULAR, DETAILS, CHAPTERS, PAGES, LATEST, UPDATES, FILTERS | Configured profile; earlier fixture evidence, not a refreshed certification |
| s2manga | No connector | None | No accepted connector |
| sectscans | No connector | None | Re-probe ConnectTimeout |
| seitacelestial | No connector | None | Re-probe SSLError |
| seraphicdeviltryfactorymultilanguage | No connector | None | No accepted connector |
| setsuscans | No connector | None | Re-probe HTTP 403 |
| shibamanga | No connector | None | No accepted connector |
| shootingstarscans | No connector | None | Re-probe HTTP 521 |
| sitemanga | No connector | None | Re-probe ConnectTimeout |
| skymanga | No connector | None | Re-probe ConnectionError |
| sleepytranslations | No connector | None | No accepted connector |
| spanishseraphicdeviltrycom | No connector | None | No accepted connector |
| spiderscans | No connector | None | Re-probe ConnectTimeout |
| spmanhwa | No connector | None | No accepted connector |
| stonescape | No connector | None | No accepted connector |
| summanga | No connector | None | Re-probe SSLError |
| summertoon | No connector | None | Re-probe ReadTimeout |
| tankouhentai | No connector | None | No accepted connector |
| tapas | No connector | None | No accepted connector |
| tappytoonnet | No connector | None | No accepted connector |
| tatakaescan | No connector | None | No accepted connector |
| tcbscans | Configured: tcb | CHAPTERS, DETAILS, PAGES, POPULAR | Configured profile; earlier fixture evidence, not a refreshed certification |
| templescanesp | No connector | None | Re-probe SSLError |
| tercoscans | No connector | None | No accepted connector |
| territoriolealtad | No connector | None | No accepted connector |
| theblank | No connector | None | Re-probe HTTP 403 |
| tiamanhwa | Configured: madara | POPULAR, DETAILS, CHAPTERS, PAGES, FILTERS | Configured profile; earlier fixture evidence, not a refreshed certification |
| timenaight | No connector | None | Re-probe SSLError |
| tonizutoon | No connector | None | No accepted connector |
| toonchill | No connector | None | No accepted connector |
| toongod | Configured: toongod | POPULAR, LATEST, SEARCH, DETAILS, CHAPTERS, PAGES, FILTERS | Configured profile; earlier fixture evidence, not a refreshed certification |
| toonily | Configured: madara | POPULAR, DETAILS, CHAPTERS, PAGES, LATEST, UPDATES, SEARCH, FILTERS | Configured profile; earlier fixture evidence, not a refreshed certification |
| toonizy | No connector | None | No accepted connector |
| topcomicporno | Configured: madara | CHAPTERS, DETAILS, LATEST, PAGES, POPULAR, SEARCH | Configured profile; earlier fixture evidence, not a refreshed certification |
| topmanhua | Configured: madara | CHAPTERS, DETAILS, LATEST, PAGES, POPULAR | Configured profile; earlier fixture evidence, not a refreshed certification |
| topmanhuanet | No connector | None | No accepted connector |
| topreadmanhwa | No connector | None | No accepted connector |
| tritiniascans | Configured: madara | CHAPTERS, DETAILS, LATEST, PAGES, POPULAR | Configured profile; earlier fixture evidence, not a refreshed certification |
| truyentranhdammy | No connector | None | No accepted connector |
| truyenvn | No connector | None | Re-probe ReadTimeout |
| turkcemangaoku | Configured: madara | CHAPTERS, DETAILS, LATEST, PAGES, POPULAR | Configured profile; earlier fixture evidence, not a refreshed certification |
| utoon | No connector | None | No accepted connector |
| vermanhwas | No connector | None | Re-probe HTTP 403 |
| voyceme | No connector | None | No accepted connector |
| vyvymangaorg | No connector | None | Re-probe ConnectionError |
| wearehunger | No connector | None | Re-probe ConnectTimeout |
| webdexscans | No connector | None | No accepted connector |
| webniichan | No connector | None | No accepted connector |
| webtoonhatti | No connector | None | Re-probe HTTP 403 |
| webtoonscan | No connector | None | Re-probe ConnectionError |
| webtoontr | No connector | None | No accepted connector |
| webtoonxyz | No connector | None | No accepted connector |
| weebcentral | No connector | None | No accepted connector |
| whalemanga | No connector | None | No accepted connector |
| witchscans | No connector | None | Re-probe ConnectionError |
| woopread | No connector | None | No accepted connector |
| wuxiaworld | No connector | None | Re-probe HTTP 503 |
| xmanga | No connector | None | Re-probe HTTP 403 |
| yakshacomics | Configured: madara | CHAPTERS, DETAILS, LATEST, PAGES, POPULAR, FILTERS | Configured profile; earlier fixture evidence, not a refreshed certification |
| yakshascans | No connector | None | Re-probe HTTP 403 |
| yaoibar | No connector | None | Re-probe ConnectionError |
| yaoihub | No connector | None | Re-probe ReadTimeout |
| yaoiscan | No connector | None | Re-probe HTTP 403 |
| yaoitoon | No connector | None | No accepted connector |
| zandynofansub | No connector | None | Re-probe ConnectionError |
| zeroscans | No connector | None | No accepted connector |
| zinchanmanga | No connector | None | Re-probe SSLError |
| zinchanmangacom | No connector | None | Re-probe SSLError |
| zinmanga | Configured: madara | CHAPTERS, DETAILS, LATEST, PAGES, POPULAR | Configured profile; earlier fixture evidence, not a refreshed certification |
| zinmangacom | No connector | None | Re-probe HTTP 525 |
| mgeko | Configured: mgeko | POPULAR, DETAILS, CHAPTERS, PAGES, LATEST | Mgeko platform; recorded fixtures + live workflow (72 cards / 41 chapters / 23 pages) |
