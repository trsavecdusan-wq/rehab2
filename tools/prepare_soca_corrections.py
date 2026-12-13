"""Reviewed, explicitly authorised reference crops. Never modifies the source pack.

Each rectangle and source hash is an explicit review decision, not an automatic
crop heuristic. Output remains inactive and needs visual acceptance before use.
"""
import argparse
import csv
import hashlib
import io
import json
import os
from pathlib import Path
import re
import shutil
import tempfile

from PIL import Image


def sha(data):
    return hashlib.sha256(data).hexdigest()


def source_file(root, relative):
    if not re.fullmatch(r"(?:Icons|Reference)/[A-Za-z0-9_-]+\.png", relative):
        raise ValueError("Invalid source path")
    path = root / relative
    if path.is_symlink() or not path.resolve().is_relative_to(root):
        raise ValueError("Source link or escaped source")
    if not 0 < path.stat().st_size <= 16 * 1024 * 1024:
        raise ValueError("Source size limit")
    return path.read_bytes()


def prepare(root, decisions, destination):
    root = Path(root).resolve()
    destination = Path(destination).resolve()
    if destination.is_relative_to(root) or root.is_relative_to(destination):
        raise ValueError("Output must be separate from original pack")
    if decisions.get('schema') != 1 or decisions.get('authorization') != 'TARGETED_PROGRAMMATIC_CROPS':
        raise ValueError("Explicit crop review required")
    entries = decisions.get('items', [])
    if not 1 <= len(entries) <= 413:
        raise ValueError("Invalid correction count")
    with (root / 'catalog.csv').open(encoding='utf-8-sig', newline='') as stream:
        catalogue = list(csv.DictReader(stream))
    by_id = {row['id']: row for row in catalogue}
    if len(by_id) != len(catalogue):
        raise ValueError("Duplicate catalogue ID")
    payload, receipt, seen = {}, [], set()
    total_read = 0
    for entry in entries:
        item_id = entry['id']
        if not re.fullmatch(r'soca_[a-z0-9_]+', item_id) or item_id in seen:
            raise ValueError("Invalid or repeated correction ID")
        seen.add(item_id)
        row = by_id[item_id]
        original = source_file(root, row['path'])
        reference = source_file(root, row['reference'])
        total_read += len(original) + len(reference)
        if total_read > 128 * 1024 * 1024:
            raise ValueError("Source batch size limit")
        if sha(original) != entry['original_sha256'] or sha(reference) != entry['reference_sha256']:
            raise ValueError("Reviewed source changed")
        bounds = entry['bounds']
        if len(bounds) != 4 or any(type(v) is not int for v in bounds):
            raise ValueError("Invalid crop rectangle")
        with Image.open(io.BytesIO(reference)) as image:
            if image.format != 'PNG' or not 1 <= image.width <= 4096 or not 1 <= image.height <= 4096:
                raise ValueError("Invalid reference image")
            x1, y1, x2, y2 = bounds
            if not (0 <= x1 < x2 <= image.width and 0 <= y1 < y2 <= image.height):
                raise ValueError("Crop outside reference")
            # White presentation background; no removed object pixels or invented detail.
            rgba = image.convert('RGBA').crop(tuple(bounds))
            crop = Image.new('RGBA', rgba.size, 'white')
            crop.alpha_composite(rgba)
            crop = crop.convert('RGB')
            factor = min(296 / crop.width, 296 / crop.height)
            crop = crop.resize((max(1, round(crop.width * factor)), max(1, round(crop.height * factor))), Image.Resampling.LANCZOS)
            canvas = Image.new('RGB', (320, 320), 'white')
            canvas.paste(crop, ((320-crop.width)//2, (320-crop.height)//2))
            data = io.BytesIO()
            canvas.save(data, format='PNG')  # No EXIF or copied textual metadata.
        relative = 'Icons/' + item_id + '.png'
        payload[relative] = data.getvalue()
        receipt.append(dict(id=item_id, original_sha256=sha(original),
                            reference_sha256=sha(reference), bounds=bounds,
                            corrected_sha256=sha(payload[relative]),
                            path=relative, visual_acceptance='PENDING', activation='PREVIEW_ONLY'))
    metadata = dict(schema=1, operation='reference-crop-fit-320-v2', items=receipt)
    payload['corrections.json'] = (json.dumps(metadata, ensure_ascii=False, indent=2)+'\n').encode('utf-8')
    if destination.exists():
        actual = {p.relative_to(destination).as_posix(): p for p in destination.rglob('*') if p.is_file()}
        if set(actual) != set(payload) or any(p.is_symlink() or p.read_bytes() != payload[name] for name,p in actual.items()):
            raise ValueError("Existing corrected pack differs; no overwrite")
        return metadata
    destination.parent.mkdir(parents=True, exist_ok=True)
    stage = Path(tempfile.mkdtemp(prefix='.soca-correction-', dir=destination.parent))
    try:
        for name, data in payload.items():
            path = stage/name
            path.parent.mkdir(parents=True, exist_ok=True)
            with path.open('xb') as stream:
                stream.write(data)
                stream.flush()
                os.fsync(stream.fileno())
        stage.rename(destination)
    finally:
        if stage.exists():
            shutil.rmtree(stage)  # Only this newly created staging tree.
    return metadata


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--source', type=Path, required=True)
    parser.add_argument('--decisions', type=Path, required=True)
    parser.add_argument('--destination', type=Path, required=True)
    args = parser.parse_args()
    result = prepare(args.source, json.loads(args.decisions.read_text(encoding='utf-8-sig')), args.destination)
    print(f"Prepared {len(result['items'])} separate corrected copies; visual acceptance pending; no activation")
