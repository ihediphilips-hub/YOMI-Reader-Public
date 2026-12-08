# 0.7.9 — Verification return and bottom edge

Watchdog-driven page-state/capture callbacks; real-page completion instead of repeated native probes; compatible embedded-widget cookies; bottom edge single inset. See REQUESTED-UI-0.7.9-VERIFICATION.md.

# 0.7.8 — Menu position and visible verification

Right-edge compact Browse dropdown; exact-URL verification routing; details/chapter Verify recovery; challenge spinner uncover + Reload; screenshots allowed for website checks. See REQUESTED-UI-0.7.8-VERIFICATION.md.

# 0.7.8 — Menu position and visible verification

Right-edge compact Browse dropdown; exact-URL verification routing; details/chapter Verify recovery; challenge spinner uncover + Reload; screenshots allowed for website checks. See REQUESTED-UI-0.7.8-VERIFICATION.md.

# 0.7.7 — Reader slider, release dates and Browse menu

Chapter-local page slider matching the counter; real MangaGeko release date parsing; compact anchored theme-aware Browse dropdown. See REQUESTED-UI-0.7.7-VERIFICATION.md.

# 0.7.6 — Visible verification and spacing

Visible, manually completable Cloudflare checks for all first-party sources; centred Local empty state; 20dp circular chapter selectors with 64dp rows; shorter copy and modest type. See REQUESTED-UI-0.7.6-VERIFICATION.md.

# 0.7.5 — Circular selectors and dedicated search UI

Circular chapter selectors; remove Local empty-state explanatory text and redundant action; dedicated Bookmarks/Local search pages matching the reference search-first layout; themed centered Browse overflow retaining all actions. See REQUESTED-UI-0.7.5-VERIFICATION.md for verification limits.

# 0.7.4 — Search, whole-folder Local import, history clearing and joined reader

Bookmarks/Local search; bookmark delete popup; Local/repository floating plus; private whole-manga folder imports; larger spaced download actions; non-destructive persistent history clearing; hide bundled repository row; stable reader geometry and bounded priority prefetch; next chapter appended in place. See SEARCH-FOLDER-READER-0.7.4-VERIFICATION.md for checks and phone-test limits.

# 0.7.3 — Popup and component-style correction

Centred download popups; separate sheet routes; neutral containers/buttons independent of icon/text colours; compact rounded-rectangle buttons; manual or hold-and-drag chapter selection with edge scrolling; no Select range or toast pills; revised startup fade. See POPUP-STYLE-0.7.3-VERIFICATION.md for verification limits.

## 0.7.0 — 2026-12-01

- Source audit: every registerable source was inventoried (1,570 records), its domain resolved and fetched twice, and 437 sources that are definitively gone were removed from the catalogue — DNS-dead domains, expired/parked or resold domains, 404/410 homepages and placeholder pages. Removed ids are unregistered at start-up and their database rows are deleted, so they no longer occupy space in the app.
- 44 sources whose site moved to a new domain keep working: the parser domain (and connector base URL where declared) now points at the address the site redirects to.
- Cloudflare/403/429/503, 5xx and inconclusive timeouts were deliberately kept (110 sources listed for review in the audit asset), because those are handled by the verification sheet rather than being dead.
- First-run pages (welcome, storage, permissions, look) removed: the app opens straight on the start tab.
- New opening animation: the Yomi mark is assembled from pixels, settles with a slight overshoot and beats until the shell is drawn. It is drawn natively (no WebView), starts on the first frame and follows the saved System/Light/Dark setting and accent-independent background.
- Launcher now starts the animation activity, which starts the shell underneath so nothing is waited for twice.
- Not compiled or device-tested in this environment (no Android SDK/device); static review only.

## Unreleased — verification sheet

- Cloudflare verification is presented as a Kotatsu-style translucent bottom sheet over the calling screen (site host, close X, live "Solving captcha automatically…" status) instead of a full-screen black activity.
- The sheet dismisses itself as soon as the challenge is cleared and the calling catalogue/manhwa page continues loading; an inconclusive session probe can no longer strand the reader on the website.
- Applies to every source that answers with a challenge; no source-specific handling.
- Unchanged: user-operated challenge only, source-host navigation lock, `FLAG_SECURE`, first-party cookies, one challenge per source per process.
- Verification no longer locks a source permanently: a clearance that the site stops accepting is forgotten, so the sheet can open again instead of showing a dead "CAPTCHA required" screen.
- The sheet keeps the page the reader just cleared and the app parses it when the site keeps challenging the app's own socket (asurascans `/comics/...` answers `403 cf-mitigated: challenge` while `/browse` is served from cache).
- Not compiled or device-tested in this environment (no Android SDK/device); static review only.
- One verification now covers the whole source: a site whose socket stays challenged after the check is remembered and its later pages are loaded silently in the hidden browser (no prompt per chapter), while sources whose socket accepts the clearance keep the plain native path.
- A silent load that meets a chunk of the challenge shows the sheet immediately (also after 10 s), so nothing is ever hidden from the reader.
- Details page reuses the cover the grid already loaded instead of swapping in a different URL, so the cover block is filled instantly and survives the check.

## 0.6.2 — 2026-11-28

- Respect padding in existing Canvas vector icons; theme-aware feedback and consistent control targets.
- Responsive manga/source grids, two-line labels, source-grouped search hierarchy and explicit search action.
- Persistent reading-first details footer, actual saved progress summary and clearer chapter status rows.
- Separate manga/chapter reader labels and a functional page-position control delegated to existing renderer/progress code.
- Refine existing settings, More, history/bookmarks and honest download-unavailable state.
- Keep branding, themes, navigation routing, backend/parser modules, database and settings persistence intact; fourth-tab display label now Browser as requested.
- Audit, per-screen explanation, baseline hash comparison, preservation checks and tests supplied. Runtime/layout validation is device-dependent.

# 0.6.1 — Browse layout

- Source logo boxes fixed at Kotatsu's 72 × 72 dp.
- Browse title/search/filter controls moved into the source list's scrolling header.
- Logo images fill rounded boxes with no inset; thin rounded outline retained.
- Added device layout/scroll regression test (compiled, not executed).
- Existing parser/storage source unchanged; JVM regressions passed.
- Delivered APK signer differs from 0.6.0; same-key source rebuild required for in-place upgrade.

# 0.6.0 — Full Yomi parser engine

- Imported all 1,341 upstream parser Kotlin files; generated and registered 1,256 sources.
- Renamed parser namespace/modules/test filenames to yomi; visible app text now Yomi.
- Added Android host and source-aware image integration, persistent model restoration and typed error mapping.
- Added upstream favicon discovery and asynchronous logo cache integration.
- Fixed Madara themes containing empty placeholder anchors before manga links.
- Pinned compatible D8/R8 8.10.21; metadata warnings resolved.
- Bridge verification: 3,862 assertions, 13/13 recorded reading workflows. No device/live certification.
- Preserved GPL-3.0 attribution; full corresponding source included.

## Historical changes

# v0.5.5 — Cloudflare verification made reachable
- Confirmed all 30 HTTP 403 declarations are Cloudflare interstitials (none a plain block). A real Chromium 149 mobile browser failed to clear the challenge on all 15 sites tested, including ToonGod itself; one received `cf_clearance` and stayed blocked; aquareader.net is Cloudflare error 1000 (broken DNS).
- No bypass added (no solver, no TLS/fingerprint forgery, no proxy). The app already applies ToonGod's one generic "verify once, then retry with the WebView session" path to every source.
- UI: access-restricted catalogues now show "Verify in browser" (opens the existing verification browser, then retries) and "Open website", with a plain explanation about network-address blocking.
- Version 0.5.5 (versionCode 12), same debug key; all 8 parser suites still pass (32/25/38/5,600/20,224/1,908/487/448).

# v0.5.4 — MangaStream theme adapter, 5 more sites
- New audited MangaStream/MangaThemesia adapter (`.listupd/.bsx`, `#chapterlist`, `#readerarea`): hentai20, mihentai, rackusreads, rizzfables, rokaricomics now work; 58 of 301 configured.
- Diagnosed all 120 failed probes with browser headers plus TLS certificate inspection: 30 WAF 403, 28 dead hosts, 25 invalid certificate chains, 19 timeouts, 14 server/edge 5xx, 4 JavaScript-only shells. None is a parser bug; none is fixable client-side without bypassing TLS or a WAF.
- Fingerprinted all 128 remaining sites: 39 Madara, 11 MangaStream (5 now enabled), 4 other engines, 74 custom/JS platforms needing bespoke adapters.
- Suites: 32 + 25 + 38 + 5,600 + 20,224 + 1,908 + 487 + 448 checks, all passing. APK 0.5.4 (versionCode 11), same debug key.

# v0.5.3 — Mgeko, WEBTOON and honest empty states
- Added Mgeko and official WEBTOON connectors: 53 configured / 301 declared. Both passed a live public-HTTP workflow (catalogue, details, chapters, reader, first image 200).
- MangaDex: a title whose English chapters are all publisher links now reports "no hosted English chapters" instead of an empty chapter list.
- Every unconfigured source tile now shows its recorded reason plus an "Open website" button; 120 domains are unreachable (403/TLS/timeout) and 128 expose no parseable catalogue, reported rather than faked.
- Removed HotCabaret Scan from the working set: HTTP-only reader images cannot be loaded by the secure transport.
- Suites: 32 + 25 + 38 + 5,600 + 20,224 + 1,908 + 487 checks, all passing; APK 0.5.3 (versionCode 10) signed with the same debug key.

# v0.5.2 — measured source expansion
- Added nine fixture-backed Madara profiles, plus independent MangaDex and Dynasty Scans connectors: 39 configured / 300 declared.
- Recorded-response and opt-in public native-HTTP tests, explicit capability limits and source evidence.
- Preserved the v0.5.1 startup fix and existing app UI/database source.
- Device testing remains pending for additions; see the expansion report.

# Changelog

## 0.4.1 — 2026-11-27 — source-engine correction patch

- Removed internal status text/icons/pin badges from Explore tiles; kept only existing-size edge-to-edge real logos and source names.
- Bundled 28 genuine logo/icon assets, including ToonGod's claimed-brand icon from Brandfetch. Smaller original favicon assets may remain soft on high-density displays.
- Added 12 independently captured profiles; now 27 fixture-backed profiles plus one experimental ToonGod connector. HotCabaret capture retained as evidence but disabled because its page-image URLs are HTTP-only. 272 declarations still lack a connector.
- Corrected ToonGod's catalogue to the `webtoon/` archive and genre routing to `webtoon-genre`; no cleared live DOM or completed challenge available.
- Added observed catalogue sort/genre links, refresh, details metadata, stage-specific safe diagnostics and session-sensitive caching.
- Removed Richto search support when live results were unsuitable; only evidenced capabilities advertised.
- Public native-JVM sample workflow: 26 first-page image signatures, 27 cover signatures; Tia image 400 and ToonGod catalogue 403 remain unresolved.
- Local regression/build: 20,224 recorded fixture assertions, 38 correction checks, 25 browser-session simulations and 32 HTTP/registry checks pass. App/device-test APK compiled, never executed on Android here.
- VersionCode 6 permits upgrade from the previous code-5 debug build with the matching key. Version name 0.4.1 distinguishes delivered corrections; not production certification.
- Preserved all 300 identifiers/base URLs and database schema/source files; no reset or migration. Reader/download limitations unchanged.

## 0.4.0 — 2026-11-27

Source repair batch; no replacement app, no database migration, no layout redesign.

### Browser-assisted verification addition (versionCode 5; version name unchanged)
- Added a visible, non-exported WebView for the website's own user-operated verification; first-party CookieManager storage/native cookie bridge and matching installed WebView UA.
- Added status-independent challenge detection, bounded foreground verification coordination, cancellation/timeout handling, one automatic original GET retry, and deliberate read-only AJAX continuation only.
- Confined HTTPS hosts and redirects, excluded WebView backup/transfer, disabled debugging/permissions/mixed content/TLS bypass, and avoided cookie/token diagnostic output.
- Added an experimental runtime-gated ToonGod adapter without changing the 15 fixture-backed connectors; 284 sources still have no connector. Superseded the old unsupported rationale.
- Local checks: 25 verification simulations + 17,647 fixture assertions + 32 transport/registry checks, all passing; debug APK and instrumentation test APK compile. Instrumentation tests were **not executed**.
- Fresh probes found ToonGod and four other sites challenged; MangaDex homepage returned 200. No cleared ToonGod HTML or successful real-device catalogue/reading/restart test was obtained.
- See browser verification architecture and acceptance documents; actual challenge completion and native acceptance are mandatory device gates, not assumed results.

### Changed
- Replaced blanket generic Madara registration with 15 explicit, researched profiles (12 Madara + MangaPill + TCB + Assorted Scans).
- Preserved 300 source IDs/base URLs and database module bytes/schema v1.
- Added honest research statuses and partial/unverified UI labels; unimplemented sources remain listed and stored pins remain intact.
- Corrected 6 Madara manga-search forms; disabled unverified search on 6 other Madara profiles. 7 sources advertise search in total.
- Observed next-link/AJAX pagination; source-owned identifiers, exact chapter URLs, ordered lazy image extraction and foreign-host rejection.
- Classified DNS/TLS/404/MIME/challenge errors; bounded retries, no form-POST retry, text cache and active-connection cancellation.
- Reworked background image loading with bounded disk/bitmap caches, recycled-view cancellation and real brand/icon discovery. Removed letter overlay and padding within the existing logo tiles.
- Added Android 23–25 Java time desugaring, Gradle wrapper, fixture regressions and tests-before-upload CI.

### Known limits
- Debug APK compiled locally; no emulator/device or GitHub workflow run in this environment.
- No production signing key; upgrade compatibility requires identical signing certificate.
- 284 declared sources have no registered connector; the additional ToonGod connector is experimental/verification-pending. No claim that all 300 work.
- Downloads, local storage reading and other already-unimplemented features remain unchanged.

## 0.3.0
Original supplied application retained as the repair baseline.
