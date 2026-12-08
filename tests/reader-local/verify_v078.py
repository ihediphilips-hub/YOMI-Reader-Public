from pathlib import Path
import json
root=Path(__file__).resolve().parents[2]; j=root/'app/src/main/java/com/kage/reader'
b=(j/'core/BrowserSessions.java').read_text();v=(j/'VerificationActivity.java').read_text();d=(j/'ui/DetailsScreen.java').read_text();m=(j/'ui/BrowseScreen.java').read_text()
checks={
'menu_right_edge_uses_window_geometry':'visible.right - width, location[1] + anchor.getHeight()' in m,
'menu_width_matches_compact_reference':'Ui.dp(activity, 198)' in m,
'menu_anchor_unchanged_vertical':'location[1] + anchor.getHeight()' in m,
'menu_neutral_theme_preserved':'Ui.backgroundPopup(activity, 10)' in m and '15, Ui.TEXT, false' in m,
'no_recent_clearance_false_success':'System.currentTimeMillis()-verified<VERIFIED_GRACE_MS)return true' not in b,
'exact_page_required_to_reuse_verification':'if(browserHtml(url)!=null)return true' in b,
'different_pending_urls_serialized':'!pageKey(active.url).equals(pageKey(url))' in b,
'explicit_verify_bypasses_cooldown':'if(force){browserPages.remove(pageKey(url));verifiedAt.remove(source.id);deniedUntil.remove(source.id);}' in b,
'details_and_chapters_offer_verification':d.count('if (needsWebsiteCheck(se)) { showWebsiteCheck(); return; }')==2,
'details_verify_refreshes_both':'verifyVisible(url, null, token)' in d and 'Boolean.TRUE.equals(ok)) loadRemote()' in d,
'details_verify_origin_limited':'BrowserSessions.host(candidate)' in d,
'capture_allowed':'getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE)' in v and 'addFlags(WindowManager.LayoutParams.FLAG_SECURE)' not in v,
'first_painted_challenge_uncovered':'onPageCommitVisible' in v and 'progress >= 40' in v and 'showBrowserPage(); }, 8000)' in v,
'reload_available':'Reload website verification' in v and 'browser.reload()' in v,
'no_certificate_bypass':'handler.cancel()' in v and 'handler.proceed()' not in v,
'no_permission_or_origin_relaxation':'p.deny()' in v and 'setAllowFileAccess(false)' in v and 'sessions.owns(request, url)' in v,
}
assert all(checks.values()),{k:v for k,v in checks.items() if not v}
(root/'tests/reader-local/structural-verification-0.7.8.json').write_text(json.dumps(checks,indent=2)+'\n')
print(f'PASS: {len(checks)} targeted structural checks; not a live Cloudflare/device test')
