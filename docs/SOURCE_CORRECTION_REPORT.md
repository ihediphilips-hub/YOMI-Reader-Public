# YOMI v0.4.1 — source-engine correction report

Date: 2026-11-27. Application ID `com.kage.reader`; versionName **0.4.1**; versionCode **6**. This is a correction patch over the previously delivered 0.4.0/code-5 browser build. It is **not** a redesign, a 300-working-source release or a device certification.

## 1. User-reported items and disposition

| Reported issue | Correction implemented | Evidence / remaining limit |
|---|---|---|
| Explore showed internal implementation state | Source tiles now contain only the existing logo box and source name. Research/status/pin/engine text and status icon overlays are absent. Three-column sizing and tap-to-catalogue behavior retained. | Structural UI inspection; no Android render was available. Long-press pinning remains an interaction, not a visible status. |
| Logos were not genuine/full-size | 28 source tiles use locally bundled genuine site/brand icon assets. The image uses `FIT_CENTER` with a small inset so the complete logo is visible rather than cropped. Remote fallback resolves a site logo/icon; a neutral panel remains if a site is unavailable. No letter monogram or cover-art substitution. | `LOGO_EVIDENCE.json` records URL/dimensions/SHA-256. Most are 180–512 px; Assorted Scans 32×32 and Decadence 48×48 are the only genuine source favicons found and may look soft. This is honest asset resolution, not upscaled invention. |
| Website should flow to catalogue → details → chapters → reader | Source tiles still open the existing catalogue. Profiles expose evidenced catalogue/sort/genre links, catalogue refresh, load-more paging, details/chapter list and reading screens. A ToonGod route correction uses its `webtoon/` archive instead of the homepage. | 26/28 implemented profiles completed the native-JVM sample chain to a valid first-page image signature. ToonGod and Tia remain unresolved. No Android screen was executed. |
| Research all 300 individually; ToonGod first | Every preserved identifier has an individual audit record with access/route evidence. ToonGod was inspected first and separately; its archive/genre route was corrected. Twelve additional profiles were implemented from captured HTML. | Status counts: 28 partially functional (not device-certified), 108 research pending, 77 access restricted, 87 unavailable, 0 unsupported, 0 fully functional. 272 sources have no connector. A homepage probe is not a complete workflow. |
| Legitimate persistent browser verification and auto-resume | Visible user-operated WebView, first-party CookieManager persistent cookies, installed WebView user-agent shared with native HTTP, bounded probe, and one continuation of the original request. No injected JS bridge, CAPTCHA solver, TLS bypass or external-cookie import. | Implementation and 25 loopback simulations pass. **No real challenge was completed; no ToonGod DOM or Android restart/native acceptance is claimed.** |
| Honest tests and reports | Public native-JVM smoke separated from offline tests; logs, per-source audit, fixture hashes, storage comparison and device acceptance checklist supplied. | 20,224 fixture assertions; 38 correction checks; 25 browser simulations; 32 transport/registry checks. Device instrumentation compiled, NOT RUN. No emulator/device or remote CI. |

## 2. Reference screenshots

Nine supplied screenshots were inspected as workflow references. They show a source grid, a source catalogue, manga details/chapter navigation, a browser verification step and a vertical reader. They are useful for expected screen sequence and identification of the reports; they do not establish that YOMI itself completed that workflow. No reference app code, branding, screenshots or assets are copied. The existing YOMI navigation and visual language remain.

## 3. Explore and logos

- Tile visuals: `ExploreScreen` uses a 3-column adapter and existing tile width, a clipped rounded logo box, then a single-line source name.
- The internal `SourceStatus` value is read only to decide whether long-press pinning is available; it is not displayed.
- Bundled assets are real source/brand icons selected from site icon/header candidates. No generated brand lettering.
- `FIT_CENTER` preserves aspect ratio and shows the whole logo; the prior center-crop behavior could cut wordmarks.
- ToonGod's icon is from the claimed Brandfetch `toongod.org` brand profile, because its live page remained behind a challenge. It is a brand icon, not a cleared-site catalogue capture.
- HotCabaret, Kamisama, HentaiXDickGirl and Tia logo assets are bundled even where the full source workflow is not certified.

## 4. Source routing, metadata and capabilities

- **27 fixture-backed profiles:** existing 15 verified-capture profiles plus 12 newly captured profiles from the correction audit. Fixture assertions are recorded HTML regressions, not live certifications.
- **One experimental ToonGod profile:** `https://www.toongod.org/webtoon/` archive, `webtoon-genre` genre links, observed route mechanics/synthetic parser cases. Live catalogue remains HTTP 403 challenge.
- **HotCabaret:** its reading pages expose HTTP-only image URLs. Android blocks mixed content; no HTTPS rewrite, cleartext exception or TLS relaxation is added. It is not an enabled connector.
- **Richto:** search removed because the live results were unsuitable; no unverified search is advertised.
- **Tia:** catalogue/details/chapters/page list parsed in native HTTP, but first image returned HTTP 400 in Java. Image retrieval remains unresolved; earlier retrieval by a different Python client is not used as native proof.
- Capabilities remain explicit: search appears only when a real form/endpoint is observed. Catalogue options are parsed from links on the actual catalogue HTML, not guessed.
- Refresh clears response text cache and reloads page one. Details use available source fields; absent fields remain blank rather than fabricated.
- Diagnostics name the stage and safe reason code without embedding response bodies, cookies, headers, tokens or URLs.

## 5. Verification results

| Check | Result | Scope |
|---|---:|---|
| Recorded fixture assertions | 20,224 pass | Parsers/IDs/URLs/order/images/pagination fragments where captured. Repeated per-chapter checks account for most assertions. |
| Correction checks | 38 pass | ToonGod route/genre parsing, options provenance, fixture enrollment, invalid-profile rejection, synthetic labels. |
| Browser-session simulations | 25 pass | Loopback cookie/UA/cache/one-retry/host isolation protocol. Not a real challenge. |
| HTTP/registry checks | 32 pass | Loopback transport/error/redirect/session behavior. |
| Public native-JVM sample workflow | 28 profiles attempted; 27 catalogue/details/chapters/pages/cover pass; 26 first-page images pass | One title/sample chapter, public unauthenticated request. No device or CAPTCHA. |
| Search sample | 9 advertised searches pass | Exact sampled title; not search-quality certification. |
| Debug app + instrumented test APK | Compile pass | Android tests **not executed**. |
| Real device / upgrade / restart | **NOT RUN** | No device/emulator or original production key. |

Unresolved native sample failures:

- **ToonGod:** catalogue HTTP 403 with challenge; no legitimate completion or cleared DOM.
- **Tia Manhwa:** first reading-page image HTTP 400 (cover still passed). Earlier non-YOMI retrieval does not certify the native path.

## 6. Browser verification and session limits

The verification screen is visible, non-exported and user-operated. It permits the site's own JavaScript/DOM storage, but no injected bridge or stored token extraction. Cookies live in Android's app-private WebView CookieManager; `Secure`/`HttpOnly`/`Domain`/`Path`/expiry remain enforced. Native HTTP receives first-party cookies only for registered source origins. TLS errors cancel. Backup excludes the WebView profile. Debugging is disabled; the screen is `FLAG_SECURE`.

A challenge opens verification only for foreground source HTML GETs. After page finish, at most 18 bounded checks use the same cookies/UA; success requires recognizable source content, not merely HTTP 200. The original request resumes once. Cancellation/timeout/process death/orphan activity ends the request. No generic POST replay, CAPTCHA solving, token fabrication or external-browser cookie import.

Limits: a delivered site may reject WebView or native HTTP even after the challenge; cookies can expire/be revoked; same origin sites share the WebView partition; third-party auth origins may fail; session-only cookies do not survive process death; persistence across a real force-stop/restart is not proven.

## 7. Security and preservation checks

- HTTPS only; cleartext traffic disabled; certificate errors fail closed; no insecure TLS.
- No new Android permission; WebView remains non-exported, no file/content access, mixed content blocked, third-party cookies disabled, permissions denied, multiple windows disabled.
- No JavaScript interface, no injected challenge automation, WebView debugging off, verification screen screenshot-protected.
- 300 IDs and 300 unique base URLs preserved. Database module schema v1 and source files remain unchanged; no migration/reset.
- Debug signing certificate compared with the previously delivered debug APK; this is not proof of matching the user's installed build. No production key included.
- Existing reader/settings/storage interfaces retained. Downloads and local-storage import remain unimplemented exactly as in the baseline.

## 8. Acceptance still required on hardware

1. Install over the prior debug build only if Android accepts the certificate; verify existing favourites/history/progress remain.
2. Inspect Explore: exactly three columns, full logo containment, name only, no status text; check an unavailable source does not crash.
3. ToonGod: open source, complete the site's own legitimate verification, confirm automatic return, real catalogue details/chapters/reader and first image. Then force-stop/relaunch and confirm cookie reuse only if the site still accepts it.
4. Repeat browser flow on at least one other challenged site, plus cancellation/background/rotation/network-loss.
5. Test catalogue options, refresh, page 2, details scroll, long chapter list, vertical/horizontal reader, rapid navigation and process death.
6. Record device/WebView version, date, screenshots and exact failures. Do not claim a pass from a JVM HTML/byte check.

## 9. Delivery boundary

The APK is debug-signed and intended for testing. The source archive includes tests/evidence, not captured cookies, credentials, tokens, APKs, Gradle caches or copied reference-app code. No APK was installed here; no screenshot from this build is represented as a device run. Leaked/unknown sites and access controls are not bypassed.
