#!/usr/bin/env python3
"""Run in the delivery folder with --baseline SOURCE_ZIP --project EXTRACTED_YOMI.
Reads only supplied user project/archive. Checks protected code and existing callbacks.
"""
import argparse, hashlib, json, re, zipfile
from pathlib import Path
parser = argparse.ArgumentParser()
parser.add_argument('--baseline', required=True)
parser.add_argument('--project', required=True)
args = parser.parse_args()
project = Path(args.project)
checks = 0

def check(ok, message):
    global checks
    checks += 1
    if not ok:
        raise AssertionError(message)

def method(source, name):
    # Balanced method body; sufficient for these hand-written, brace-balanced Java sources.
    match = re.search(r'(?:public|private|protected)\s+(?:static\s+)?[\w<>\[\], ?]+\s+' + re.escape(name) + r'\s*\([^)]*\)\s*\{', source)
    if not match:
        raise AssertionError('method missing: ' + name)
    start = match.start(); pos = match.end(); depth = 1
    while depth:
        if source[pos] == '{': depth += 1
        elif source[pos] == '}': depth -= 1
        pos += 1
    return source[start:pos]

with zipfile.ZipFile(args.baseline) as archive:
    check(archive.testzip() is None, 'baseline CRC failure')
    candidates = [name for name in archive.namelist() if name.endswith('/app/build.gradle')]
    check(len(candidates) == 1, 'ambiguous baseline project root')
    root = candidates[0][:-len('app/build.gradle')]
    baseline = {name[len(root):]: archive.read(name) for name in archive.namelist()
                if name.startswith(root) and not name.endswith('/')}

protected = ('database/', 'source-engine/', 'yomi-engine/', 'yomi-parsers/', 'yomi-parser-processor/',
             'app/src/main/java/com/kage/reader/core/', 'app/src/main/assets/', 'app/src/main/res/', 'gradle/')
protected_files = []
for rel, data in baseline.items():
    if rel.startswith(protected) or rel in ['app/src/main/AndroidManifest.xml', 'app/src/main/java/com/kage/reader/KageApp.java',
            'app/src/main/java/com/kage/reader/VerificationActivity.java', 'build.gradle', 'settings.gradle', 'gradle.properties']:
        check((project / rel).is_file(), 'protected file removed: ' + rel)
        check((project / rel).read_bytes() == data, 'protected file changed: ' + rel)
        protected_files.append(rel)
for rel, names in {
    'app/src/main/java/com/kage/reader/MainActivity.java': ['createTab','showTab','push','pop','onBackPressed','openReader','finishOnboarding'],
    'app/src/main/java/com/kage/reader/ReaderActivity.java': ['saveProgress','addBookmark','adjacentIndex','goChapter','step','showPage','onPause','onDestroy'],
    'app/src/main/java/com/kage/reader/ui/DetailsScreen.java': ['toggleFavourite','startIndex','readOrContinue','openChapter','loadLocalState','loadRemote','loadDetails','loadChapters'],
    'app/src/main/java/com/kage/reader/ui/SearchScreen.java': ['cancelAll','onDestroy'],
    'app/src/main/java/com/kage/reader/ui/BrowseScreen.java': ['matches','addChip','openRandom','loadLogo'],
}.items():
    before = baseline[rel].decode('utf-8'); after = (project / rel).read_text()
    for name in names:
        check(method(before,name) == method(after,name), 'existing method body changed: ' + name)
ui_path = 'app/src/main/java/com/kage/reader/ui/Ui.java'
before = baseline[ui_path].decode(); after = (project/ui_path).read_text()
check(before[before.index('    public static void applyTheme'):before.index('    private Ui()')] ==
      after[after.index('    public static void applyTheme'):after.index('    private Ui()')], 'theme palettes/selection changed')
check('"Library", "Updates", "History", "Browser", "More"' in (project/'app/src/main/java/com/kage/reader/MainActivity.java').read_text(), 'navigation labels')
print(json.dumps({'status':'PASS', 'assertions':checks, 'byte_identical_protected_files':len(protected_files),
                  'meaning':'Source preservation, not runtime/device verification'}, indent=2))
