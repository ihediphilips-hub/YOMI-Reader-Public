# 0.7.19 — Separately loaded extension compatibility

- Fixed a host DEX compatibility problem missed by 0.7.18's symbol-only audit. The old build targeted Android 6 for compilation, so D8 rewrote interface defaults into host-only companion methods. Independently compiled extension APKs could not inherit those implementations. The official Aethon Webcomics APK has ten serializers missing inherited typeParametersSerializers implementations in the old host, plus its inherited source-preferences implementation. These are definite runtime incompatibilities, not proof of CAPTCHA or an unavailable website.
- The app now requires Android 8 (API 26), matching the existing minimum for loading API-1.6 extension APKs. The final host retains real interface default/static methods. Android 6/7 cannot install this update; stay on the older app for built-in sources there.
- Updated coroutine core/Android dependencies to 1.11.0. Official AllManga and MangaFire APKs require newly available static coroutine members.
- Added real host AppInfo version methods needed by MangaDex.
- Restored historical/current Jsoup helper signatures and preserved the internal runtime exception cause without exposing raw exceptions in the UI.
- Extended the final-APK audit to validate inherited abstract-method obligations, not just referenced symbols. Both final APKs pass checks for ten official extension APKs.
- No changes to Sources listing/replacement, plugin details UI, library, history, reading progress, installed-extension storage, or database schema.

Build: 0.7.19 / code 39. Back up first; install Standard over Standard or Preview over Preview. Do not uninstall or clear data. See VERIFICATION-0.7.19.md for checks and limits.
