"""0.7.13 source/feature-preservation checks. Not a device or visual test."""
import argparse, zipfile, json, re
from pathlib import Path
p = argparse.ArgumentParser()
p.add_argument('--baseline', required=True)
p.add_argument('--project', required=True)
a = p.parse_args(); root=Path(a.project); count=0

def check(condition, message):
 global count
 count += 1
 if not condition: raise AssertionError(message)

def method(text, name):
 m=re.search(r'(?:public|private|protected)\s+(?:static\s+)?[\w<>\[\], ?]+\s+'+re.escape(name)+r'\s*\([^)]*\)\s*\{',text)
 if not m:raise AssertionError('Missing method '+name)
 i=m.end();level=1
 while level:
  if text[i]=='{':level+=1
  if text[i]=='}':level-=1
  i+=1
 return text[m.start():i]

allowed={'app/build.gradle','app/src/main/java/com/kage/reader/ReaderActivity.java'}
ui='app/src/main/java/com/kage/reader/ui/'
allowed.update(ui+n+'.java' for n in ['Ui','SavedSearchScreen','SettingsSearchScreen','CatalogScreen','SourceSearchScreen','DetailsScreen','SearchScreen','BrowseSearchScreen','MigrateScreen','RepositoriesScreen'])
with zipfile.ZipFile(a.baseline) as z:
 check(z.testzip() is None,'Baseline ZIP integrity')
 prefix=next(n[:-len('app/build.gradle')] for n in z.namelist() if n.endswith('app/build.gradle'))
 base={n[len(prefix):]:z.read(n) for n in z.namelist() if n.startswith(prefix) and not n.endswith('/')}
unchanged=0
for name,data in base.items():
 if name not in allowed:
  check((root/name).is_file(),'File retained: '+name)
  check((root/name).read_bytes()==data,'Unrelated file unchanged: '+name)
  unchanged+=1
for name,names in {
 'ReaderActivity':['saveProgress','addBookmark','adjacentIndex','goChapter','step','showPage','navigateToPage','onPause','onDestroy','setModeForThisManga','menuItem'],
 'ui/DetailsScreen':['openChapter','readOrContinue','loadLocalState','loadRemote','loadDetails','loadChapters','rebuildShown','promptNewList'],
 'ui/Ui':['applyTheme','schemeColors','presetAccent','toggle','showBottomSheet','stylePopupActions'],
 'ui/CatalogScreen':['applySelection']
}.items():
 rel='app/src/main/java/com/kage/reader/'+name+'.java';before=base[rel].decode();after=(root/rel).read_text()
 for n in names:check(method(before,n)==method(after,n),'Working behavior unchanged: '+name+'.'+n)
read=lambda n:(root/(ui+n+'.java')).read_text()
for n in ['SavedSearchScreen','SettingsSearchScreen']:
 s=read(n)
 check('input.setBackground(null)' in s,'Flat direct input: '+n)
 check('Ui.searchField(activity)' not in s,'No rounded input: '+n)
 check('bar.addView(input, new LinearLayout.LayoutParams(0, Ui.dp(activity, 48), 1))' in s,'Source-matching input height: '+n)
 check('Clear search' in s and 'input.setText("")' in s,'Clear action preserved: '+n)
 check('Ui.dp(activity, 1)' in s and 'Ui.DIVIDER' in s,'Header divider: '+n)
u=read('Ui')
check('"Details"' not in method(u,'errorState'),'No Details error button')
check('"Details"' not in method(u,'emptyState'),'No Details empty button')
check('stateAction(c, "Retry", false' in method(u,'errorState'),'Retry is unboxed below chibi')
s=method(u,'stateAction')
check('ACCENT' in s and 'Gravity.START' in s,'Accent and left alignment')
check('RippleDrawable' in s and 'null, null' in s and 'Ui.button' not in s,'No permanent state-action fill')
check('postDelayed(dismiss, 2400)' in method(u,'verificationFailed'),'Brief 2.4-second failure popup')
check('setOnDismissListener' in method(u,'verificationFailed'),'Dismiss callback cleanup')
for n in ['CatalogScreen','SourceSearchScreen','DetailsScreen']:
 s=read(n)
 check('Ui.stateAction(activity, "Verify", true' in s,'Left-aligned accent Verify: '+n)
 check('Ui.verificationFailed(activity)' in s,'Failed-check completion feedback: '+n)
 check('isCancelled()' in s,'Cancelled checks remain guarded: '+n)
for n in ['MigrateScreen','RepositoriesScreen','SettingsSearchScreen']:
 s=read(n)
 check('stateHolder.addView(Ui.emptyChibi' in s and ', Ui.center())' in s,'Full-body centered chibi: '+n)
 check('new FrameLayout.LayoutParams(-1, -1)' in s,'Full-height state overlay: '+n)
check('CircularSelectionDrawable.apply(laterBox)' in read('DetailsScreen'),'Read later circular checkbox')
check('CircularSelectionDrawable.apply(box)' in read('DetailsScreen'),'List circular checkbox')
reader=(root/'app/src/main/java/com/kage/reader/ReaderActivity.java').read_text()
check('sheet.setPadding(Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8), 0)' in reader,'Reader decorative bottom gap removed')
check('bottom + b' in method(u,'showBottomSheet'),'System-navigation-safe padding retained')
print(json.dumps({'checks':count,'failures':0,'baseline_files_unchanged':unchanged,'scope':'Source structure/preservation only; no Android visual or interaction claims'},indent=2))
