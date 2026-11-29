# YOMI v0.4.1 source compatibility report

Assessment: 2026-11-27. **All 300 sources remain Android end-to-end unverified.**

## Current release

27 fixture-backed profiles + one experimental ToonGod profile; **272 declarations have no connector**. All 300 IDs/base URLs and schema-v1 database code preserved. `SourceStatus.WORKING` is an internal "connector registered" enum, not certification; `verified` remains false for every source. Explore displays **only a logo and name**, never these internal states.

Version 0.4.1/code 6, application ID `com.kage.reader`, minSdk 23, compile/target SDK 35, JDK 17, Gradle 8.9. Debug signed; matching certificate required for in-place upgrade. No device upgrade or remote CI run.

## Evidence levels

- **Fixture**: saved actual HTML parsed by regressions. Counts are assertions, not sites, and ToonGod synthetic cases are not real cleared-site evidence.
- **Public JVM HTTP**: dated unauthenticated sample request chain on 28 implemented profiles; no WebView/native-Android decoding or interactive verification. 27 catalogue/details/chapters/page-list/cover-signature passes, 26 first-page-image signature passes. One title and sample chapter/image, not all contents.
- **Android**: test APK compiled only; every matrix row remains NOT RUN.
- **Catalogue page 2**: request/parse check only, not proof of complete pagination or distinct page contents.
- **Options**: site-exposed links parsed, not a guarantee every genre/sort endpoint works.
- **Search**: advertised only by explicit final profiles; 9 sampled searches returned results, not a universal search correctness proof.
- **Missing connector**: access audit/HTML evidence cannot substitute for an implemented parser. Unknown/blocked/unavailable labels remain conservative research snapshots.

## Unresolved priority issues

ToonGod native catalogue 403 challenge; no legitimate browser completion, cleared DOM, actual catalogue-to-reader or restart reuse verified. Tia Manhwa first-page image 400 in Java (earlier Python/alternate client retrieval is not native acceptance). HotCabaret reader exposes HTTP-only images and has no enabled connector. No cleartext/TLS relaxation or CAPTCHA bypass.

Persistent cookie storage/bridge and bounded automatic return are implemented, not live certified; website expiry/revocation, WebView rejection and native fingerprint differences can still prevent reuse. All-source workflow/real-device validation remains incomplete. See the correction report and browser device checklist.

## Status counts

| Internal research state | Count |
|---|---|
| ACCESS_RESTRICTED | 1 |
| BLOCKED | 76 |
| BROWSER_VERIFICATION_PENDING | 1 |
| NOT_YET_RESEARCHED | 75 |
| PARTIALLY_SUPPORTED | 27 |
| PARTIALLY_VERIFIED | 13 |
| RESEARCH_COMPLETED_IMPLEMENTATION_PENDING | 20 |
| UNAVAILABLE | 87 |

## Per-source matrix (300)

`fixture` = recorded HTML; `experimental` = no cleared-site fixture; `—` = no profile or not sampled. HTTP values are dated sample evidence, **not WORKING certification**.

| ID | Research state | Profile | Fixture | Native-JVM catalogue → image | Search | Android |
|---|---|---|---|---|---|---|
| `adultwebtoon` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `allporncomic` | BLOCKED | — | — | — | off | NOT RUN |
| `alonescanlator` | BLOCKED | — | — | — | off | NOT RUN |
| `amuy` | BLOCKED | — | — | — | off | NOT RUN |
| `anisascans` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `apcomics` | RESEARCH_COMPLETED_IMPLEMENTATION_PENDING | — | — | — | off | NOT RUN |
| `apollcomics` | RESEARCH_COMPLETED_IMPLEMENTATION_PENDING | — | — | — | off | NOT RUN |
| `aquamanga` | BLOCKED | — | — | — | off | NOT RUN |
| `arabtoons` | BLOCKED | — | — | — | off | NOT RUN |
| `araznovel` | BLOCKED | — | — | — | off | NOT RUN |
| `arcanescans` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `arcrelight` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `armageddon` | BLOCKED | — | — | — | off | NOT RUN |
| `arthurscan` | PARTIALLY_VERIFIED | — | — | — | off | NOT RUN |
| `artlapsa` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `arvencomics` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `aryascans` | BLOCKED | — | — | — | off | NOT RUN |
| `asmotoon` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `assortedscans` | PARTIALLY_SUPPORTED | mangadventure | fixture | sample PASS | off | NOT RUN |
| `asura` | BLOCKED | — | — | — | off | NOT RUN |
| `atsumaru` | BLOCKED | — | — | — | off | NOT RUN |
| `azora` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `battleinfivesecondsaftermeeting` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `begatranslation` | BLOCKED | — | — | — | off | NOT RUN |
| `bibliopanda` | BLOCKED | — | — | — | off | NOT RUN |
| `bokugentranslation` | BLOCKED | — | — | — | off | NOT RUN |
| `boratscans` | BLOCKED | — | — | — | off | NOT RUN |
| `borutoexplorer` | PARTIALLY_SUPPORTED | madara | fixture | sample PASS | off | NOT RUN |
| `brainrotcomics` | BLOCKED | — | — | — | off | NOT RUN |
| `catmanhwas` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `cbhentai` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `cocomic` | BLOCKED | — | — | — | off | NOT RUN |
| `coffeemanga` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `coffeemangaink` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `covenscan` | RESEARCH_COMPLETED_IMPLEMENTATION_PENDING | — | — | — | off | NOT RUN |
| `culturedworks` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `darkscans` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `decadencescans` | PARTIALLY_SUPPORTED | madara | fixture | sample PASS | on | NOT RUN |
| `dragontea` | BLOCKED | — | — | — | off | NOT RUN |
| `dragontranslationorg` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `dynasty` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `elftoon` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `emperorscan` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `empirewebtoon` | RESEARCH_COMPLETED_IMPLEMENTATION_PENDING | — | — | — | off | NOT RUN |
| `erosscans` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `euphoriascan` | RESEARCH_COMPLETED_IMPLEMENTATION_PENDING | — | — | — | off | NOT RUN |
| `evascans` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `evilflowers` | BLOCKED | — | — | — | off | NOT RUN |
| `firescans` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `firstkissmanhua` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `flamecomics` | BLOCKED | — | — | — | off | NOT RUN |
| `flowermangadotnet` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `freecomiconline` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `freemanga` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `freemangatop` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `galaxydegenscans` | PARTIALLY_SUPPORTED | madara | fixture | sample PASS | on | NOT RUN |
| `galaxymanga` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `garciamanga` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `gedecomix` | BLOCKED | — | — | — | off | NOT RUN |
| `ghostscan` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `gourmetscans` | BLOCKED | — | — | — | off | NOT RUN |
| `grabberzone` | PARTIALLY_SUPPORTED | madara | fixture | sample PASS | off | NOT RUN |
| `haremdekira` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `harimanga` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `harmonyscan` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `hayalistic` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `hentai20` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `hentai4free` | BLOCKED | — | — | — | off | NOT RUN |
| `hentaimanga` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `hentaiorigines` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `hentairead` | BLOCKED | — | — | — | off | NOT RUN |
| `hentaiteca` | BLOCKED | — | — | — | off | NOT RUN |
| `hentaivnplus` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `hentaiwebtoon` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `hentaixcomic` | RESEARCH_COMPLETED_IMPLEMENTATION_PENDING | — | — | — | off | NOT RUN |
| `hentaixdickgirl` | PARTIALLY_SUPPORTED | madara | fixture | sample PASS | on | NOT RUN |
| `hentaixyuri` | RESEARCH_COMPLETED_IMPLEMENTATION_PENDING | — | — | — | off | NOT RUN |
| `hipercool` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `hiperdex` | BLOCKED | — | — | — | off | NOT RUN |
| `histoiredhentai` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `hm2d` | PARTIALLY_SUPPORTED | madara | fixture | sample PASS | off | NOT RUN |
| `hotcabaretscan` | ACCESS_RESTRICTED | — | — | — | off | NOT RUN |
| `imperioscans` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `inventariooculto` | PARTIALLY_SUPPORTED | madara | fixture | sample PASS | off | NOT RUN |
| `isekaiscanmanga` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `isekaiscantop` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `jeazscans` | BLOCKED | — | — | — | off | NOT RUN |
| `jimanga` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `kagane` | BLOCKED | — | — | — | off | NOT RUN |
| `kamisamaexplorer` | PARTIALLY_SUPPORTED | madara | fixture | sample PASS | off | NOT RUN |
| `kappabeast` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `kedito` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `kirascans` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `kissmangain` | BLOCKED | — | — | — | off | NOT RUN |
| `klikmanga` | BLOCKED | — | — | — | off | NOT RUN |
| `ksgroupscans` | PARTIALLY_SUPPORTED | madara | fixture | sample PASS | on | NOT RUN |
| `kunmanga` | BLOCKED | — | — | — | off | NOT RUN |
| `kuroimanga` | BLOCKED | — | — | — | off | NOT RUN |
| `lagoonscans` | BLOCKED | — | — | — | off | NOT RUN |
| `laviniafansub` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `lectormangalat` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `leemiau` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `lhtranslation` | PARTIALLY_SUPPORTED | madara | fixture | sample PASS | on | NOT RUN |
| `likemanga` | BLOCKED | — | — | — | off | NOT RUN |
| `likemangain` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `lilymanga` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `linewebtoon` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `littletyrant` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `lmtos` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `madaradex` | BLOCKED | — | — | — | off | NOT RUN |
| `madarascans` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `maidsecret` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `manga18free` | PARTIALLY_VERIFIED | — | — | — | off | NOT RUN |
| `manga18fx` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `manga18x` | BLOCKED | — | — | — | off | NOT RUN |
| `manga3asq` | RESEARCH_COMPLETED_IMPLEMENTATION_PENDING | — | — | — | off | NOT RUN |
| `manga3s` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `mangabin` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `mangaclash` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `mangacrab` | BLOCKED | — | — | — | off | NOT RUN |
| `mangacrazy` | RESEARCH_COMPLETED_IMPLEMENTATION_PENDING | — | — | — | off | NOT RUN |
| `mangadass` | PARTIALLY_VERIFIED | — | — | — | off | NOT RUN |
| `mangadex` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `mangadistrict` | PARTIALLY_SUPPORTED | madara | fixture | sample PASS | off | NOT RUN |
| `mangafire` | BLOCKED | — | — | — | off | NOT RUN |
| `mangaforfreecom` | RESEARCH_COMPLETED_IMPLEMENTATION_PENDING | — | — | — | off | NOT RUN |
| `mangaforfreefactorymultilanguage` | PARTIALLY_VERIFIED | — | — | — | off | NOT RUN |
| `mangafox` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `mangafoxfull` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `mangafreakonline` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `mangagg` | PARTIALLY_VERIFIED | — | — | — | off | NOT RUN |
| `mangago` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `mangagojo` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `mangahentai` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `mangahub` | BLOCKED | — | — | — | off | NOT RUN |
| `mangakatana` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `mangalc` | PARTIALLY_SUPPORTED | madara | fixture | sample PASS | off | NOT RUN |
| `mangalek` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `mangaleveling` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `mangalink` | BLOCKED | — | — | — | off | NOT RUN |
| `mangamaniacs` | PARTIALLY_SUPPORTED | madara | fixture | sample PASS | off | NOT RUN |
| `manganato` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `mangaonlineteam` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `mangaowlio` | BLOCKED | — | — | — | off | NOT RUN |
| `mangapill` | PARTIALLY_SUPPORTED | mangapill | fixture | sample PASS | on | NOT RUN |
| `mangaread` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `mangareader` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `mangareadorg` | PARTIALLY_SUPPORTED | madara | fixture | sample PASS | on | NOT RUN |
| `mangaromance` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `mangasehri` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `mangasnosekai` | BLOCKED | — | — | — | off | NOT RUN |
| `mangasushi` | PARTIALLY_SUPPORTED | madara | fixture | sample PASS | on | NOT RUN |
| `mangataro` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `mangatone` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `mangatrnet` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `mangatuk` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `mangatxunoriginal` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `mangatyrant` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `mangawow` | PARTIALLY_VERIFIED | — | — | — | off | NOT RUN |
| `manhastro` | BLOCKED | — | — | — | off | NOT RUN |
| `manhatic` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `manhuaaz` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `manhuaes` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `manhuafast` | BLOCKED | — | — | — | off | NOT RUN |
| `manhuafastnet` | BLOCKED | — | — | — | off | NOT RUN |
| `manhuaga` | BLOCKED | — | — | — | off | NOT RUN |
| `manhuahot` | PARTIALLY_SUPPORTED | madara | fixture | sample PASS | off | NOT RUN |
| `manhuanext` | PARTIALLY_VERIFIED | — | — | — | off | NOT RUN |
| `manhuaplus` | PARTIALLY_SUPPORTED | madara | fixture | sample PASS | off | NOT RUN |
| `manhuarm` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `manhuascanus` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `manhuatop` | BLOCKED | — | — | — | off | NOT RUN |
| `manhuaus` | BLOCKED | — | — | — | off | NOT RUN |
| `manhuazonghe` | BLOCKED | — | — | — | off | NOT RUN |
| `manhwa18org` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `manhwa68` | BLOCKED | — | — | — | off | NOT RUN |
| `manhwaden` | RESEARCH_COMPLETED_IMPLEMENTATION_PENDING | — | — | — | off | NOT RUN |
| `manhwahentai` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `manhwahentaime` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `manhwamanhua` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `manhwaread` | BLOCKED | — | — | — | off | NOT RUN |
| `manhwasmen` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `manhwatoon` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `manhwatop` | RESEARCH_COMPLETED_IMPLEMENTATION_PENDING | — | — | — | off | NOT RUN |
| `manhwax` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `manycomic` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `manytoon` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `manytoonme` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `mihentai` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `milftoon` | BLOCKED | — | — | — | off | NOT RUN |
| `millascan` | BLOCKED | — | — | — | off | NOT RUN |
| `montetai` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `mryaoi` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `mugiwarasoficial` | BLOCKED | — | — | — | off | NOT RUN |
| `mundomanhwa` | PARTIALLY_SUPPORTED | madara | fixture | sample PASS | off | NOT RUN |
| `murimscan` | BLOCKED | — | — | — | off | NOT RUN |
| `nikatoons` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `ninjascan` | PARTIALLY_VERIFIED | — | — | — | off | NOT RUN |
| `niverafansub` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `noblessetranslations` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `nocturnesummer` | BLOCKED | — | — | — | off | NOT RUN |
| `noindexscan` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `novelcrow` | BLOCKED | — | — | — | off | NOT RUN |
| `novelmic` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `noxenscans` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `omegascans` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `pantheonscan` | PARTIALLY_VERIFIED | — | — | — | off | NOT RUN |
| `paradisebl` | BLOCKED | — | — | — | off | NOT RUN |
| `paritehaber` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `pawmanga` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `petrotechsociety` | PARTIALLY_SUPPORTED | madara | fixture | sample PASS | off | NOT RUN |
| `piedpiperfansubyy` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `platinumcrown` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `plutoscans` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `pomanga` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `rackusreads` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `ragnarokscanlation` | BLOCKED | — | — | — | off | NOT RUN |
| `ravenscans` | BLOCKED | — | — | — | off | NOT RUN |
| `rawdex` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `razure` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `rdscans` | PARTIALLY_VERIFIED | — | — | — | off | NOT RUN |
| `readfreecomics` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `resetscans` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `restscans` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `retsu` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `richtoscan` | PARTIALLY_SUPPORTED | madara | fixture | sample PASS | off | NOT RUN |
| `rizzcomic` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `rizzfables` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `rokaricomics` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `rosesquadscans` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `ruyamanga` | PARTIALLY_SUPPORTED | madara | fixture | sample PASS | off | NOT RUN |
| `s2manga` | BLOCKED | — | — | — | off | NOT RUN |
| `sectscans` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `seitacelestial` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `seraphicdeviltryfactorymultilanguage` | RESEARCH_COMPLETED_IMPLEMENTATION_PENDING | — | — | — | off | NOT RUN |
| `setsuscans` | BLOCKED | — | — | — | off | NOT RUN |
| `shibamanga` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `shootingstarscans` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `sitemanga` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `skymanga` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `sleepytranslations` | RESEARCH_COMPLETED_IMPLEMENTATION_PENDING | — | — | — | off | NOT RUN |
| `spanishseraphicdeviltrycom` | RESEARCH_COMPLETED_IMPLEMENTATION_PENDING | — | — | — | off | NOT RUN |
| `spiderscans` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `spmanhwa` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `stonescape` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `summanga` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `summertoon` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `tankouhentai` | RESEARCH_COMPLETED_IMPLEMENTATION_PENDING | — | — | — | off | NOT RUN |
| `tapas` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `tappytoonnet` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `tatakaescan` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `tcbscans` | PARTIALLY_SUPPORTED | tcb | fixture | sample PASS | off | NOT RUN |
| `templescanesp` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `tercoscans` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `territoriolealtad` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `theblank` | BLOCKED | — | — | — | off | NOT RUN |
| `tiamanhwa` | PARTIALLY_SUPPORTED | madara | fixture | image HTTP 400 | off | NOT RUN |
| `timenaight` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `tonizutoon` | PARTIALLY_VERIFIED | — | — | — | off | NOT RUN |
| `toonchill` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `toongod` | BROWSER_VERIFICATION_PENDING | toongod | experimental | 403 challenge | on | NOT RUN |
| `toonily` | PARTIALLY_SUPPORTED | madara | fixture | sample PASS | on | NOT RUN |
| `toonizy` | PARTIALLY_VERIFIED | — | — | — | off | NOT RUN |
| `topcomicporno` | RESEARCH_COMPLETED_IMPLEMENTATION_PENDING | — | — | — | off | NOT RUN |
| `topmanhua` | RESEARCH_COMPLETED_IMPLEMENTATION_PENDING | — | — | — | off | NOT RUN |
| `topmanhuanet` | BLOCKED | — | — | — | off | NOT RUN |
| `topreadmanhwa` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `tritiniascans` | RESEARCH_COMPLETED_IMPLEMENTATION_PENDING | — | — | — | off | NOT RUN |
| `truyentranhdammy` | BLOCKED | — | — | — | off | NOT RUN |
| `truyenvn` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `turkcemangaoku` | RESEARCH_COMPLETED_IMPLEMENTATION_PENDING | — | — | — | off | NOT RUN |
| `utoon` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `vermanhwas` | BLOCKED | — | — | — | off | NOT RUN |
| `voyceme` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `vyvymangaorg` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `wearehunger` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `webdexscans` | BLOCKED | — | — | — | off | NOT RUN |
| `webniichan` | BLOCKED | — | — | — | off | NOT RUN |
| `webtoonhatti` | BLOCKED | — | — | — | off | NOT RUN |
| `webtoonscan` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `webtoontr` | PARTIALLY_VERIFIED | — | — | — | off | NOT RUN |
| `webtoonxyz` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `weebcentral` | BLOCKED | — | — | — | off | NOT RUN |
| `whalemanga` | BLOCKED | — | — | — | off | NOT RUN |
| `witchscans` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `woopread` | BLOCKED | — | — | — | off | NOT RUN |
| `wuxiaworld` | BLOCKED | — | — | — | off | NOT RUN |
| `xmanga` | BLOCKED | — | — | — | off | NOT RUN |
| `yakshacomics` | PARTIALLY_SUPPORTED | madara | fixture | sample PASS | off | NOT RUN |
| `yakshascans` | BLOCKED | — | — | — | off | NOT RUN |
| `yaoibar` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `yaoihub` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `yaoiscan` | BLOCKED | — | — | — | off | NOT RUN |
| `yaoitoon` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `zandynofansub` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `zeroscans` | NOT_YET_RESEARCHED | — | — | — | off | NOT RUN |
| `zinchanmanga` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `zinchanmangacom` | UNAVAILABLE | — | — | — | off | NOT RUN |
| `zinmanga` | BLOCKED | — | — | — | off | NOT RUN |
| `zinmangacom` | UNAVAILABLE | — | — | — | off | NOT RUN |
