"""Merge/verify supplied Soča parts locally. No Android import or activation.

Original bytes are retained. The receipt is external to the unmodified package.
Requires Pillow for bounded PNG decoding. Never executes supplied instructions.
"""
import argparse
import collections
import csv
import hashlib
import io
import json
import os
from pathlib import Path, PurePosixPath
import re
import shutil
import stat
import tempfile
import zipfile

FILE_LIMIT = 16 * 1024 * 1024
TOTAL_LIMIT = 128 * 1024 * 1024
ENTRY_LIMIT = 2000


def sha(data):
    return hashlib.sha256(data).hexdigest()


def safe_path(name):
    # Deliberately narrow portable names; rejects Windows ADS/devices as well.
    if not re.fullmatch(r"[A-Za-z0-9_./-]{1,180}", name):
        raise ValueError(f"Unsafe path: {name!r}")
    parts = name.split("/")
    reserved = re.compile(r"^(CON|PRN|AUX|NUL|COM[1-9]|LPT[1-9])$", re.I)
    if any(p in ("", ".", "..") or p.endswith(".") or reserved.match(p.split('.')[0]) for p in parts):
        raise ValueError(f"Unsafe path: {name!r}")
    if PurePosixPath(name).suffix.lower() not in (".png", ".jpg", ".json", ".csv", ".md", ".txt"):
        raise ValueError(f"Unexpected file type: {name}")
    return name


def read_parts(parts, total_limit=TOTAL_LIMIT):
    payload, folded, sources = {}, set(), []
    total = entries = 0
    for path in parts:
        with path.open('rb') as stream:
            source_hash = hashlib.file_digest(stream, 'sha256').hexdigest()
        with zipfile.ZipFile(path) as archive:
            count = 0
            for entry in archive.infolist():
                entries += 1
                if entries > ENTRY_LIMIT:
                    raise ValueError("Too many entries")
                if entry.is_dir():
                    # Supplied parts have no directory entries; refuse unneeded ones.
                    raise ValueError("Unexpected directory entry")
                kind = stat.S_IFMT(entry.external_attr >> 16)
                if kind not in (0, stat.S_IFREG) or entry.flag_bits & 1:
                    raise ValueError("Links, special and encrypted entries are not accepted")
                name = safe_path(entry.filename)
                if name.casefold() in folded:
                    raise ValueError(f"Repeated/case-colliding path: {name}")
                if not 0 < entry.file_size <= FILE_LIMIT:
                    raise ValueError(f"Invalid expanded file size: {name}")
                total += entry.file_size
                if total > total_limit:
                    raise ValueError("Expanded package too large")
                with archive.open(entry) as stream:
                    data = stream.read(FILE_LIMIT + 1)
                if len(data) != entry.file_size or len(data) > FILE_LIMIT:
                    raise ValueError("Expanded length mismatch")
                payload[name] = data
                folded.add(name.casefold())
                count += 1
            sources.append(dict(name=path.name, sha256=source_hash, files=count))
    return payload, sources


def verify(payload):
    from PIL import Image
    manifest = json.loads(payload['manifest.json'])
    mapping = json.loads(payload['mapping.json'])
    if manifest['id'] != 'URI_SOCA' or manifest['status'] != 'PREVIEW_ONLY':
        raise ValueError("Expected URI_SOCA preview candidate")
    if manifest.get('public_distribution_authorized') is not False or manifest.get('activation_requires_review') is not True:
        raise ValueError("Review/distribution declarations changed")
    icons = manifest['icons']
    by_id = {item['id']: item for item in icons}
    if len(by_id) != len(icons) or len(icons) != manifest['source_nonempty']:
        raise ValueError("Duplicate IDs or wrong source count")
    catalog = list(csv.DictReader(io.StringIO(payload['catalog.csv'].decode('utf-8-sig'), newline='')))
    if len(catalog) != len(icons) or len({row['id'] for row in catalog}) != len(icons):
        raise ValueError("Catalog count/ID mismatch")
    for row in catalog:
        if row != {key: str(value) for key, value in by_id[row['id']].items()}:
            raise ValueError(f"Catalog/manifest mismatch: {row['id']}")
    expected = {'manifest.json', 'mapping.json', 'catalog.csv', 'VALIDATION.json', 'CODEX_IMPORT_SL.md'}
    sizes = collections.Counter()
    for item in icons:
        for field in ('sl', 'uk', 'speech_sl', 'speech_uk'):
            if not item.get(field, '').strip():
                raise ValueError(f"Missing {field}: {item['id']}")
        if item['activation'] != 'PREVIEW_ONLY' or item.get('target_concept_id'):
            raise ValueError("Unreviewed target/activation")
        for key, directory in [('path', 'Icons'), ('reference', 'Reference')]:
            name = safe_path(item[key])
            if name != f"{directory}/{item['id']}.png" or name in expected:
                raise ValueError(f"Invalid/reused image path: {name}")
            expected.add(name)
            if key == 'path' and sha(payload[name]) != item['sha256']:
                raise ValueError(f"SHA-256 mismatch: {name}")
        duplicate = item.get('duplicate_of')
        if duplicate and (duplicate not in by_id or duplicate == item['id'] or by_id[duplicate].get('duplicate_of')):
            raise ValueError("Invalid alternate-image relation")
    mapped = []
    for group in mapping['groups']:
        for item in group['items']:
            source = by_id[item['source_id']]
            if item.get('target_concept_id') or item['concept_key'] != source['concept_key'] or group['path'] != source['target_path']:
                raise ValueError("Mapping differs from manifest")
            mapped.append(item['source_id'])
    if collections.Counter(mapped) != collections.Counter(by_id.keys()):
        raise ValueError("Missing/repeated mapped ID")
    for name, data in payload.items():
        if name not in expected and not re.fullmatch(r'Review/[A-Za-z0-9_-]+\.(png|jpg)', name):
            raise ValueError(f"Unexpected payload: {name}")
        if name.endswith(('.png', '.jpg')):
            with Image.open(io.BytesIO(data)) as picture:
                expected_format = 'PNG' if name.endswith('.png') else 'JPEG'
                if picture.format != expected_format or not (0 < picture.width * picture.height <= 25_000_000):
                    raise ValueError(f"Invalid/big image: {name}")
                picture.verify()
            with Image.open(io.BytesIO(data)) as picture:
                picture.load()
                sizes[f'{picture.width}x{picture.height}'] += 1
    if expected - payload.keys():
        raise ValueError("Missing required payload")
    alternates = sum(bool(x.get('duplicate_of')) for x in icons)
    if len(icons) - alternates != manifest['concept_candidates']:
        raise ValueError("Concept count differs")
    return dict(package=manifest['id'], version=manifest['version'], symbols=len(icons),
                proposed_concepts=manifest['concept_candidates'], alternate_images=alternates,
                references=len(icons), review_sheets=sum(n.startswith('Review/') for n in payload),
                files=len(payload), bytes=sum(map(len, payload.values())), image_dimensions=dict(sizes),
                technical_status='VERIFIED_LOCAL_STAGING', activation='NOT_ACTIVATED',
                visual_review='NOT_COMPLETED', translation_review='NOT_COMPLETED',
                target_mapping='NOT_CONFIRMED', tablet_install='NOT_PERFORMED',
                public_distribution_authorized=False)


def stage(parts, destination):
    payload, sources = read_parts(parts)
    receipt = verify(payload)
    receipt['operation'] = publish(payload, destination)
    receipt.update(source_parts=sources, file_sha256={name: sha(data) for name, data in sorted(payload.items())})
    return receipt


def publish(payload, destination):
    """Publish an already validated local payload atomically; preserve any existing variant."""
    hashes = {name: sha(data) for name, data in sorted(payload.items())}
    destination = destination.absolute()
    if any(p.is_symlink() or os.path.isjunction(p) for p in (destination, *destination.parents)):
        raise ValueError("Destination must not traverse symlinks/junctions")
    if destination.exists():
        existing = {}
        for path in destination.rglob('*'):
            if path.is_symlink() or os.path.isjunction(path):
                raise ValueError("Existing destination contains a link")
            if path.is_file():
                existing[path.relative_to(destination).as_posix()] = sha(path.read_bytes())
        if existing != hashes:
            raise ValueError("Existing collection differs; no files replaced")
        return 'ALREADY_IDENTICAL'
    else:
        destination.parent.mkdir(parents=True, exist_ok=True)
        temporary = Path(tempfile.mkdtemp(prefix='.URI_SOCA-staging-', dir=destination.parent))
        try:
            for name, data in payload.items():
                target = temporary / name
                target.parent.mkdir(parents=True, exist_ok=True)
                target.write_bytes(data)
            temporary.rename(destination)  # Atomic, same filesystem; no merge/overwrite.
        finally:
            if temporary.exists():
                if temporary.resolve().parent != destination.parent.resolve() or not temporary.name.startswith('.URI_SOCA-staging-'):
                    raise ValueError('Unexpected cleanup destination')
                shutil.rmtree(temporary)  # Only this newly created staging directory.
        return 'CREATED'


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--parts', nargs=5, required=True, type=Path)
    parser.add_argument('--destination', required=True, type=Path)
    parser.add_argument('--receipt', required=True, type=Path)
    args = parser.parse_args()
    # Receipt cannot modify the supplied collection.
    if args.receipt.absolute().is_relative_to(args.destination.absolute()):
        parser.error('Receipt must be outside the collection')
    receipt = stage(args.parts, args.destination)
    args.receipt.parent.mkdir(parents=True, exist_ok=True)
    args.receipt.write_text(json.dumps(receipt, ensure_ascii=False, indent=2) + '\n', encoding='utf-8')
    print(json.dumps({k: v for k, v in receipt.items() if k not in ('file_sha256', 'image_dimensions', 'source_parts')}, ensure_ascii=False))


if __name__ == '__main__':
    main()
