# Stage 3 — Screen-by-screen implementation

Native Java views were edited in place. No screen class, feature, service, database or dependency was replaced. References guided density and hierarchy only; Yomi name/artwork/palette and original routes remain.

| Screen / component | Before → after | Existing behavior retained |
|---|---|---|
| Shared vector icons | 52dp toolbar glyphs ignored 14dp padding → path drawing centred in the 24dp content box inside the same 52dp target; semantic labels | Same Canvas paths, stroke style and icon kinds; no external icon pack or SVG replacement |
| Shared controls | Inconsistent 40/44/48dp text controls → minimum 48dp chips/segments/buttons/switches; selected state and palette-derived ripple feedback | Original callbacks and rose/ocean/dynamic light/dark colours |
| Main navigation | Existing pill/labels → 24dp icons, consistent 72dp minimum rows, selected/accessibility labels and feedback | Same five indices, order and destinations; fourth display caption Browse → Browser as explicitly requested |
| Library | Fixed three-column covers → width-responsive 2–6 columns, 2:3 covers and consistent two-line titles | Explicit favourites, details opening, long-press removal and empty state |
| Updates | Shared strips receive more consistent two-line labels/spacing/feedback | Actual latest listings from pinned sources, loading/error handling; no notification feed invented |
| History | Slightly denser rows → clearer vertical spacing; shared icon target fix applies to delete/back | Day grouping, chapter/page/time information, open details, delete and confirmed clear |
| Browser | Fixed three-column tiles/single-line labels → responsive 2–6 source columns, two-line names and language metadata; clearer search/count actions | Existing 72×72dp cropped rounded logos, source asset mapping, language/implemented filters, random, source opening and long-press pinning. Title/search/filters remain in the ListView scrolling header |
| Global search | Keyboard-only submission → explicit toolbar search action too; 16sp input; source-name/language hierarchy and 48dp Show all targets | Concurrent pinned-source searches, generation/cancellation guards, per-source errors and original Show all destination/query; no fake history/suggestions |
| Source catalogue | Fixed three columns/small mode chips → responsive manga cells, 48dp controls, theme-aware selected popular/latest states, consistent sort dialog | Popular/latest/search/genre/sort, paging, refresh/retry and source verification/browser flow |
| Details | Header favourites-primary/read-secondary controls → persistent bottom action row; Read/Continue primary and favourites secondary; actual completed/last-read summary | Same explicit favourite toggle and startIndex/readOrContinue/openChapter callbacks; unavailable Read is disabled instead of an enabled no-op |
| Chapters | Single truncated title/status text → two-line name, date/read/current metadata, status marker and current-row surface | Same list order, chapter click callback and completion/current data from the original database. No download/multiselect/grid actions added |
| Reader | One combined title/chapter label and page counter → separate manga/chapter lines plus 48dp page-position slider | Slider is not decorative: seeks via existing ListView selection or showPage; existing saveProgress, image loading/prefetch, tap/fling/LTR/RTL, fit, previous/next chapters, bookmarks and settings remain. Touch dragging commits on release; accessibility/keyboard changes commit directly |
| Settings/Appearance | Low-contrast section/field labels → clearer section spacing, stronger field labels, explanation of actual reader defaults and shared 48dp selectors | Same preference setters and theme recreation. Only actual options shown; no placeholder settings search/categories |
| More | No tab heading/small subtitles → More heading, aligned 64dp rows and clearer subtitle hierarchy | Incognito, downloads status, bookmarks, source catalog, settings/about; downloaded-only stays disabled |
| Downloads | Empty-state heading No downloads → Offline downloads | Honest not-implemented explanation unchanged; no Save manga dialog/range picker created without an offline engine |
| Bookmarks | Row spacing/height and shared targets refined | Actual saved page reopening and confirmed removal |
| Onboarding | Shared selectors/buttons inherit target, type and feedback fixes | Branding and original first-run preference/tip flow unchanged |
| Verification/browser dialog | Existing shared bar-icon proportions improve; genre/sort dialogs now follow theme | VerificationActivity, session restrictions, TLS controls and all transport code byte-identical |

## Explicit boundaries

No replacement logo, launcher asset, app name, colour values, parser/source registry, database schema, settings storage, network client or navigation destination. No comments/related recommendations/library categories/download engine/search-history engine was added. Existing chapter arrow behavior, including boundary Toasts, is preserved. The reader slider is the only new functional affordance and delegates to existing page/progress paths.

## Layout and runtime limits

Responsive geometry is asserted over 240–1600dp. This is not a rendered pixel review: font scaling, OEM widgets, rotation, system insets and real network workflows still need device validation. No simulated/mock screenshot is presented as an app screenshot.
