# YOMI v0.3.0 technical assessment (before implementation)

## Existing architecture to preserve

Three Gradle modules: `app` (framework Android, programmatic Java views), `database` (SQLiteOpenHelper, schema v1), and `source-engine` (JVM Java + jsoup 1.17.2). Application ID/package `com.kage.reader`, minSdk 23, compile/target 35, AGP 8.7.3, Gradle 8.9, JDK 17. Input contains no .git directory or wrapper. Preserve GitHub workflow, branding assets, storage, IDs and base URLs.

SourceConfig reads 300 declarations from assets/sources.json into SourceRegistry. Connectors.registerAll assigns MadaraSource to every non-unsupported engine=madara entry. WORKING currently means connector registered, **not tested**. SourceInfo is immutable and carries capability flags/order/verification. The supplied v0.3 baseline labeled ToonGod unsupported; this label/rationale is superseded in the browser addition by BROWSER_VERIFICATION_PENDING with an experimental runtime gate. Pin switches persist in sources table; search/feed fan out only to pinned capability-compatible connectors.

MangaSource has popular/latest/search paginated results, details, ordered chapter list and ordered image URL list. MangaEntry uses sourceId + opaque path ID; ChapterEntry uses opaque path ID, optional numeric number/date. MangaDetails is optional source-provided metadata. PageResult is immutable. Preserve these identities so favourites/history/progress remain associated with the same entries. Additive metadata fields need no database migration.

## Complete flow

Explore selects a source -> CatalogScreen resolves registry connector -> Async runs popular/latest/search off main thread -> MangaGridAdapter displays cover/title -> DetailsScreen independently retrieves metadata/chapters -> ReaderSession transfers chapter list -> ReaderActivity retrieves getPages -> ImageLoader decodes background images. ChapterOrder drives read-first and next/previous. Reader supports vertical and horizontal LTR/RTL modes, progress/history, bookmarks, settings; no replacement warranted.

Catalog already implements generation checks, cancellation tokens, deduplication by source-local ID, infinite paging and retry state. Search groups results by source and has show-all paging; Feed shows latest manga strips, not individual chapter update records. Errors are isolated per source. Details loads the same page twice concurrently (metadata and chapters); HTTP response caching/single-flight is appropriate. Reader uses a lifetime token and generation checks but doesn't promptly abort prior chapter network work when navigation changes.

## Defects identified in code

* Generic Madara routing on 299 entries is unjustified; sources include custom HTML, MangAdventure, JavaScript applications and non-content/repurposed domains.
* Madara guesses catalogue slugs; always advertises next page when results nonempty; treats parser mismatch like no results; drops URL queries; accepts foreign-host IDs; chapter AJAX failures are swallowed and an unobserved legacy API is attempted.
* Chapter thumbnail anchors may be selected instead of titled chapter anchor; localized chapter numbers aren't parsed. Lazy image extraction can prefer placeholders to real srcset.
* HTTP only cooperatively cancels between reads; 200 challenge pages are not classified; text vs binary MIME is not validated; HTTP 404 shares site-unavailable category; DNS/TLS failures become generic network error. POST is retried regardless of idempotence. No text cache/single-flight.
* ImageLoader has only bitmap memory cache except logos; permanent negative logo cache prevents temporary failures from retrying; only common icon paths tried; no actual metadata logo discovery. ICO often cannot be decoded by Android BitmapFactory.
* Explore overlays a first letter underneath logo, adds 10dp padding and CENTER_INSIDE, and displays Unverified. Existing square dimensions should be retained with neutral fallback, zero padding and CENTER_CROP.
* Source-management wording says working for unverified generic connectors. Diagnostics must distinguish implementation from verification.
* Existing source-engine self-test covers loopback networking/registry, not real parsers. CI uploads APK before running tests. No Android device tests supplied.

## Storage and other screens

SQLite tables: manga (unique source_id + source_manga_id), favourites, history, progress (manga+chapter), bookmarks, sources, downloads. Foreign keys/WAL enabled, schema remains v1. syncSources updates declarations without clearing pins; database migration/replacement is unnecessary. History/favourites/bookmarks use stored MangaRecord and existing reader navigation. Local storage and offline downloads are explicitly unimplemented; leave their existing screens unchanged, do not manufacture functionality.

## Research gate and batch scope

All 300 base URLs were attempted independently with TLS verification. HTTP 200 does not mean usable manga. 81 homepages showed Madara evidence; a separate workflow probe investigated those catalogue/detail/chapter/image paths, including public AJAX where shown. Full evidence-based production profiles, parser fixtures, and end-to-end Android verification remain separate gates. Do not extrapolate theme evidence or Python probes to all titles or Android compatibility. Keep unimplemented sources and their pins/IDs in inventory, but stop automatically routing them through an incompatible connector. This routing change is justified by actual incompatibility, not removal of a working implementation.

API/JavaScript sources whose public requests return browser challenges remain blocked; no cookies, CAPTCHA solving, authentication, TLS bypass or paywall bypass. Homepage redirects are recorded, not silently committed as base URL changes.
