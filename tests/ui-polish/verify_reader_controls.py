"""Source-level UI and feature-preservation checks; not an Android runtime test.
Usage: python tests/ui-polish/verify_reader_controls.py --baseline PREVIOUS_SOURCE.zip --project PROJECT
"""
import argparse, zipfile, re, json
from pathlib import Path
parser=argparse.ArgumentParser();parser.add_argument('--baseline',required=True);parser.add_argument('--project',required=True)
a=parser.parse_args();p=Path(a.project);checks=0

def check(ok, message):
 global checks
 checks+=1
 if not ok:raise AssertionError(message)

def method(text,name):
 m=re.search(r'(?:public|private|protected)\s+(?:static\s+)?[\w<>\[\], ?]+\s+'+re.escape(name)+r'\s*\([^)]*\)\s*\{',text)
 if m is None:raise AssertionError('missing method '+name)
 n=m.end();d=1
 while d:
  if text[n]=='{':d+=1
  if text[n]=='}':d-=1
  n+=1
 return text[m.start():n]

allowed={'app/src/main/java/com/kage/reader/ReaderActivity.java','app/src/main/java/com/kage/reader/ui/Ui.java','app/src/main/java/com/kage/reader/ui/DetailsScreen.java','app/src/main/java/com/kage/reader/ui/IconView.java','app/src/main/java/com/kage/reader/ui/CatalogScreen.java','app/src/main/java/com/kage/reader/ui/AppearanceScreen.java'}
with zipfile.ZipFile(a.baseline) as z:
 check(z.testzip() is None,'baseline CRC')
 roots=[n[:-len('app/build.gradle')] for n in z.namelist() if n.endswith('app/build.gradle')]
 check(len(roots)==1,'one baseline project')
 root=roots[0]
 baseline={n[len(root):]:z.read(n) for n in z.namelist() if n.startswith(root) and not n.endswith('/')}
identical=0
for rel,b in baseline.items():
 if rel not in allowed:
  check((p/rel).is_file(),'file removed '+rel)
  check((p/rel).read_bytes()==b,'unrelated change '+rel);identical+=1
base='app/src/main/java/com/kage/reader/'
for rel,names in {
 'ReaderActivity.java':['saveProgress','addBookmark','adjacentIndex','goChapter','step','showPage','navigateToPage','onPause','onDestroy','setModeForThisManga','menuItem'],
 'ui/DetailsScreen.java':['openChapter','readOrContinue','loadLocalState','loadRemote','loadDetails','loadChapters','rebuildShown'],
 'ui/CatalogScreen.java':['applySelection'],
 'ui/Ui.java':['applyTheme','schemeColors','presetAccent','toggle']
}.items():
 before=baseline[base+rel].decode();after=(p/(base+rel)).read_text()
 for name in names:check(method(before,name)==method(after,name),'working behavior changed '+name)
reader=(p/(base+'ReaderActivity.java')).read_text();ui=(p/(base+'ui/Ui.java')).read_text();details=(p/(base+'ui/DetailsScreen.java')).read_text();icons=(p/(base+'ui/IconView.java')).read_text();catalog=(p/(base+'ui/CatalogScreen.java')).read_text();appearance=(p/(base+'ui/AppearanceScreen.java')).read_text()
check('if (done || current)' in details,'meaningful markers retained')
check('current ? IconView.Kind.PLAY : IconView.Kind.CHECK' in details,'read/current icons retained')
check('IconView.Kind.NEXT' not in details[details.index('private final class ChapterAdapter'):details.index('private final class PagesAdapter')],'no skip icon for unread chapters')
check('sort.animate().cancel()' in details,'rapid tap cancellation')
check('sort.animate().rotation(reversed ? 180f : 0f).setDuration(240L)' in details,'animated order flip')
check('sort.setRotation(reversed ? 180f : 0f)' in details,'initial order state')
check('sort.announceForAccessibility' in details,'order announcement')
for kind in ['PREV','NEXT']:
 section=icons.split('case '+kind+':',1)[1].split('break;',1)[0]
 check('drawLine' not in section,kind+' has no vertical bar')
 check('drawPath(path, stroke)' in section,kind+' chevron retained')
check('readerPill.setStroke' in reader and 'android.graphics.Color.BLACK' in reader,'light pill black stroke')
check('Ui.isDark() ? Ui.TEXT2' in reader,'dark pill visible stroke')
check('Ui.showBottomSheet(d, sheet)' in reader,'reader shared bottom sheet')
check('Ui.showBottomSheet(dialog, sheet)' in catalog,'catalogue shared bottom sheet')
sheet=method(ui,'showBottomSheet')
check(sheet.index('dialog.show()') < sheet.index('w.setLayout('),'layout after show')
check('MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT' in sheet,'full window bounds')
check('attrs.horizontalMargin = 0; attrs.verticalMargin = 0;' in sheet,'no floating margins')
check('host.addView(scroll, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))' in sheet,'content bottom anchored')
check('sheet.setPadding(left + l, top, right + r, bottom + b)' in sheet,'navigation inset once')
check('setDecorFitsSystemWindows(false)' in sheet,'edge-to-edge sheet')
check('setNavigationBarContrastEnforced(false)' in sheet,'no enforced navigation band')
check('View.MeasureSpec.AT_MOST' in sheet,'scrollable viewport cap')
check('host.setOnClickListener(v -> dialog.dismiss())' in sheet,'outside dismiss')
check('scroll.setClipToOutline(true)' in sheet,'rounded surface clips content')
segments=method(ui,'segmented')
check('row.setPadding(dp(c, 4)' in segments,'inset segment frame')
check('round(c, on ? PILL : 0x00000000, 16)' in segments,'rounded selection')
check('segment.setStroke' in segments,'selected marker outline')
check('ViewGroup.LayoutParams.MATCH_PARENT, 1' in segments,'equal segment heights')
check('l.on(index)' in segments,'mode callback preserved')
check('itemLp.setMargins' in appearance and 'selection.setStroke' in appearance,'related popup selection fixed')
print(json.dumps({'status':'PASS','checks':checks,'byte_identical_baseline_files':identical,'scope':'source preservation and UI wiring only, not device rendering'},indent=2))
