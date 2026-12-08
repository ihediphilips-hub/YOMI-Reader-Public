# Verification — 0.7.22

## Passed
- Standard and Preview builds, APK integrity, correct package IDs, 0.7.22 / code 42 / Android 8+.
- Both APK signatures match the 0.7.21 certificate: 9b238344104f765153ff207b2255fb8477d51f85992493243eb54645be58035e.
- APK DEX/manifest checks: recycled Plugins holders, background logos, source update policy/worker/job and revalidating installer included. Job service requires Android's BIND_JOB_SERVICE permission.
- Source-engine: 14 JUnit tests, zero failures, including four new auto-update policy tests. The captured repository has 2,817 parsed API-1.6 sources; each is tested for no fresh auto-install and same-provider eligibility. Existing compatibility self-test: 14,103 assertions passed.
- Extension-runtime: debug and release, 19 tests each, zero failures on final full run.
- App debug and release: 4 tests each, zero failures; 3 skipped per variant because the external APK fixture is absent.
- app:check, source-engine:check, database:check, yomi-engine:check passed. App lint: zero errors.
- Device tests compiled for Standard and Preview, including recycled row identity and absence of the Update text in Plugins rows. Existing Plugin details Update and settings-highlight tests remain.
- Final source ZIP tested for integrity, version numbers, equality to final source files and absence of signing keys, local SDK configuration, build folders or APKs.

## Not verified
No connected Android device/emulator was available. On-device fling performance, toast appearance/placement, repository/network behaviour, background-job timing and real APK installation were NOT executed. Compilation and unit tests do not prove smooth scrolling or screenshot equivalence. One pre-existing timing-dependent cancellation test failed on its initial run, then passed unchanged in a targeted retry and both complete final suites.

## Device acceptance
1. Back up; install Standard over Standard, Preview over Preview. Never uninstall/clear data.
2. Open Browse → Plugins and fling in both directions, also after filtering. Check row titles and logos never swap. Compare with the uploaded lag recording.
3. Check Plugins rows have download icons; tapping a built-in replacement/outdated plugin opens details with Update. Long-press installed sources retains details behaviour.
4. In light theme favourite/copy/add a repository: the confirmation pill should be white with dark text. Reader remains silent.
5. Enable Source auto update in existing Network preferences with an outdated trusted plugin already installed. Check the update completes without blocking browsing; check existing library/history/progress. New uninstalled plugins must not be installed automatically.
6. Disable the switch; offline checks, failed downloads and changed APK signatures must leave the working provider intact. Re-enable/restart and verify the setting persists. Android may delay periodic jobs.
