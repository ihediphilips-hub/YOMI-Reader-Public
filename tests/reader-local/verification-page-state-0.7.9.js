const vm=require('vm'); const script="(function(){try{var doc=document;var href=(doc.location&&doc.location.href)||'';if(href===''||href==='about:blank')return 'loading';var t=(doc.title||'').toLowerCase();var nodes=doc.querySelectorAll('#challenge-running,#challenge-stage,#cf-challenge-running,.cf-browser-verification,#cf-please-wait,#challenge-body-text');for(var i=0;i<nodes.length;i++){var n=nodes[i],s=window.getComputedStyle(n);if(s.display==='none'||s.visibility==='hidden'||s.opacity==='0')continue;var r=n.getBoundingClientRect();if(r.width>0&&r.height>0)return 'challenge';}if(t.indexOf('just a moment')!==-1||t.indexOf('attention required')!==-1||t.indexOf('verify you are human')!==-1||t.indexOf('security verification')!==-1||t.indexOf('access denied')!==-1)return 'challenge';var b=doc.body;if(!b)return 'loading';var txt=(b.textContent||'').trim();if(b.children.length===0&&txt.length===0)return 'loading';if(doc.readyState!=='complete'&&txt.length<200)return 'loading';return 'ok';}catch(e){return 'loading';}})()";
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
