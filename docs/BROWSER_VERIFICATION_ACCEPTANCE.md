# Browser verification — real-device acceptance checklist

## Status

**All real-site interactive rows below are NOT RUN.** There was no connected Android device/emulator or user-operated challenge browser in this environment. Do not replace 'NOT RUN' with 'PASS' based on JVM simulation or compilation.

Use the user's described Kotatsu behavior as the functional reference. Attach actual YOMI results to this checklist after testing; no Kotatsu screenshot files were attached to this workspace.

## Setup

- Use a physical Android device with current Android System WebView; record Android version, WebView version, application versionCode (5), and network type.
- Install only with the same signing key as an existing YOMI installation if retaining its data. Do not uninstall to work around a signature mismatch.
- Back up reader data. Do not publish cookies, challenge tokens, authorization headers, private query parameters or WebView profile files.
- For challenge behavior, use normal permitted browsing and manually complete only what the website asks. Do not use automated challenge test frameworks on production websites.
- Start with a stable network; avoid changing IP midway through verification.

## ToonGod sequence

| Step | Expected behavior | Actual result |
|---|---|---|
| 1. Explore → ToonGod | Existing layout retained; experimental source opens | NOT RUN |
| 2. Initial catalogue GET is challenged | A translucent bottom sheet (site host, close X, `Solving captcha automatically…`) rises over the catalogue with the actual website inside; no fake/empty success | NOT RUN |
| 3. User completes website challenge | Challenge is operated visibly by the user, not automation; status text stays readable | NOT RUN |
| 4. Browser/native session check | Same WebView UA and origin cookies are used; no recursive browser | NOT RUN |
| 5. Automatic return | Sheet dismisses itself showing `Verification successful. Returning to …`; original ToonGod catalogue resumes without manual Back and is not left on the website | NOT RUN |
| 6. Catalogue | Actual titles/covers match the website; record sample non-sensitive title/count | NOT RUN |
| 7. Open manga | Actual details retrieved; source-local ID preserved | NOT RUN |
| 8. Chapters | Actual chapter count/order/labels; AJAX only if observed | NOT RUN |
| 9. Reading | Pages load in order, with source-owned image headers; no challenge HTML decoded as image | NOT RUN |
| 10. Navigate back | Selected source and catalogue navigation remain intact | NOT RUN |
| 11. Force-stop, restart | Still-valid persistent session is reused if permitted; otherwise re-verification appears | NOT RUN |
| 12. Cookie expiration/revocation | Re-verification occurs without an endless loop or false success | NOT RUN |

Record whether native requests are accepted **after** WebView verification. A successful-looking WebView or `cf_clearance` presence alone is not a PASS for steps 5–9.

## Failure/continuation cases

| Case | Expected | Actual |
|---|---|---|
| User cancels | Return to unchanged caller/error state; no continuation | NOT RUN |
| Two details/chapter tasks challenged | One verification window for same source; waiters resume safely | NOT RUN |
| Second, unrelated source challenged | No cookie forwarding; browser requests serialized | NOT RUN |
| User leaves app during verification | Polling pauses; background browser is not repeatedly launched | NOT RUN |
| Main Activity resumes while request begins | Coordinator tolerates short lifecycle timing race | NOT RUN |
| Site has a TLS error | WebView cancels; no proceed/ignore option | NOT RUN |
| Cross-source top-level redirect | Blocked in WebView; not accepted as verification completion | NOT RUN |
| OS kills process during verification | No orphan token/request replay; task restoration limitation reported | NOT RUN |
| WebView renderer crashes | Verification fails safely without app continuing a false session | NOT RUN |
| Native request remains 403 after challenge | Limited retry; explicit restriction; no bypass/fingerprint modification | NOT RUN |
| Session cookies only | No guaranteed restart survival; site expiry honored | NOT RUN |
| Normal page includes Cloudflare JSD | Not treated as challenge merely because of the script | NOT RUN |

## Other sites

Fresh unverified HTTPS probes found challenges on Asura, ManhwaTop, Amuy and AllPornComic. Their adapters are not automatically implemented by this addition. The Explore dialog offers **Verify website** for unimplemented entries; it must still say the adapter is missing after verification. Repeat browser/session/expiration investigations separately for each, and do not claim a catalogue/reader workflow until a real parser exists.

| Website | Initial HTTP probe | User verification | Native reuse | Catalogue/chapters/pages | Restart |
|---|---|---|---|---|---|
| ToonGod | 403, Cloudflare challenge | NOT RUN | NOT RUN | NOT RUN, experimental adapter | NOT RUN |
| Asura | 403, Cloudflare challenge | NOT RUN | NOT RUN | Adapter pending | NOT RUN |
| ManhwaTop | 403, Cloudflare challenge | NOT RUN | NOT RUN | Adapter pending | NOT RUN |
| Amuy | 403, Cloudflare challenge | NOT RUN | NOT RUN | Adapter pending | NOT RUN |
| AllPornComic | 403, Cloudflare challenge | NOT RUN | NOT RUN | Adapter pending | NOT RUN |
| MangaDex | 200 homepage in this probe | Not triggered in this snapshot | NOT RUN | Adapter pending | NOT RUN |

## Device cookie-bridge instrumentation

Compiled instrumentation tests use reserved example domains, no network/challenges. On a connected test device:

```sh
./gradlew :app:connectedDebugAndroidTest
```

This checks native CookieManager→HTTP continuity, first-party host isolation, matching UA, cookie write callbacks and bridge-object recreation. It does not replace the manual production website sequence or force-stop/restart test.

## Acceptance decision

Do not promote ToonGod from `BROWSER_VERIFICATION_PENDING` until the above catalogue/details/chapters/pages/restart evidence is recorded. If WebView clears but native HTTP remains denied, record **LIMITED: browser-only access, native session rejected**. If the website DOM differs, record **LIMITED: parser research required**. Never classify those cases as supported merely because the verification browser is implemented.
