#!/usr/bin/env python3
"""Apply only this audited repair, refusing to overwrite changed upstream targets."""
import argparse
import hashlib
import json
import shutil
from pathlib import Path


def sha(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def main():
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument('checkout', type=Path)
    ap.add_argument('--check-only', action='store_true')
    args = ap.parse_args()
    source = Path(__file__).resolve().parents[2]
    target = args.checkout.resolve()
    if not target.is_dir() or target == source:
        ap.error('Choose a separate existing checkout directory.')
    manifest = json.loads((source / 'docs/regression-0.6.3/changed-files.json').read_text())
    rows = manifest['patchFiles']
    candidates = {row['file']: row for row in rows}
    for p in (source / 'docs/regression-0.6.3').rglob('*'):
        if p.is_file():
            rel = p.relative_to(source).as_posix()
            candidates[rel] = {'file': rel, 'before': None, 'after': sha(p)}
    conflicts = []
    for rel, row in candidates.items():
        part = Path(rel)
        if part.is_absolute() or '..' in part.parts:
            raise SystemExit('Unsafe manifest path.')
        src, dst = source / part, target / part
        if sha(src) != row['after']:
            conflicts.append(rel + ': handoff checksum mismatch')
        if not dst.resolve().is_relative_to(target):
            conflicts.append(rel + ': target resolves outside checkout')
            continue
        if dst.exists():
            if not dst.is_file() or sha(dst) not in (row['before'], row['after']):
                conflicts.append(rel + ': differs from audited baseline and repaired version')
        elif row['before'] is not None:
            conflicts.append(rel + ': baseline file is missing')
    if conflicts:
        raise SystemExit('No files changed. Resolve upstream differences first:\n' + '\n'.join(conflicts))
    if args.check_only:
        print(f'CHECK PASS: {len(candidates)} repair/evidence files; no files written.')
        return
    for rel in candidates:
        dst = target / rel
        dst.parent.mkdir(parents=True, exist_ok=True)
        shutil.copy2(source / rel, dst)
    print(f'Applied {len(candidates)} repair/evidence files. Review git diff before committing.')


if __name__ == '__main__':
    main()
