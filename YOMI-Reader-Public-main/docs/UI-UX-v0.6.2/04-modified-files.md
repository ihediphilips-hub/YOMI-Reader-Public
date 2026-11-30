# Modified-file inventory

Baseline: 2,063 files. 22 existing files edited; zero baseline files removed. 18 files added (layout helper, tests, reports, inventory, patch and evidence). Every existing edit was made in the extracted working copy after a backup.

## Existing files modified

- `.github/workflows/android-apk.yml` — current version/build metadata or documentation; no dependency/backend change
- `BUILD-NOTES.txt` — current version/build metadata or documentation; no dependency/backend change
- `CHANGELOG.md` — current version/build metadata or documentation; no dependency/backend change
- `README.md` — current version/build metadata or documentation; no dependency/backend change
- `app/build.gradle` — current version/build metadata or documentation; no dependency/backend change
- `app/src/main/java/com/kage/reader/MainActivity.java` — navigation labels, targets, states; original routing intact
- `app/src/main/java/com/kage/reader/ReaderActivity.java` — title hierarchy and wired page slider; original reader/progress paths intact
- `app/src/main/java/com/kage/reader/ui/BookmarksScreen.java` — row spacing and minimum height
- `app/src/main/java/com/kage/reader/ui/BrowseScreen.java` — responsive source rows/language and scrolling-header controls
- `app/src/main/java/com/kage/reader/ui/CatalogScreen.java` — responsive grid and actual selected/sort controls
- `app/src/main/java/com/kage/reader/ui/DetailsScreen.java` — reading-first persistent footer, saved-progress summary and chapter hierarchy
- `app/src/main/java/com/kage/reader/ui/DownloadsScreen.java` — honest unsupported-state heading
- `app/src/main/java/com/kage/reader/ui/FavouritesScreen.java` — responsive grid and spacing
- `app/src/main/java/com/kage/reader/ui/HistoryScreen.java` — row spacing
- `app/src/main/java/com/kage/reader/ui/IconView.java` — respect padding and accessibility labels
- `app/src/main/java/com/kage/reader/ui/MangaGridAdapter.java` — measured responsive 2:3 cover cells and two-line titles
- `app/src/main/java/com/kage/reader/ui/MoreScreen.java` — heading and actual-row hierarchy
- `app/src/main/java/com/kage/reader/ui/SearchScreen.java` — explicit existing search action, input/source-group hierarchy
- `app/src/main/java/com/kage/reader/ui/SettingsScreen.java` — actual settings sections and shared selectors
- `app/src/main/java/com/kage/reader/ui/SourceListScreen.java` — shared accent switch and clearer pin terminology
- `app/src/main/java/com/kage/reader/ui/Strips.java` — two-line labels and feedback used by search/updates
- `app/src/main/java/com/kage/reader/ui/Ui.java` — shared geometry, feedback, target sizes and typography

## Added files

- `app/src/androidTest/java/com/kage/reader/UiPolishDeviceTest.java`
- `app/src/main/java/com/kage/reader/ui/LayoutMetrics.java`
- `docs/UI-UX-v0.6.2/01-audit-and-reference-plan.md`
- `docs/UI-UX-v0.6.2/02-screen-changes.md`
- `docs/UI-UX-v0.6.2/03-verification.md`
- `docs/UI-UX-v0.6.2/04-modified-files.md`
- `docs/UI-UX-v0.6.2/05-baseline-file-hashes.json`
- `docs/UI-UX-v0.6.2/06-change-manifest.json`
- `docs/UI-UX-v0.6.2/07-ui-refinement.patch`
- `docs/UI-UX-v0.6.2/evidence/device-status.txt`
- `docs/UI-UX-v0.6.2/evidence/final-apk-signature.txt`
- `docs/UI-UX-v0.6.2/evidence/final-build.log`
- `docs/UI-UX-v0.6.2/evidence/initial-build.log`
- `docs/UI-UX-v0.6.2/evidence/layout-test.log`
- `docs/UI-UX-v0.6.2/evidence/preservation-test.json`
- `tests/ui-polish/LayoutMetricsTest.java`
- `tests/ui-polish/README.md`
- `tests/ui-polish/verify_preservation.py`

## Protected regions

1,951 protected baseline files were checked byte-for-byte: database, source-engine, yomi-engine, yomi-parsers, processor, core services, assets/resources, wrapper, KageApp, VerificationActivity, manifest and root build configuration. Selected original navigation/read/favourite/progress method bodies and theme palette code were also checked exactly. Other untouched baseline files are included in the complete source ZIP.

## Rollback / review

The unified patch includes only modified existing text files; new files are listed separately. Reverse-apply the patch against the supplied final source if reverting existing UI edits, then remove added helper/test/report files as appropriate. Do not delete user app storage. The complete 0.6.1 baseline remains a separate deliverable from the earlier work; backups were taken before edits. Hash inventory and changed-file manifest support precise review.
