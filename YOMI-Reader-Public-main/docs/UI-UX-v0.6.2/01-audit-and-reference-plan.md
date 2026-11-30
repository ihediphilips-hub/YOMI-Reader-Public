# Stage 1 — Baseline audit (before modification)

Baseline: complete Yomi 0.6.1 source ZIP previously delivered in this conversation. No new source ZIP accompanied the current message. 2,063 archive files inventoried and hashed; complete archive CRC validation passed. Working copy extracted separately; previous project/output not overwritten.

## Architecture

Native Android application with Java programmatic views; Android Kotlin host for parser JavaScript/bitmap integration. MainActivity hosts Screen instances in a back stack; ReaderActivity is a separate activity. VerificationActivity hosts a security-constrained user-operated WebView. KageApp owns async worker pool, SQLite database, source registry, HTTP/session services and shared image loader. Modules: app, database, source-engine, yomi-engine, yomi-parsers, yomi-parser-processor. Min SDK 23, target 35. Dependencies/build system are retained.

## Navigation

Existing code labels Library, Updates, History, Browse, More; routing uses indices 0–4 and the same Screen destinations. User explicitly requests Browser as the fourth destination name; this release will change only that display label/title, not routing/order. App manifest name remains Yomi. Library class is FavouritesScreen and Updates class is FeedScreen; class names do not justify replacing visible navigation with Kotatsu's.

## Components and styling

Ui.java: runtime palette tokens, rose/ocean/dynamic accents, System/Light/Dark themes, text/button/chip/segmented/switch factories, shared dialogs, bars, states and system-inset handling. Typography uses platform default typefaces, sp text sizes and existing bold hierarchy. IconView.java draws antialiased 24-unit vector paths on Canvas; **no SVG files exist in the archive**. Icons currently ignore View padding, causing toolbar glyphs to fill their entire 52dp targets. YomiMarkView and launcher vectors/PNGs provide existing branding and will not change. MangaGridAdapter and Strips share cover layouts. No Compose, XML screen-layout system or external icon library is present.

## Actual screens and supported features

| Screen | Implementation and working capabilities |
|---|---|
| Library | FavouritesScreen: stored explicit favourites, cover grid, open details, long-press removal |
| Updates | FeedScreen: latest listings from pinned sources; per-source loading/failure; not favourite chapter-notifications |
| History | HistoryScreen: database day groups, chapter/page/time metadata, details navigation, remove/clear with confirmation |
| Browser | BrowseScreen: scrolling title/search/filter headers, three-column source rows, 72dp logos, language/implemented filters, random, source opening and long-press pinning |
| Global search | SearchScreen: real concurrent pinned-source search, generation/cancellation guards, isolated source errors, source groups and Show all; **no saved search history/suggestions** |
| Source catalogue | CatalogScreen: popular/latest/search/genre/sort, paging, refresh, retry, source errors, legitimate verification/browser action |
| Details/chapters | DetailsScreen: details/source/author/artist/status/description/genres, favourites, Read/Continue, chapters with dates/read/current states, real reader session. No related-manga UI, chapter multi-selection/grid or download action |
| Reader | ReaderActivity: vertical/paged modes, tap/swipe navigation, LTR/RTL, fit/original, previous/next chapters, counter, saved progress, page bookmarks and settings. **No existing slider** |
| Settings | SettingsScreen + Appearance: theme/accent and mode/direction/fit selectors; no settings search |
| More | MoreScreen: incognito, honest disabled downloaded-only row, download status, bookmarks, source catalog, settings/about |
| Downloads | DownloadsScreen: explicit not-implemented status; storage table exists but **no offline download engine/range dialog** |
| Bookmarks | BookmarksScreen: saved reader pages, reopen position, confirmed removal |
| Onboarding | OnboardingScreen: brand, theme/accent and existing usage tips |
| Verification | VerificationActivity: visible browser/session checks and strict source/TLS boundaries |

## Protected code

Database module/schema, all source/parser/processor modules, KageApp initialization, core HTTP/session/source/image/progress helpers, preferences, API definitions, manifests, branding and resource assets remain untouched. UI callbacks to these services must be preserved. Any reader slider will delegate only to the existing page display/list selection and progress-saving paths; no reading engine replacement.

# Stage 2 — Reference comparison and scoped decisions

References are ten Kotatsu 9.8.4 screenshots, not templates to clone: empty History/Favourites states; Explore source grid and menu; Settings list; search and source-grouped results; catalogue grid/genre chips; reader controls; details menu; Save manga dialog.

Apply: consistent smaller vector glyphs inside generous touch targets; structured source headings; improved search proportions; responsive 2:3 covers/two-line titles; visible reading-first detail footer; readable chapter rows/status indicators; clear reader manga/chapter hierarchy with fully wired page slider; clearer actual settings sections; theme-aware existing dialogs; aligned navigation states; preserve 72dp source logos/scrolling controls.

Do not import: Kotatsu navigation/colour palette/branding, library categories, fake search history, comment controls, related recommendations, replace-source menus, downloads/range selection, settings categories without corresponding logic or chapter-selection modes. Existing non-implemented download explanation is preserved and visually clarified.

Device validation is required for actual navigation/search/network/reader/theme behavior and rendered layouts. Source/build/JVM checks alone will not be labelled as device passes.
