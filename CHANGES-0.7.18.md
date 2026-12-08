# 0.7.18 — Plugin catalogue runtime compatibility

- Fixed a definite host incompatibility exposed by the official AchyManga API-1.6 extension: its lazy client checks for UncaughtExceptionInterceptor, UserAgentInterceptor and CloudflareInterceptor. The previous host had none, so the client could not be created before any catalogue HTTP request.
- Added those interceptors with actual error handling, source-header-preserving user agent defaults, challenge reporting and the existing shared WebView cookie jar. Challenges are not bypassed or automatically solved.
- Updated the extension host to OkHttp 5.3.2 and added Brotli, Zstandard and kotlinx JSON/Okio dependencies. The old final APK lacked 16 type/member references required by this extension; both new final APKs satisfy all 306 audited external library member references.
- Register Android Application alongside Context, because the extension requests Application for its filter-cache directory.
- Use the installed WebView user agent when available rather than a hard-coded Chrome version.
- Show a short failure message above Retry. Missing runtime failures say “Extension runtime unavailable. Update Yomi.” A plain HTTP 403 is Access denied, not assumed CAPTCHA; explicit cf-mitigated challenge responses are marked as challenges.
- No change to plugin listing, source identity/replacement, source registry persistence, details-page layout, installed APK files or database schema. Their 0.7.17 implementations are retained.

Build: 0.7.18 / version code 38. Standard and Preview use the same signing certificate as their prior delivered variants. Back up first and install over the matching variant. Never uninstall or clear app data to update.

Verification is partial: builds, static ABI checks and regression tests passed. Actual installed-extension catalogue execution, covers, image descrambling and reading remain unverified on Android. See VERIFICATION-0.7.18.md.
