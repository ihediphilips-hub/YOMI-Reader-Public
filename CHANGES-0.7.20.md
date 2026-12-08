# 0.7.20 — Plugin connection reliability

Reported symptom (0.7.19): the first attempt to open details, chapters or pages failed with “Connection failed.”, and only pressing Retry worked. The cause was the host, not the plugins:

- Every plugin request ran once. Any transient network error, timeout or busy-server response became a final error.
- Details, chapters and pages were requested at the same time on one plugin instance. KeiSource plugins rate-limit per host and keep per-instance state (base-URL discovery, WebView page tokens), so the later call lost the race and looked broken.
- Reader pages were marked failed permanently after one error, so a single blip left pages blank until reopening.
- One shared two-minute limit cut off slow page resolution, and every non-HTTP exception was flattened to “Connection failed.”.

Changes:

- New per-plugin call runner: one call at a time per plugin instance, so queued calls no longer consume retries or corrupt plugin state.
- Automatic retries of what Retry used to fix: catalogue, details, chapters and images 3 attempts; pages 4 attempts. Short exponential backoff with jitter, and `Retry-After` is honoured on 408/425/429/5xx. Only transient failures (timeouts, I/O, 5xx, busy) retry; real errors such as 404, format or unsupported failures still fail immediately.
- Per-operation timeout budgets: catalogue 90 s, details/chapters/images 120 s, pages 240 s. Cancelling still stops the call at once.
- Errors keep their real cause: timeouts report a timeout, HTTP codes report the code, and missing runtime still says “Extension runtime unavailable. Update Yomi.”
- Network layer: plugin HTTP client connect 20 s, read/write 45 s, whole call 240 s, connection retry enabled and a shared connection pool. Generic client defaults 12 s/30 s.
- Reader pages and thumbnails retry on transient failures (3 and 2 attempts) instead of showing a permanent failure, and pause instead of hammering a busy host.

Unchanged: Sources page, plugin details page, installed-plugin replacement by website + language, library/history/progress, database schema, and the extension host ABI.

Build: 0.7.20 / version code 40. Android 8.0+ (minSdk 26).

Verification is partial: builds, unit tests and lint passed. Behaviour on a real device and network is not verified here. See VERIFICATION-0.7.20.md.
