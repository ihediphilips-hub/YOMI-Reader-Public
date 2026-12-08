# Verification — 0.7.23

Passed:
- Standard and Preview APK builds; correct package IDs, 0.7.23/code 43/Android 8+.
- APK integrity, manifest service permissions and DEX feature checks. Both signatures match the previous certificate: 9b238344104f765153ff207b2255fb8477d51f85992493243eb54645be58035e.
- Source-engine: 14 JUnit tests; extension-runtime: 19 debug and 19 release tests; app: 6 debug and 6 release tests. Zero final failures. Three external-APK-fixture app tests skipped per variant.
- New notification policy unit tests cover master/category combinations and required foreground-service separation. Existing update-policy tests cover trust/version checks and 2,817 captured source entries.
- app:check, source-engine:check, database:check and yomi-engine:check passed. App lint: zero errors.
- Android instrumentation compiled for both variants, including transparent-logo cropping, notification preferences/persistence, notification page creation and recycled plugin-row checks. NOT executed.
- Final source archive integrity, version and key-source equality checked. Signing keys, SDK config, build artifacts and APKs excluded from source ZIP.

Limitations:
No Android device/emulator was available. Actual phone notification permission/results, foreground queue lifecycle, background job timing, real trusted APK installs, transparent logo appearance and scrolling frame times were NOT verified on-device. No screenshot-equivalence or measured performance claim. The supplied screenshots were reviewed to identify the source box fill and desired accent-tinted plugin actions; they are not screenshots of this build.

Acceptance on phone:
1. Back up, then install over the matching variant without clearing data.
2. Browse → Plugins: logo fills the same box as Sources; globe/download icons use your selected accent. Fling/filter repeatedly; no row/icon swapping or UI freezes.
3. Check light/dark/dynamic themes and download-tap versus installed-source-long-press details.
4. With outdated trusted plugins already installed, enable Source auto update and allow notifications. See Checking, then Updating 1 of N, 2 of N, queued count and completion. Leave Yomi and verify the user-started queue continues.
5. Turn off midway: current commit can finish, but no later plugin should install. Failed signature/download must keep the old working source and report failure. Offline enable should show Waiting for internet, with a constrained follow-up check.
6. Settings → Notifications: toggle master and each category, relaunch and verify persistence. Check optional download/results/recovery, new favourite chapters and plugin notices respect them. Mandatory Android service notification can remain.
7. Verify newly discovered favourite chapters notify once; first-check baseline does not alert for existing chapters. Tap notifications and verify correct destination.
8. Check existing library/history/progress and reader connection retries.
