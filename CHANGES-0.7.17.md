# 0.7.17 — Plugin/source fix

- Download icon opens Plugin details; Install runs from that page.
- Installed-source long press opens the same details layout: logo, name, identifier, Version/Language, outlined Uninstall and filled Website pills. No repository footer. Updates and recovery appear only when needed.
- Installed sources remain listed regardless of language filters. Saved plugins that fail to reload stay visible with a Needs reinstall state rather than vanishing.
- Matching website + language replaces an existing connector under its existing ID. The duplicate Webtoons.com case no longer fails with the explicit-mapping error.
- If multiple built-in connectors already share the website/language, choose the ID with the most persisted titles; ties prefer native connectors, then stable ID ordering. Show one source row, preferring the installed plugin. Other connector IDs and their records are retained for old library/history/progress, not migrated or deleted.
- Last used rows are not repeated in the language section.
- Installation/update/uninstall messages and trust prompt are shorter. Executable-code warning and signature validation remain.

Build: version code 37. Both debug APK variants use the previous delivered signing certificate. Update the matching app in place; do not uninstall or clear data.

Verification: standard/Preview builds and full checks passed. Five new production identity/listing tests passed. Added device details-layout assertions and assembled their instrumentation APK, but did not execute them. No Android device/emulator or final UI screenshot was available; matching the reference layout is implemented in the Android views, not pixel-verified. Full Keiyoushi compatibility remains experimental as documented in 0.7.16.
