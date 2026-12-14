"""Adapt a verified local Soča source to the bounded native collection importer.

No patient bindings or activation. Originals are copied byte-for-byte; only
explicitly reviewed corrected copies are included alongside them. No public upload.
"""
import argparse
import io
import json
import os
from pathlib import Path
import re
import shutil
import tempfile
import zipfile

from PIL import Image
from stage_soca import sha, safe_path, verify, FILE_LIMIT, TOTAL_LIMIT, ENTRY_LIMIT


def no_links(path):
    if any(p.is_symlink() or os.path.isjunction(p) for p in (path, *path.parents)):
        raise ValueError('Linked collection path')


def read_source(root):
    root = Path(root).absolute(); no_links(root)
    index=root/'manifest.json';no_links(index)
    if not 0<index.stat().st_size<=2*1024*1024:raise ValueError('Manifest limit')
    manifest=json.loads(index.read_bytes())
    modern=manifest.get('schema')==2
    payload = {}; total = 0
    for path in root.rglob('*'):
        no_links(path)
        if not path.is_file():
            continue
        name = safe_path(path.relative_to(root).as_posix())
        size = path.stat().st_size
        total += size
        if len(payload) >= ENTRY_LIMIT or not 0 < size <= FILE_LIMIT or total > (256*1024*1024 if modern else TOTAL_LIMIT):
            raise ValueError('Source collection limit')
        data = path.read_bytes()
        if len(data) != size:
            raise ValueError('Source changed')
        payload[name] = data
    if modern:
        if manifest.get('id')!='URI_SOCA_06' or manifest.get('status')!='PREVIEW_ONLY':raise ValueError('Modern preview required')
        expected=manifest['files']
        if set(expected)!=set(payload)-{'manifest.json'} or any(sha(payload[n])!=h for n,h in expected.items()):raise ValueError('Modern source hash/index')
    else:verify(payload)  # Existing intake contract, including catalogue/manifest/mapping consistency.
    return payload


def adapt(source, correction_root=None, acceptance=None):
    if json.loads(source['manifest.json']).get('schema')==2:
        if correction_root or acceptance:raise ValueError('No generated/cropped replacements in modern intake')
        return adapt_styles(source)
    originals = json.loads(source['manifest.json'])['icons']
    if not 1 <= len(originals) <= 413:
        raise ValueError('Collection symbol limit')
    accepted = {}
    if acceptance is not None:
        if acceptance.get('authorization') != 'USER_EXPLICIT_TARGETED_PROGRAMMATIC_CROPS':
            raise ValueError('Explicit correction acceptance required')
        if not correction_root or len(acceptance['items']) > 413:
            raise ValueError('Correction source required')
        correction_root = Path(correction_root).absolute(); no_links(correction_root)
        for item in acceptance['items']:
            if item['id'] in accepted or item.get('visual_acceptance') != 'CORRECTED_OUTLINE_REVIEWED':
                raise ValueError('Unreviewed or duplicate correction')
            accepted[item['id']] = item
    payload, rows = {}, []
    for original in originals:
        item_id = original['id']
        if not re.fullmatch(r'soca_[a-z0-9_]+', item_id):
            raise ValueError('Invalid native source ID')
        path = f'Original/{item_id}.png'
        payload[path] = source[original['path']]
        row = dict(id=item_id, original_path=path, original_sha256=sha(payload[path]),
                   source_reference_sha256=sha(source[original['reference']]),
                   labels={lang:original[lang] for lang in ('sl','uk')},
                   speech={lang:original['speech_'+lang] for lang in ('sl','uk')},
                   proposed_concept_key=original['concept_key'], proposed_path=original['target_path'],
                   alternate_of=original.get('duplicate_of',''), target_concept_id=None,
                   activation='PREVIEW_ONLY', semantic_acceptance='PENDING')
        if item_id in accepted:
            decision = accepted.pop(item_id)
            if decision['original_sha256'] != row['original_sha256'] or decision['reference_sha256'] != row['source_reference_sha256']:
                raise ValueError('Correction belongs to different source')
            relative = f'Icons/{item_id}.png'
            if decision['path'] != relative:
                raise ValueError('Invalid correction path')
            file = correction_root/relative; no_links(file)
            if not 0 < file.stat().st_size <= FILE_LIMIT:
                raise ValueError('Correction size limit')
            data = file.read_bytes()
            if sha(data) != decision['corrected_sha256']:
                raise ValueError('Reviewed correction changed')
            with Image.open(io.BytesIO(data)) as image:
                if image.format != 'PNG' or image.size != (320,320):
                    raise ValueError('Invalid corrected image')
                image.verify()
            corrected = f'Corrected/{item_id}.png'; payload[corrected] = data
            row.update(corrected_path=corrected, corrected_sha256=sha(data),
                       correction_bounds=decision['bounds'], image_acceptance='CORRECTED_OUTLINE_REVIEWED')
        rows.append(row)
    if accepted:
        raise ValueError('Correction ID missing from original collection')
    catalog = dict(schema=1, collection='URI_SOCA', activation='PREVIEW_ONLY',
                   source_manifest_sha256=sha(source['manifest.json']), symbols=rows)
    payload['catalog.json'] = (json.dumps(catalog,ensure_ascii=False,indent=2)+'\n').encode('utf-8')
    if len(payload)>827 or sum(map(len,payload.values()))>TOTAL_LIMIT or any(not 0<len(v)<=FILE_LIMIT for v in payload.values()):
        raise ValueError('Native collection limit')
    hashes = {name:sha(data) for name,data in sorted(payload.items())}
    # Self-contained ZIP: inner allowlist excludes itself, so no recursive hash.
    payload['manifest.json']=(json.dumps(dict(schema=1,files=hashes),indent=2)+'\n').encode('utf-8')
    hashes = {name:sha(data) for name,data in sorted(payload.items())}
    identity = sha(''.join(f'{name}\t{digest}\n' for name,digest in hashes.items()).encode('utf-8'))
    return payload, dict(schema=1,id=identity,files=hashes,activation='PREVIEW_ONLY')


def adapt_styles(source):
    """Versioned adapter for the SAME native immutable store; no patient bindings."""
    from stage_soca06 import inspect_image
    original=json.loads(source['manifest.json']); items=original['items']
    if original.get('id')!='URI_SOCA_06' or original.get('status')!='PREVIEW_ONLY' or not 1<=len(items)<=413:
        raise ValueError('Modern source schema/count')
    by_id={r['id']:r for r in items}
    if len(by_id)!=len(items):raise ValueError('Repeated semantic ID')
    payload={};rows=[]
    for r in items:
        ident=r['id'];shared=r['shared_image_id']
        if not re.fullmatch(r'soca_[a-z0-9_]+',ident) or shared not in by_id or by_id[shared]['shared_image_id']!=shared:
            raise ValueError('Shared ID invalid')
        if r.get('activation')!='PREVIEW_ONLY' or r.get('target_concept_id'):raise ValueError('Active source binding')
        row=dict(id=ident,shared_image_id=shared,labels={lang:r[lang] for lang in ('sl','uk')},
            speech={lang:r['speech_'+lang] for lang in ('sl','uk')},proposed_path=r['target_path'],
            alternate_of=r.get('duplicate_of',''),target_concept_id=None,activation='PREVIEW_ONLY',semantic_acceptance='PENDING')
        if any(not isinstance(v,str) or not v.strip() or len(v)>500 for field in ('labels','speech') for v in row[field].values()):
            raise ValueError('SL/UK text invalid')
        for field,folder,image_id in [('illustrated','ILLUSTRATED',shared),('realistic','REALISTIC',shared),('reference','REFERENCES',ident)]:
            name=f'{folder}/{image_id}.png';actual=r['reference' if field=='reference' else field+'_path']
            if actual!=name or sha(source[name])!=r[field+'_sha256']:raise ValueError('Modern image index/hash')
            if name not in payload:inspect_image(source[name]);payload[name]=source[name]
            row[field+'_path']=name;row[field+'_sha256']=sha(payload[name])
        rows.append(row)
    payload['catalog.json']=(json.dumps(dict(schema=2,collection='URI_SOCA_06',activation='PREVIEW_ONLY',
        source_manifest_sha256=sha(source['manifest.json']),symbols=rows),ensure_ascii=False,indent=2)+'\n').encode('utf-8')
    if len(payload)>1240 or sum(map(len,payload.values()))>256*1024*1024 or any(not 0<len(v)<=FILE_LIMIT for v in payload.values()):
        raise ValueError('Modern native collection limit')
    payload['manifest.json']=(json.dumps(dict(schema=2,files={n:sha(b) for n,b in sorted(payload.items())}),indent=2)+'\n').encode('utf-8')
    hashes={n:sha(b) for n,b in sorted(payload.items())}
    identity=sha(''.join(f'{name}\t{digest}\n' for name,digest in hashes.items()).encode('utf-8'))
    return payload,dict(schema=2,id=identity,files=hashes,activation='PREVIEW_ONLY')


def build(source_root, destination, correction_root=None, acceptance=None):
    source_root = Path(source_root).absolute(); destination = Path(destination).absolute()
    no_links(destination)
    for protected in (source_root, Path(correction_root).absolute() if correction_root else source_root):
        if destination.is_relative_to(protected) or protected.is_relative_to(destination):
            raise ValueError('Output must be separate from original and corrected collection')
    source = read_source(source_root)
    payload, manifest = adapt(source,correction_root,acceptance)
    buffer = io.BytesIO()
    with zipfile.ZipFile(buffer,'w',compression=zipfile.ZIP_DEFLATED) as archive:
        for name,data in sorted(payload.items()):
            info=zipfile.ZipInfo(name,(2026,1,1,0,0,0));info.compress_type=zipfile.ZIP_DEFLATED
            info.external_attr=0o100600<<16;archive.writestr(info,data)
    outputs = {'collection.zip':buffer.getvalue(),
               'collection.json':(json.dumps(manifest,indent=2)+'\n').encode('utf-8')}
    if destination.exists():
        actual={p.relative_to(destination).as_posix():p for p in destination.rglob('*') if p.is_file()}
        for p in actual.values():no_links(p)
        if set(actual)!=set(outputs) or any(p.read_bytes()!=outputs[n] for n,p in actual.items()):
            raise ValueError('Existing transport differs; no overwrite')
        return manifest
    destination.parent.mkdir(parents=True,exist_ok=True)
    pending=Path(tempfile.mkdtemp(prefix='.soca-transport-',dir=destination.parent))
    try:
        for name,data in outputs.items():
            with (pending/name).open('xb') as f:f.write(data);f.flush();os.fsync(f.fileno())
        pending.rename(destination)
    finally:
        if pending.exists():shutil.rmtree(pending)  # Only this newly created staging directory.
    return manifest


if __name__=='__main__':
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--source',type=Path,required=True)
    parser.add_argument('--destination',type=Path,required=True)
    parser.add_argument('--corrections',type=Path)
    parser.add_argument('--acceptance',type=Path)
    args=parser.parse_args()
    if bool(args.corrections)!=bool(args.acceptance):parser.error('Corrections and acceptance must be supplied together')
    review=json.loads(args.acceptance.read_text(encoding='utf-8-sig')) if args.acceptance else None
    result=build(args.source,args.destination,args.corrections,review)
    print(json.dumps(dict(id=result['id'],files=len(result['files']),activation='NOT_ACTIVATED')))
