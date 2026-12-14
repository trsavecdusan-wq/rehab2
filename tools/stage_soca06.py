"""Verify every supplied 0.6 part against its combined preview; stage original PNG bytes.

No device writes, active bindings, image edits, uploads or supplied-code execution.
Uses the existing bounded intake and atomic local publication implementation.
"""
import argparse
import collections
import csv
import io
import json
from pathlib import Path
import re
from PIL import Image
from stage_soca import read_parts, publish, safe_path, sha


def json_bytes(value):
    return (json.dumps(value, ensure_ascii=False, indent=2)+'\n').encode('utf-8')


def inspect_image(data):
    with Image.open(io.BytesIO(data)) as image:
        if image.format != 'PNG' or not (1 <= image.width <= 2048 and 1 <= image.height <= 2048):
            raise ValueError('PNG bounds/format')
        image.verify()
    with Image.open(io.BytesIO(data)) as image:
        image.load()
        alpha = image.convert('RGBA').getchannel('A')
        histogram = alpha.histogram(); w, h = image.size
        box = alpha.point(lambda a: 255 if a > 32 else 0).getbbox()
        corners = sum(alpha.getpixel(p) > 32 for p in [(0,0),(w-1,0),(0,h-1),(w-1,h-1)])
        border=list(alpha.crop((0,0,w,1)).getdata())+list(alpha.crop((0,h-1,w,h)).getdata())
        if h>2: border+=list(alpha.crop((0,1,1,h-1)).getdata())+list(alpha.crop((w-1,1,w,h-1)).getdata())
        edges = sum(a > 32 for a in border)
        flags=[]
        if histogram[0] == 0: flags.append('NO_FULL_TRANSPARENCY')
        if box is None: flags.append('EMPTY_IMAGE')
        if edges: flags.append('VISIBLE_AT_EDGE_REVIEW')
        if corners: flags.append('VISIBLE_CORNERS_REVIEW')
        return dict(width=w,height=h,transparent_pixels=histogram[0],edge_pixels=edges,
                    visible_corners=corners,flags=flags)


def assemble(parts, preview):
    if not parts or len(set(p.resolve() for p in parts)) != len(parts):
        raise ValueError('Missing/repeated source parts')
    payload, source = read_parts([preview], total_limit=256*1024*1024)
    manifest=json.loads(payload['manifest.json']); rows=manifest['items']
    if manifest.get('status')!='PREVIEW_ONLY' or not 1<=len(rows)<=1000:
        raise ValueError('Preview schema/status')
    by_id={r['id']:r for r in rows}
    if len(by_id)!=len(rows): raise ValueError('Repeated semantic ID')
    catalog=list(csv.DictReader(io.StringIO(payload['catalog.csv'].decode('utf-8-sig'),newline='')))
    if len(catalog)!=len(rows) or len({r['id'] for r in catalog})!=len(rows):
        raise ValueError('Catalog IDs')
    for row in catalog:
        if row != {k:str(v) for k,v in by_id[row['id']].items()}:
            raise ValueError('Catalog and manifest disagree')
    merged={}; part_ids=set(); metadata={}; sources=[]
    for number,part in enumerate(parts,1):
        content, info=read_parts([part]); sources+=info
        m=json.loads(content['manifest.json']); items=m.get('items',m.get('icons',[]))
        if m.get('status')!='PREVIEW_ONLY' or not items: raise ValueError('Part schema/status')
        for item in items:
            if item['id'] in part_ids or item['id'] not in by_id: raise ValueError('Part semantic ID conflict')
            part_ids.add(item['id'])
        for name,data in content.items():
            if name.endswith('.png'):
                if name in merged and merged[name]!=sha(data): raise ValueError('Conflicting part image')
                if name not in payload or sha(payload[name])!=sha(data): raise ValueError('Part/preview image mismatch')
                merged[name]=sha(data)
            else: metadata[f'SOURCE_METADATA/part-{number:02d}/{name}']=data
    result=dict(metadata); expected={'manifest.json','catalog.csv','VALIDATION.json','CODEX_IMPORT_SL.txt'}
    indexed=[]; analysis={}; conflicts=[]
    shared={r['shared_image_id'] for r in rows}
    if part_ids!=shared: raise ValueError('Parts do not cover exactly the shared image IDs')
    for row in rows:
        ident=row['id']; image_id=row['shared_image_id']
        if not re.fullmatch(r'soca_[a-z0-9_]+',ident) or image_id not in by_id:
            raise ValueError('Semantic/shared ID invalid')
        if by_id[image_id]['shared_image_id']!=image_id: raise ValueError('Chained shared image ID')
        if not all(isinstance(row.get(k),str) and row[k].strip() for k in ('sl','uk','speech_sl','speech_uk')):
            raise ValueError('Missing SL/UK text')
        if row.get('activation')!='PREVIEW_ONLY' or row.get('target_concept_id'):
            raise ValueError('Unexpected active binding')
        new=dict(row)
        # Source metadata is retained separately; historical Icons/ paths do not exist in 0.6.
        new.pop('path',None);new.pop('sha256',None)
        for style in ('illustrated','realistic'):
            path=safe_path(row[style+'_path']); target=f'{style.upper()}/{image_id}.png'
            if path!=target or sha(payload[path])!=row[style+'_sha256']:
                raise ValueError('Style path/hash mismatch')
            expected.add(path);result[path]=payload[path]
            if path not in analysis: analysis[path]=dict(id=image_id,style=style,**inspect_image(payload[path]))
        ref=safe_path(row['reference'])
        if ref!=f'Reference/{ident}.png': raise ValueError('Reference ID mismatch')
        expected.add(ref);new['reference']=f'REFERENCES/{ident}.png'
        result[new['reference']]=payload[ref];new['reference_sha256']=sha(payload[ref])
        inspect_image(payload[ref])
        duplicate=row.get('duplicate_of','')
        if duplicate and (duplicate not in by_id or duplicate==ident): raise ValueError('Duplicate ID invalid')
        if bool(duplicate)!=(image_id!=ident) or (duplicate and duplicate!=image_id):
            conflicts.append(dict(id=ident,duplicate_of=duplicate,shared_image_id=image_id,status='SEMANTIC_REVIEW_REQUIRED'))
        indexed.append(new)
    if expected!=set(payload): raise ValueError('Unindexed preview entry')
    for name in ('manifest.json','catalog.csv','VALIDATION.json','CODEX_IMPORT_SL.txt'):
        result['SOURCE_METADATA/preview/'+name]=payload[name]
    flagged=[dict(path=k,**v) for k,v in analysis.items() if v['flags']]
    report=dict(status='PREVIEW_ONLY',source_parts=len(parts),source_archives=len(parts)+1,
                source_rows=len(rows),unique_image_pairs=len(shared),new_png_count=len(analysis),
                references=len(rows),shared_rows=len(rows)-len(shared),duplicate_markers=sum(bool(r.get('duplicate_of')) for r in rows),
                part_pngs_verified=len(merged),flagged_images=len(flagged),flags=flagged,
                semantic_alias_conflicts=conflicts,visual_semantic_review='PENDING',translation_review='PENDING',
                activated_images=0,device_installations=0,public_distribution_authorized=False,
                source_receipts=sources+source,image_analysis=analysis)
    result['validation.json']=json_bytes(report)
    result['mapping.json']=json_bytes(dict(schema=1,activation='PREVIEW_ONLY',items=[dict(
        source_id=r['id'],shared_image_id=r['shared_image_id'],target_concept_id=None,
        proposed_path=r['target_path'],status='REVIEW_REQUIRED') for r in indexed]))
    output=io.StringIO(newline='');writer=csv.DictWriter(output,fieldnames=list(indexed[0]))
    writer.writeheader();writer.writerows(indexed);result['catalog.csv']=output.getvalue().encode('utf-8-sig')
    result['manifest.json']=json_bytes(dict(schema=2,id='URI_SOCA_06',version='0.6',status='PREVIEW_ONLY',
        public_distribution_authorized=False,activation_requires_review=True,items=indexed,
        files={k:sha(v) for k,v in sorted(result.items())}))
    return result,report


def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--source',required=True,type=Path)
    parser.add_argument('--destination',required=True,type=Path)
    args=parser.parse_args()
    parts=sorted(p for p in args.source.glob('URI_SOCA_06*.zip') if 'SKUPNI_PREVIEW' not in p.name)
    if len(parts)!=33: parser.error('Expected all 33 parts; no partial publication')
    payload, report=assemble(parts,args.source/'URI_SOCA_06_SKUPNI_PREVIEW.zip')
    operation=publish(payload,args.destination)
    print(json.dumps({k:v for k,v in report.items() if k not in ('flags','source_receipts','image_analysis')},ensure_ascii=False))
    print(operation,str(args.destination))


if __name__=='__main__':main()
