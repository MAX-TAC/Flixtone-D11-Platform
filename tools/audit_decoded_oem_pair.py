#!/usr/bin/env python3
"""Compare freshly decoded STOCK/MOD folders offline; never talks to a device.

Run apktool on each APK first. This reports structural differences, not hardware
correctness, bytecode verifier acceptance, or runtime call reachability.
"""
import argparse
import json
from pathlib import Path
import re
import xml.etree.ElementTree as ET

A = '{http://schemas.android.com/apk/res/android}'
METHOD = re.compile(r'^\.method ([^\n]+)\n.*?^\.end method', re.M | re.S)
DEBUG = re.compile(r'^\s*(#|\.line\b|\.source\b|\.local\b|\.end local\b|\.restart local\b|\.prologue\b|\.epilogue\b)')


def classes(folder):
    result = {}
    for path in folder.rglob('*.smali'):
        raw = path.read_text(encoding='utf-8')
        descriptor = re.search(r'^\.class[^\n]*?(L[^\s;]+;)', raw, re.M)
        if descriptor:
            if descriptor[1] in result:
                raise ValueError('Duplicate class: ' + descriptor[1])
            result[descriptor[1]] = '\n'.join(line for line in raw.splitlines() if not DEBUG.match(line))
    if not result:
        raise ValueError('No decoded smali classes in ' + str(folder))
    return result


def public_ids(folder):
    root = ET.parse(folder/'res/values/public.xml').getroot()
    return {(node.get('type'), node.get('name')):node.get('id') for node in root if node.tag == 'public'}


def compare(stock, mod):
    old, new = classes(stock), classes(mod)
    removed = sorted(old.keys()-new.keys())
    changes, unchanged, removed_methods, added_methods = [], 0, [], []
    for owner in sorted(old.keys() & new.keys()):
        ma = {m[1].rsplit(' ', 1)[-1]:m[0] for m in METHOD.finditer(old[owner])}
        mb = {m[1].rsplit(' ', 1)[-1]:m[0] for m in METHOD.finditer(new[owner])}
        unchanged += sum(ma[k] == mb[k] for k in ma.keys() & mb.keys())
        changes += [dict(owner=owner, method=k) for k in sorted(ma.keys() & mb.keys()) if ma[k] != mb[k]]
        removed_methods += [dict(owner=owner, method=k) for k in sorted(ma.keys()-mb.keys())]
        added_methods += [dict(owner=owner, method=k) for k in sorted(mb.keys()-ma.keys())]
    ra, rb = public_ids(stock), public_ids(mod)
    manifests = [ET.parse(p/'AndroidManifest.xml').getroot() for p in (stock, mod)]
    return dict(classes_before=len(old), classes_after=len(new), removed_classes=removed,
        added_classes=sorted(new.keys()-old.keys()), unchanged_retained_methods=unchanged,
        changed_retained_methods=changes, removed_retained_methods=removed_methods,
        added_retained_methods=added_methods, public_ids_identical=ra == rb,
        public_id_counts=[len(ra),len(rb)],
        packages=[m.get('package') for m in manifests],
        shared_uids=[m.get(A+'sharedUserId') for m in manifests],
        persistent=[m.find('application').get(A+'persistent') for m in manifests],
        limitations='Method bodies normalized for debug lines only; fields/resources, external callers and lifecycle need separate review.')


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('stock',type=Path)
    parser.add_argument('mod',type=Path)
    parser.add_argument('--out',type=Path,help='Optional JSON file on the computer; no APK changes')
    args = parser.parse_args()
    result = compare(args.stock,args.mod)
    encoded = json.dumps(result,ensure_ascii=False,indent=2)+'\n'
    if args.out:
        args.out.write_text(encoded,encoding='utf-8')
    else:
        print(encoded,end='')


if __name__ == '__main__':
    main()
