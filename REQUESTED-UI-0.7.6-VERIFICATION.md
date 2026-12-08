# YOMI 0.7.6 — Verification routing, Local, spacing

1. Cloudflare verification is visible and manually completable again. Every first-party source request now carries its source identity, including repository sources installed after startup, and the check page is always shown before a clearance is accepted. A reader-initiated Verify action clears the previous cancelled-check cooldown instead of silently returning. The HTTP call deadline is lifted only while a human completes the page, so slow checks do not fail at 35 seconds.
2. Single-source searches and the first catalogue load may open the check. Global search remains a parallel sweep; blocked sources show a "Website check needed" action rather than opening many sheets at once. Parser-initiated browser requests get exactly one retry after verification.
3. Local: the "Save something first" heading is removed and the chibi/message is centred directly in the content area. The floating import button is unchanged.
4. Chapter selection: smaller circular selectors (20dp), 64dp rows, 12dp vertical insets, two-line wrapping, 14sp labels and thin inset dividers in both Save manga and Delete chapters. Cover-grid deletion uses the same circle.
5. Copy is shorter across verification, catalogue, search and empty states. Base text sizes are capped at 18sp and direct control sizes at 16sp while the user's Text size setting still scales everything.

## Verification
- Standard and side-by-side Preview APKs built; Gradle app check, JVM self-tests, instrumentation compilation and lint (zero errors) passed.
- 18 new structural checks and 13 prior design checks passed.
- Both APKs pass ZIP integrity and version/package checks; both signers match the delivered 0.7.5 APKs.
- Removed strings are absent from both APKs.

## Limits
No phone or emulator was available. The verification sheet, manual Cloudflare completion, Local centring, chapter spacing and font sizes were not rendered or run on a device. Instrumentation tests were compiled but not executed.
