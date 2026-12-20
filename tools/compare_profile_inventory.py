"""Read-only comparison of two independently captured sha256sum inventories.
No source paths, personal file names, hashes, or credential material in output.
This report is deliberately never an authorization to sync or to replace a file.
"""
import argparse
from collections import Counter, defaultdict
import json
from pathlib import Path
import re
import unicodedata


def inventory(lines):
    found = {}
    names = set()
    for number, line in enumerate(lines, 1):
        m = re.fullmatch(r'([a-fA-F0-9]{64}) [ *](?:\./)?(.+)', line)
        if not m:
            raise ValueError(f'Invalid checksum row {number}')
        name = m[2]
        key = unicodedata.normalize("NFC", name).lower()
        if (key in names or ':' in name or len(line.encode("utf-16-le")) > 16384 or number > 250000
                or any(s in ('', '.', '..') for s in name.split('/')) or '\\' in name
                or any(unicodedata.category(s) == 'Cc' for s in name)):
            raise ValueError(f'Ambiguous path at row {number}')
        names.add(key)
        found[name] = m[1].lower()
    if not found:
        raise ValueError('Empty inventory')
    return found


def group(name):
    name = name.lower()
    if name == 'novarehab/data/aac_items.json':
        return 'communication_tree'
    if '/contentpacks/' in name:
        return 'content_packs'
    if name.startswith(('novarehab/icons/custom/', 'novarehab/icons/patient/')):
        return 'custom_and_patient_icons'
    if '/icons/' in name:
        return 'other_icons'
    if '/audio/' in name or name.endswith(('.ogg','.mp3','.wav','.aac','.m4a')):
        return 'audio'
    if name.endswith(('.png','.webp','.jpg','.jpeg','.heic')):
        return 'other_images'
    if '/data/' in name:
        return 'other_data'
    return 'other'


def compare(left, right):
    counts = defaultdict(Counter)
    for name in sorted(left.keys() | right.keys()):
        state = ('only_second' if name not in left else 'only_first' if name not in right
                 else 'identical' if left[name] == right[name] else 'different')
        counts[group(name)][state] += 1
        counts['total'][state] += 1
    return {'sources': [len(left),len(right)], 'groups': dict(counts),
            'approved_for_activation': False, 'profile_bindings_verified': False}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('first', type=Path)
    parser.add_argument('second', type=Path)
    args = parser.parse_args()
    if args.first.samefile(args.second):
        parser.error('Two separate inventories required')
    result = compare(*(inventory(p.read_text(encoding='utf-8-sig').splitlines())
                       for p in (args.first,args.second)))
    print(json.dumps(result, indent=2, sort_keys=True))


if __name__ == '__main__':
    main()
