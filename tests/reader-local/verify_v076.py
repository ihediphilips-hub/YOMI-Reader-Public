from pathlib import Path
import re,json
root=Path(__file__).resolve().parents[2];j=root/'app/src/main/java/com/kage/reader';ui=j/'ui'
b=(j/'core/BrowserSessions.java').read_text();v=(root/'app/src/main/java/com/kage/reader/VerificationActivity.java').read_text();y=(root/'yomi-engine/src/main/kotlin/com/kage/reader/yomi/bridge/YomiEngine.kt').read_text();ss=(ui/'SourceSearchScreen.java').read_text();cat=(ui/'CatalogScreen.java').read_text();loc=(ui/'LocalScreen.java').read_text();draw=(ui/'CircularSelectionDrawable.java').read_text();dd=(ui/'DownloadDialog.java').read_text();ds=(ui/'DownloadsScreen.java').read_text();u=(ui/'Ui.java').read_text()
checks={
 'verification_force_visible':'verifyVisible' in b and 'p.silent=false' in b and 'silent = false;' in v,
 'verification_ignores_cancel_cooldown':'if(force){browserPages.remove' in b and 'deniedUntil.remove(source.id)' in b,
 'verification_page_scope_includes_query':'u.getRawQuery()' in b,
 'new_plugin_sources_indexed':'refreshSources()' in b and 'indexedCount' in b,
 'single_source_search_may_verify':'token = new CancellationToken().allowInteractiveVerification()' in ss,
 'catalogue_first_load_may_verify':'CancellationToken token = new CancellationToken().allowInteractiveVerification()' in cat,
 'catalogue_verify_action_is_explicit':'verifyVisible(url, null, checkToken)' in cat,
 'parser_browser_request_is_retried':'catch (needed:YomiBrowserRequired)' in y and 'if (!token.isInteractiveVerificationAllowed()' in y,
 'parser_requests_carry_source_ownership':'sourceTagContext(info.id)' in y and 'registerSourceHost(it, req.url.toString())' in y,
 'interactive_http_waits_for_manual_check':'timeout().clearTimeout()' in y,
 'local_empty_is_centered':'frame.addView(empty, Ui.center())' in loc and 'emptyScroll' not in loc,
 'local_heading_removed':'Save something first' not in loc,
 'circle_is_small':'size=Ui.dp(c,20)' in draw and '7f*unit' in draw,
 'chapter_rows_are_spaced':'all.size()*64' in dd and 'selected.length*64' in ds and 'setPadding(Ui.dp(box.getContext(),8),Ui.dp(box.getContext(),12)' in draw,
 'chapter_rows_have_dividers':'setDivider(new android.graphics.drawable.InsetDrawable' in dd and 'setDivider(new android.graphics.drawable.InsetDrawable' in ds,
 'copy_is_brief':'No searchable sources. Check Browse Settings.' in u and 'Solving captcha automatically' not in v and 'If the browser below also stays' not in cat,
 'type_is_modest':'Math.min(sp,18f) * TEXT_SCALE' in u,
 'no_toasts':not any('Toast.makeText' in p.read_text() for p in j.rglob('*.java')),
}
assert all(checks.values()),{k:v for k,v in checks.items() if not v}
print('PASS:',len(checks),'0.7.6 structural checks (not device rendering)')
(root/'tests/reader-local/structural-verification-0.7.6.json').write_text(json.dumps(checks,indent=2)+'\n')
