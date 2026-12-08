# Verification — 0.7.24

Passed:
- Standard/Preview APK builds, version 0.7.24/code 44/Android 8+, correct package IDs, integrity and signatures matching 0.7.23.
- Source-engine: 18 JUnit tests, zero failures. New replacement tests cover zero installed plugins, highest matching offer, untrusted key/repo, unrelated sites, occupied websites and manual exclusions. Real captured Vortex entry queues against a built-in source with no installed plugin.
- Existing source identity/replacement regressions and captured repository compatibility tests remain. Existing extension-runtime debug/release: 19 tests each; app debug/release: 6 tests each, zero failures; 3 external-fixture skips per app variant.
- app:check, source-engine:check, database:check, yomi-engine:check passed. App lint: zero errors.
- Device instrumentation compiled for both variants; new setting explanation test included. NOT executed.
- Final APK DEX includes native-replacement policy, autoUpdatePlan, consent guard, sequential updater and existing icon/notification fixes. Source ZIP integrity/version/source equality checks passed, keys/build artifacts excluded.

Not verified:
No connected Android device/emulator. Real source APK replacement, phone notification visibility and scrolling performance remain unverified on-device. Unit/build checks do not establish screenshot equivalence or working network installation.

Acceptance:
1. Back up and install over the matching variant without uninstalling or clearing data.
2. Enable Keiyoushi in the repository list.
3. Enable Source auto update again after upgrading and accept the trusted-plugin replacement confirmation. Allow phone notifications.
4. With a matching built-in source still native (no installed plugin), verify Checking → Updating 1 of N → results without manually opening Plugin details. Only matching built-in website/language sources and already installed updates should queue.
5. Verify replacement appears once in Sources, old library/history/progress still opens, and the source ID is retained. Subsequent checks should not reinstall an unchanged version.
6. Disable repository or auto-update, uninstall manually, try failed downloads/signatures: working providers stay intact and manually removed plugins do not return automatically.
7. Fling Plugins repeatedly and verify previous full-box logos/accent actions are unchanged. Check phone progress/results and notification category controls.
