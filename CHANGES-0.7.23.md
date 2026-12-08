# 0.7.23 — Full-box plugin logos and unified phone notifications

## Icons
- Plugin rows keep their 48dp source-style rounded boxes. Remote plugin logos have transparent launcher padding trimmed on background workers and use CENTER_CROP with zero ImageView padding, filling the box instead of displaying a small launcher icon inside it. Plugin details uses the same logic at 96dp.
- Globe and download line icons use the selected app accent colour, including dynamic/light/dark themes. Recycled rows explicitly reapply it.
- Recycled rows, memory-only binds while scrolling, bounded low-priority logo workers and stale-binding cancellation are retained. Failed remote icons fall back to website branding. Opaque padding deliberately remains part of the artwork.

## Plugin auto-update
- Enabling the existing Source auto update switch immediately requests notification permission on Android 13+ and starts a foreground-backed check. The phone notification reports checking, current plugin (e.g. Updating 2 of 8), queued count, completion and failures. Only one update is installed at a time.
- A network-constrained follow-up job handles enabling while offline. Existing periodic six-hour checks remain; Android may delay them.
- Notifications → Last update status persists the latest outcome even if phone alerts are blocked. Check now starts another trusted installed-plugin check.
- The single update lane, consent/signature/package/source revalidation, rollback and source replacement remain. Turning off stops further installations, not a commit already in progress. New uninstalled plugins are never silently installed. Built-in sources still update with Yomi itself.

## Notifications settings
- A Notifications section in Settings opens one page with master control plus Favourite updates, Downloads, Plugin updates and Other notifications switches, phone permission and Android channel settings.
- All optional phone notifications use the persistent master/category preferences: source check/progress/results, favourite new-chapter alerts, existing download progress/results and reboot recovery. Other is a shared gate for future optional alert producers; it does not fabricate events.
- Favourite checks preserve the existing first-check baseline, so old chapters do not trigger false alerts. New chapters generate an aggregated notification. In-app checks remain and a network-constrained hourly background job is added while favourite notifications are enabled.
- Notification taps open Downloads, the Updates tab, or plugin notification/status settings. Intent extras are consumed so theme recreation does not reopen a destination.
- Android requires a foreground-service notification during active background downloads or a user-started plugin queue. The switches disable optional detailed alerts but cannot eliminate this required system indicator. Android/system channel permissions also control final visibility.

Library, history, progress, source identities, database schema, reader rendering and 0.7.20 connection retry behaviour are unchanged. No new reader confirmation toasts.

Android 8+; version 0.7.23 / code 43. Back up first. Install Standard over Standard or Preview over Preview. Same signer as 0.7.22; never uninstall or clear data.
