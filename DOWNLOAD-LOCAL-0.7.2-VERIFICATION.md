# Yomi 0.7.2 — Downloads and Local reading

## Changes
- Download settings, save, chapter selection and folder sheets use the shared app theme, concise labels and spaced controls. Shared bottom-sheet animation is retained.
- Removed the Create subfolder choice from the folder sheet. Existing storage records and folder handling remain intact.
- Local titles open the earliest available saved chapter on first use, or resume the remembered chapter, page and vertical offset. Existing history/progress is used as a fallback.
- Downloads snapshots and Local queue reads run in the background. Downloads uses lazy manga cards and a bounded expanded chapter preview; the full chapter list is also lazy.
- Downloaded chapters have filled accent dots with a soft halo. Pending dots remain outlined; failures use the error colour.
- Left chapter button goes to the previous chapter; right goes to the next. Previous opens its final page; next opens its first.
- In long-strip mode, a deliberate upward drag at the end advances; a downward drag at the start returns. Ordinary scrolling into an edge, short drags, horizontal drags and cancelled/multi-touch gestures do not advance. In paged modes, vertical boundary flings also change chapters.
- Chapter range selection, retry, pause/resume, cancellation and chapter deletion remain available. Long-press a download card for cancellation and selected chapter deletion.
- Numeric offline chapter lists are sorted oldest-first. New download selections persist their oldest-first order; nonnumeric legacy entries use the source ordering fallback.

## Verification
- Both debug APK builds passed: standard and side-by-side Preview, version 0.7.2 / 22.
- Android instrumentation test APK compiled; instrumentation tests were not run on a device.
- Android lint completed with zero errors and 96 warnings.
- JVM boundary harness passed 9 gesture cases and 4 legacy ordering cases.
- Existing ordered image-loading harness passed sequential loading, duplicate suppression, explicit retry, recycled view protection and chapter cancellation checks.
- Existing archive, manga scheduler, layout metrics, theme palette and startup timing checks ran successfully through preBuild.
- Final APK ZIP integrity, package/version metadata, new classes, signing certificate and compatibility with the delivered 0.7.1 certificate are checked during packaging.
- No Android device/emulator interaction or screenshot comparison was performed. The UI appearance, freeze under a real download workload and exact gesture/offset behaviour still require phone acceptance testing.

## Installation safety
The two 0.7.2 APKs use the same debug certificate as the two delivered 0.7.1 APKs. Each can update its corresponding 0.7.1 package without an intentional data reset. The standard APK cannot update an older app signed with the original unavailable signing key. If Android rejects an update, do not uninstall the existing app to force it; use Preview alongside it or build the source with the original key.

The Preview app has separate private data. It does not automatically copy the standard app's library or download index.

## Phone acceptance checklist
1. Open Settings → Downloads during active downloads; confirm it remains responsive.
2. Check Save manga, Download settings and Download folder sheets; confirm app colours, readable spacing and no Create subfolder option.
3. Tap an unread Local title: earliest saved chapter should open directly. Scroll within a page, leave, then reopen to check resume offset.
4. Use left/right chapter buttons; check earlier/later chapter and expected starting page.
5. Drag up deliberately at the bottom of a chapter; drag down at the top. Normal scrolling in the middle must not change chapters.
6. Expand download cards and verify completion dots, range selection, cancellation and selected deletion.

Source defaults to the standard package. Set YOMI_SIDE_BY_SIDE=1 for Preview. No signing key, SDK configuration or build cache is included.
