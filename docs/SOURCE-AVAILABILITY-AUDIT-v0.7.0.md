# Source availability audit — v0.7.0

Date: 2026-12-01. Baseline: the `main` project supplied with this request.

## What was checked

Every source the app can register was inventoried from the two places it actually comes from:

- `app/src/main/assets/sources.json` — the hand-maintained connector list (314 records before this pass).
- the generated parser catalogue (`yomi-parsers`, 1,256 parser records, one per source) that the engine turns into sources at start-up.

Total records examined: **1570**. After duplicate ids are folded by the engine the app was showing roughly 1,330 sources.

## How availability was decided

For every source domain: a DNS lookup, then two full GET requests of the homepage with a mobile browser user agent, following redirects; every failure got a second pass with a longer timeout and an `http://` fallback. A source was removed only on a **definitive** result. Cloudflare/403/429/503, 5xx and timeouts are explicitly *not* treated as proof of death, because those sites are exactly what the browser-verification flow exists for.

| Result | Meaning | Action |
|---|---|---|
| domain does not resolve | DNS has no address | removed |
| expired-domain holding page (401) / parked redirect to an unrelated host | domain was dropped and resold | removed |
| homepage answers 404 / 410 | nothing is served | removed |
| empty body, or a placeholder page with no manga markup | no site any more | removed |
| homepage served manga content | alive | kept |
| 403 / 429 / 503 / 5xx / challenge page | restricted or temporarily down | kept |
| repeated connection failure from this network | inconclusive | kept, listed for review |

## Result

| | Count |
|---|---|
| records examined | 1570 |
| kept (homepage alive) | 979 |
| removed from the catalogue | **437** |
| moved to a new domain and updated | **44** |
| kept but listed for review | 110 |

Removal reasons:

- 260 — domain does not resolve
- 35 — placeholder page, not a manga site
- 16 — homepage answers HTTP 404
- 13 — expired-domain holding page
- 7 — redirects to unrelated host 5744422763.channelpl.com
- 6 — redirects to unrelated host expireddomains.com
- 4 — redirects to unrelated host stripchat.com
- 4 — redirects to unrelated host www.hugedomains.com
- 3 — redirects to unrelated host mangalik.net
- 3 — redirects to unrelated host coa4kcontent.imweb.me
- 3 — redirects to unrelated host toontop.io
- 2 — redirects to unrelated host jogostorrent.org
- 2 — redirects to unrelated host online177live.com
- 2 — redirects to unrelated host imperiomanhwa.com
- 2 — redirects to unrelated host manhuatop.org
- 2 — redirects to unrelated host lectormangass.com
- 2 — redirects to unrelated host leer.lectovela.com
- 2 — redirects to unrelated host mgread.io
- 2 — redirects to unrelated host hentailek.com
- 2 — redirects to unrelated host pureimpactfitness.com
- 2 — redirects to unrelated host aidude.app
- 2 — redirects to unrelated host manga.saytsu.com
- 2 — redirects to unrelated host sukaindoslot.com
- 2 — redirects to unrelated host mega288.org
- 2 — empty body
- 2 — redirects to unrelated host riddles-with-answers.com
- 2 — redirects to unrelated host mangapark.tv
- 2 — redirects to unrelated host ch1.isekaikomik.site
- 2 — redirects to unrelated host comizy.io
- 2 — homepage answers HTTP 410
- 1 — redirects to unrelated host cattoons.org
- 1 — redirects to unrelated host www.autismsupportnetwork.com
- 1 — redirects to unrelated host brainrotcomics.com
- 1 — redirects to unrelated host luxscalpspa.com
- 1 — redirects to unrelated host coda-cj.jp
- 1 — redirects to unrelated host www.flinthillstowing.net
- 1 — redirects to unrelated host terbangterusninja.org
- 1 — redirects to unrelated host www.nabicix.com
- 1 — redirects to unrelated host m.205bet11.com
- 1 — redirects to unrelated host www.javierocampolopez.net
- 1 — redirects to unrelated host x17.h-chan.me
- 1 — redirects to unrelated host 18porncomic.com
- 1 — redirects to unrelated host moimuoihaiphong.com
- 1 — redirects to unrelated host holycityfishing.net
- 1 — redirects to unrelated host animeplus.id
- 1 — redirects to unrelated host sexhay.win
- 1 — redirects to unrelated host asiafilm.org
- 1 — redirects to unrelated host creative.okiklan.top
- 1 — redirects to unrelated host www.greenmangobroome.com
- 1 — redirects to unrelated host discord.com
- 1 — redirects to unrelated host muskat-uk.com
- 1 — redirects to unrelated host ut.hawkisharf.com
- 1 — redirects to unrelated host procomic.net
- 1 — redirects to unrelated host ruhmanga.net
- 1 — redirects to unrelated host sparkmanga.net
- 1 — redirects to unrelated host docky.ly
- 1 — redirects to unrelated host weinsteinandmiller.com
- 1 — redirects to unrelated host comichubfree.com
- 1 — redirects to unrelated host sp.nicovideo.jp
- 1 — redirects to unrelated host qimanga.com
- 1 — redirects to unrelated host www.coda-cj.jp
- 1 — redirects to unrelated host aniverse.fr
- 1 — redirects to unrelated host kencomics.com
- 1 — redirects to unrelated host onw2026.gercekgiris.it.com
- 1 — redirects to unrelated host www.manganimeden.net
- 1 — redirects to unrelated host m.facebook.com
- 1 — redirects to unrelated host grupoaerometal.com
- 1 — redirects to unrelated host sinaga123king.site
- 1 — redirects to unrelated host 01.sektekomik.id
- 1 — redirects to unrelated host 1.selfmanga.live
- 1 — redirects to unrelated host yomu.com.br
- 1 — redirects to unrelated host vegitoons.black
- 1 — redirects to unrelated host trmanga.com
- 1 — redirects to unrelated host everythingmoe.com
- 1 — redirects to unrelated host v18.yaoi-chan.me

The full per-source record (id, domain, reason) is in `app/src/main/assets/removed-sources.json`.

## What removal actually does

Removed ids are unregistered from the source registry during start-up, before any screen reads it, and their rows are deleted from the local source table. No parser file was deleted, so nothing shared with a working source can break; the list is data and can be reverted by editing one asset.

## Domain migrations applied

Sources whose site moved to a new domain keep working instead of being dropped. The parser domain literal (and the connector `baseUrl` where the source is declared there) was updated to the address the site itself redirects to:

| Source | Old domain | New domain |
|---|---|---|
| elftoon | elftoon.com | elftoon.net |
| evascans | evascans.org | evascans.net |
| hentaivnplus | hentaivn.party | hentaivn.show |
| madarascans | madarascans.com | madarascans.net |
| manhwatoon | www.manhwatoon.me | www.manhwatoon.com |
| summertoon | summertoons.com | summertoons.net |
| truyenvn | truyenvn.shop | truyenvn.sbs |
| yomi_anzmangashd | www.anzmangashd.com | www.anzmanga25.com |
| yomi_asqorg | 3asq.org | 3asq.online |
| yomi_atikrost | www.mangaoku.org | mangaoku.com.tr |
| yomi_azoramoon | azoramoon.com | azorafly.com |
| yomi_doujindesu | doujindesu.tv | doujin.desu.xxx |
| yomi_drakescans | drakecomic.org | drakecomic.net |
| yomi_hentaivnplus | hentaivn.party | hentaivn.show |
| yomi_hotcomics | hotcomics.me/en | hotcomics.io |
| yomi_inumanga | www.inu-manga.com | www.inu-manga.net |
| yomi_kiryuu | kiryuu02.com | kiryuu.io |
| yomi_klikmanga | klikmanga.com | klikmanga.org |
| yomi_leitordemanga | leitordemanga.com | leitordemangas.com |
| yomi_lekmangacom | lekmanga.com | lekmanga.site |
| yomi_manga168 | manga168.net | manga168x.com |
| yomi_mangakoma01 | mangakoma01.com | mangakoma01.top |
| yomi_manganelo_com | nelomanga.com | www.nelomanga.net |
| yomi_mangaworld | mangaworld.ac | www.mangaworld.me |
| yomi_mangaworldadult | mangaworldadult.net | www.mangaworldadult.org |
| yomi_mihentai | mihentai.com | mihentai.net |
| yomi_mimihentai | mimihentai.com | mimihentai.moe |
| yomi_nettruyenhe | nettruyenhe.com | nettruyen.africa |
| yomi_nettruyenvie | nettruyenvia.com | nettruyenviet10.com |
| yomi_ntrmanga | www.ntr-manga.com | www.ntr-manga.net |
| yomi_ragnarscans | ragnarscans.com | ragnarscans2.com |
| yomi_rocksmanga | rockscans.org | rocksmanga.com |
| yomi_sadscans | sadscans.com | sadscans.net |
| yomi_sayhentai | sayhentaii.art | sayhentai.cx |
| yomi_shojoscans | violetscans.com | violetmanga.com |
| yomi_suryascans | genzupdates.com | genztoons.org |
| yomi_tanukimanga | www.tanuki-manga.com | www.tanuki-manga.net |
| yomi_truyengg | foxtruyen.com | foxtruyen2.com |
| yomi_truyenqq | truyenqqgo.com | truyenqqko.com |
| yomi_truyenvn | truyenvn.shop | truyenvn.sbs |
| yomi_violetscans | violetscans.com | violetmanga.com |
| yomi_voidscans | hivetoon.com | hivetoons.org |
| yomi_westmanga | westmanga.me | westmanga.site |
| yomi_yaoilib | v2.slashlib.me | v2.shlib.life |

## Kept for review (no evidence of death, no proof of life)

These stayed in the app on purpose. Deleting them on a single timeout or a 403 would be wrong:

- `alonescanlator` — HTTP 401
- `cbhentai` — no manga markup (JavaScript shell?)
- `erosscans` — host unreachable after repeated attempts (possible IP block or outage)
- `firstkissmanhua` — host unreachable after repeated attempts (possible IP block or outage)
- `hayalistic` — host unreachable after repeated attempts (possible IP block or outage)
- `hentaiorigines` — host unreachable after repeated attempts (possible IP block or outage)
- `mangaromance` — host unreachable after repeated attempts (possible IP block or outage)
- `mangatyrant` — host unreachable after repeated attempts (possible IP block or outage)
- `manhuaaz` — host unreachable after repeated attempts (possible IP block or outage)
- `niverafansub` — host unreachable after repeated attempts (possible IP block or outage)
- `rizzcomic` — no manga markup (JavaScript shell?)
- `sectscans` — host unreachable after repeated attempts (possible IP block or outage)
- `sitemanga` — host unreachable after repeated attempts (possible IP block or outage)
- `spiderscans` — host unreachable after repeated attempts (possible IP block or outage)
- `toonchill` — host unreachable after repeated attempts (possible IP block or outage)
- `wearehunger` — host unreachable after repeated attempts (possible IP block or outage)
- `yomi_alonescanlator` — HTTP 401
- `yomi_arabsdoujin` — host unreachable after repeated attempts (possible IP block or outage)
- `yomi_astrascans` — no manga markup (JavaScript shell?)
- `yomi_birdtoon` — host unreachable after repeated attempts (possible IP block or outage)
- `yomi_clovermanga` — host unreachable after repeated attempts (possible IP block or outage)
- `yomi_cocorip` — host unreachable after repeated attempts (possible IP block or outage)
- `yomi_comicaso` — host unreachable after repeated attempts (possible IP block or outage)
- `yomi_copypastescan` — host unreachable after repeated attempts (possible IP block or outage)
- `yomi_cosmic_scans` — no manga markup (JavaScript shell?)
- `yomi_crystalscan` — host unreachable after repeated attempts (possible IP block or outage)
- `yomi_dianxiatrads` — host unreachable after repeated attempts (possible IP block or outage)
- `yomi_doctruyen3q` — host unreachable after repeated attempts (possible IP block or outage)
- `yomi_doujindesurip` — host unreachable after repeated attempts (possible IP block or outage)
- `yomi_factmanga` — host unreachable after repeated attempts (possible IP block or outage)
- `yomi_firstkissmanhua` — host unreachable after repeated attempts (possible IP block or outage)
- `yomi_freewebtooncoins` — host unreachable after repeated attempts (possible IP block or outage)
- `yomi_gistamishousefansub` — redirect target could not be resolved
- `yomi_glorymanga` — host unreachable after repeated attempts (possible IP block or outage)
- `yomi_hayalistic` — host unreachable after repeated attempts (possible IP block or outage)
- `yomi_hentai3z` — host unreachable after repeated attempts (possible IP block or outage)
- `yomi_hentaiorigines` — host unreachable after repeated attempts (possible IP block or outage)
- `yomi_hentaiscantradvf` — host unreachable after repeated attempts (possible IP block or outage)
- `yomi_hoifansub` — host unreachable after repeated attempts (possible IP block or outage)
- `yomi_hunlight` — host unreachable after repeated attempts (possible IP block or outage)

…and 70 more, all listed in the asset file.

## Limitations, stated plainly

- The probes ran from this build environment, not from a phone on a normal connection. A site that blocks data-centre addresses can look unreachable here; that is why "unreachable" sources are kept and investigated rather than deleted.
- Availability here means "the app can be expected to reach the site and discover its content", not a full browse → details → chapters → pages run inside the app, which needs a device. No Android SDK or device exists in this environment, so nothing was compiled or run.
- A source that answers with Cloudflare is kept: the app already has the sheet-style verification flow for those.
