from pathlib import Path
import json,re,subprocess
root=Path(__file__).resolve().parents[2];j=root/'app/src/main/java/com/kage/reader'
v=(j/'VerificationActivity.java').read_text();b=(j/'core/BrowserSessions.java').read_text()
checks={
'watchdog_before_js':v.index('schedule(500);\n        try {\n        browser.evaluateJavascript(PAGE_STATE_JS')>0,
'lost_callback_resets':'now - checkingSince > 3_500' in v,
'navigation_invalidates_callbacks':'navigationGeneration++' in v and 'probe != probeGeneration' in v,
'no_poll_attempt_cutoff':'attempts++' not in v,
'no_http_probe':'new HttpClient' not in v and 'probes.execute' not in v,
'no_browser_forced_reload_automation':'autoReload' not in v and 'clearancePresent' not in v,
'capture_requires_real_page':'!HttpClient.looksLikeChallenge(html)' in v and 'generation == navigationGeneration' in v,
'capture_timeout_recovers':'main.postDelayed(captureTimeout, 2500)' in v and 'capture != captureGeneration' in v,
'capture_before_success_return':v.index('sessions.putBrowserHtml(request.url, finalUrl, html)')<v.index('main.postDelayed(() -> end(true), 450)'),
'exact_verified_document_reused':'sessions.markBrowserServed(request.url)' in v,
'widget_cookies_enabled':'setAcceptThirdPartyCookies(browser, true)' in v,
'cookie_does_not_prove_success':'cf_clearance=' not in v,
'single_root_insets':'root.setOnApplyWindowInsetsListener' in v and 'sheet.setOnApplyWindowInsetsListener' not in v,
'footer_background_covers_inset':'statusBar.setPadding(Ui.dp(this, 18)' in v and 'Ui.dp(this, 12) + bottom' in v,
'edge_to_edge_both_api_paths':'Ui.enableEdgeToEdge(this)' in v and 'SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION' in v,
'capture_still_allowed':'clearFlags(WindowManager.LayoutParams.FLAG_SECURE)' in v,
'security_preserved':'handler.cancel()' in v and 'handler.proceed()' not in v and 'if (sessions.owns(request, url)) return false' in v,
'manual_reload_remains':'browser.reload()' in v,
'five_minute_wait':'System.currentTimeMillis()+300_000' in b,
}
assert all(checks.values()),{k:v for k,v in checks.items() if not v}
# Execute the actual production page-state expression against deterministic DOM fixtures.
m=re.search(r'private static final String PAGE_STATE_JS = (".*?");',v)
script=json.loads(m.group(1))
node_test='''const vm=require('vm'); const script=SCRIPT;
let count=0;
function test(name, changes, expected) {
 const base={title:'Eleceed - ToonGod',readyState:'complete',location:{href:'https://www.toongod.org/webtoon/eleceed/'},body:{children:[{}],textContent:'Real manga title, chapters and description '.repeat(12)},querySelectorAll:()=>[]};
 const document=Object.assign(base,changes);
 const window={getComputedStyle:n=>n.style||{display:'block',visibility:'visible',opacity:'1'}};
 const result=vm.runInNewContext(script,{document,window});
 if(result!==expected)throw Error(name+': expected '+expected+', got '+result);count++;
}
const visible={getBoundingClientRect:()=>({width:100,height:50})};
const hidden={style:{display:'none',visibility:'visible',opacity:'1'},getBoundingClientRect:()=>({width:100,height:50})};
test('real site after manual reload',{},'ok');
test('real site with pending ads',{readyState:'interactive'},'ok');
test('blank navigation',{location:{href:'about:blank'}},'loading');
test('missing body',{body:null},'loading');
test('empty body',{body:{children:[],textContent:''}},'loading');
test('initial tiny paint',{readyState:'loading',body:{children:[{}],textContent:'Wait'}},'loading');
test('interstitial title',{title:'Just a moment...'},'challenge');
test('human check title',{title:'Verify you are human'},'challenge');
test('visible challenge',{querySelectorAll:()=>[visible]},'challenge');
test('hidden stale challenge node',{querySelectorAll:()=>[hidden]},'ok');
test('hidden zero-size node',{querySelectorAll:()=>[{getBoundingClientRect:()=>({width:0,height:0})}]},'ok');
test('denied page',{title:'Access denied'},'challenge');
console.log('PASS: '+count+' production page-state fixtures (not live verification)');
'''.replace('SCRIPT',json.dumps(script))
p=root/'tests/reader-local/verification-page-state-0.7.9.js';p.write_text(node_test)
subprocess.run(['node',str(p)],check=True)
(root/'tests/reader-local/structural-verification-0.7.9.json').write_text(json.dumps(checks,indent=2)+'\n')
print(f'PASS: {len(checks)} verification structural checks; 12 production JS fixtures')
