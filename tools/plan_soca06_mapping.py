"""Read-only proposals for every Soča meaning; equal labels never authorize a binding.

Output may contain a private catalogue: keep it in a private/ignored local directory.
It is not the displayed communication tree and must not be presented as one.
"""
import argparse, hashlib, json, unicodedata
from pathlib import Path

def normalized(value):
    return ' '.join(unicodedata.normalize('NFC',str(value or '')).casefold().split())

def plan(source, existing):
    rows=source['items']; items=existing['items']
    if len({r['id'] for r in rows})!=len(rows):raise ValueError('Duplicate source IDs')
    if len({r['id'] for r in items})!=len(items):raise ValueError('Duplicate catalogue IDs')
    result=[]
    for row in rows:
        candidates=[]
        for item in items:
            matches=[]
            for language,field in [('sl','labelSl'),('uk','labelUk')]:
                labels={normalized(item.get(field)),normalized(item.get('labelByLanguage',{}).get(language))}-{''}
                if normalized(row[language]) in labels:matches.append(language)
            if not matches:continue
            candidates.append(dict(id=item['id'],label_matches=matches,
                labels={lang:item.get('labelByLanguage',{}).get(lang) or item.get(field,'') for lang,field in [('sl','labelSl'),('uk','labelUk')]},
                meaning=item.get('meaningId') or item.get('meaning') or '',category=item.get('categoryId'),
                parent=item.get('parentId'),visible_under=item.get('visibleUnderIds',[]),
                protected_choice=bool(item.get('userEdited') or item.get('locked') or item.get('iconSource') in ['PATIENT','CUSTOM']),
                approval='NOT_APPROVED'))
        result.append(dict(source_id=row['id'],shared_image_id=row['shared_image_id'],
            labels={lang:row[lang] for lang in ['sl','uk']},speech={lang:row['speech_'+lang] for lang in ['sl','uk']},
            proposed_route=row.get('target_path',''),candidates=candidates,target_concept_id=None,
            decision='REQUIRES_CONTEXT_AND_IMAGE_REVIEW',activation='PREVIEW_ONLY'))
    return dict(schema=1,scope='STORED_CATALOG_CANDIDATES_NOT_ACTUAL_UI_TREE',
        counts=dict(source_rows=len(rows),with_candidate=sum(bool(r['candidates']) for r in result),
            ambiguous=sum(len(r['candidates'])>1 for r in result),without_candidate=sum(not r['candidates'] for r in result),
            approved_bindings=0,activated_bindings=0),items=result)

if __name__=='__main__':
    p=argparse.ArgumentParser(description=__doc__);p.add_argument('--manifest',type=Path,required=True);p.add_argument('--catalogue',type=Path,required=True);p.add_argument('--output',type=Path,required=True)
    args=p.parse_args();a=args.manifest.read_bytes();b=args.catalogue.read_bytes()
    result=plan(json.loads(a),json.loads(b));result['source_manifest_sha256']=hashlib.sha256(a).hexdigest();result['stored_catalogue_sha256']=hashlib.sha256(b).hexdigest()
    # No overwrite of a reviewed decision file or existing patient data.
    with args.output.open('x',encoding='utf-8') as stream:json.dump(result,stream,ensure_ascii=False,indent=2)
    print(json.dumps(result['counts']))
