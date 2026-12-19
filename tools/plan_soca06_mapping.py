"""Read-only proposals for every Soča meaning; equal labels never authorize a binding.

Output may contain a private catalogue: keep it in a private/ignored local directory.
It is not the displayed communication tree and must not be presented as one.
"""
import argparse, hashlib, json, re, unicodedata
from pathlib import Path

def normalized(value):
    return ' '.join(unicodedata.normalize('NFC',str(value or '')).casefold().split())

def protected(item):
    # A legacy SYSTEM entry can still point at an irreplaceable photograph.
    if any(item.get(k) for k in ('userEdited','locked','personalImage','patientImage',
            'personalBinding','contactImage','contextual','customImage','photoUri')):
        return True
    media=item.get('media',{})
    if not isinstance(media,dict) or ('media' in item and media.get('personal') is not False):
        return True
    if item.get('iconSource') not in ('SYSTEM','SOCA','ARASAAC'):
        return True
    path=item.get('imagePath','')
    return not isinstance(path,str) or bool(path and (
        not path.startswith(('system/','soca/','arasaac/')) or '\\' in path
        or '%' in path or ':' in path or any(ord(c)<32 for c in path)
        or any(part in ('','.','..') for part in path.split('/'))))


def index(catalogue):
    rows=catalogue['items']
    if not isinstance(rows,list) or any(not isinstance(r['id'],str) or not r['id'].strip() for r in rows):
        raise ValueError('Invalid IDs')
    result={r['id']:r for r in rows}
    if len(result)!=len(rows):raise ValueError('Duplicate IDs')
    return result


def compare_catalogues(left,right):
    a,b=index(left),index(right)
    groups={
        'layout':('categoryId','parentId','visibleUnderIds','children','childIds','position','order','page','slot','sortOrder','placements','fixedTopRowPosition','targetPageId'),
        'concept':('meaningId','meaning','action','actionType'),
        'captions':('labelSl','labelUk','labelByLanguage'),
        'speech':('speechSl','speechUk','speechByLanguage','audioPath','speechSha256'),
        'image':('imagePath','imageSha256','iconSource','graphicStyle','personalBinding','contactImage'),
    }
    known=set().union(*groups.values())
    result={}
    for key in sorted(a.keys() | b.keys()):
        l,r=a.get(key),b.get(key)
        if l is None or r is None:
            result[key]=['ONLY_SECOND' if l is None else 'ONLY_FIRST']
            continue
        changed={k for k in l.keys() | r.keys() if k not in l or k not in r or
                 json.dumps(l[k],sort_keys=True)!=json.dumps(r[k],sort_keys=True)}
        issues=[name for name,fields in groups.items() if changed.intersection(fields)]
        if changed-known:issues.append('other')
        if protected(l) or protected(r):issues.append('PROTECTED')
        if l.get('media')!=r.get('media'):
            for field,kind in [('speech','speech'),('image','image'),('translation','captions')]:
                if any(isinstance(v.get('media'),dict) and field in v['media'] for v in (l,r)) and kind not in issues:
                    issues.append(kind)
        result[key]=issues
    return result


def plan(source, existing, second=None):
    rows=source['items']; items=existing['items']
    index(source)
    primary=index(existing)
    combined=primary.copy()
    differences=None
    if second is not None:
        differences=compare_catalogues(existing,second)
        other=index(second)
        combined.update({k:v for k,v in other.items() if k not in combined})
    items=list(combined.values())
    result=[]
    for row in rows:
        candidates=[]
        for item in items:
            matches=[]
            for language,field in [('sl','labelSl'),('uk','labelUk')]:
                labels={normalized(item.get(field)),normalized(item.get('labelByLanguage',{}).get(language))}-{''}
                if second is not None:
                    alternate=other.get(item['id'],{})
                    labels.update({normalized(alternate.get(field)),normalized(alternate.get('labelByLanguage',{}).get(language))}-{''})
                if normalized(row[language]) in labels:matches.append(language)
            if not matches:continue
            candidates.append(dict(id=item['id'],label_matches=matches,
                labels={lang:item.get('labelByLanguage',{}).get(lang) or item.get(field,'') for lang,field in [('sl','labelSl'),('uk','labelUk')]},
                meaning=item.get('meaningId') or item.get('meaning') or '',category=item.get('categoryId'),
                parent=item.get('parentId'),visible_under=item.get('visibleUnderIds',[]),
                protected_choice=protected(item) or bool(differences and differences[item['id']]),
                compared_labels=[{lang:t[item['id']].get('labelByLanguage',{}).get(lang) or t[item['id']].get(field,'')
                                  for lang,field in [('sl','labelSl'),('uk','labelUk')]} if item['id'] in t else None
                                 for t in (primary,other)] if second is not None else None,
                comparison=differences[item['id']] if differences is not None else ['NOT_COMPARED'],
                approval='NOT_APPROVED'))
        result.append(dict(source_id=row['id'],shared_image_id=row['shared_image_id'],
            labels={lang:row[lang] for lang in ['sl','uk']},speech={lang:row['speech_'+lang] for lang in ['sl','uk']},
            proposed_route=row.get('target_path',''),candidates=candidates,target_concept_id=None,
            decision='REQUIRES_CONTEXT_AND_IMAGE_REVIEW',activation='PREVIEW_ONLY'))
    return dict(schema=1,comparison=differences,scope='STORED_CATALOG_CANDIDATES_NOT_ACTUAL_UI_TREE',
        counts=dict(source_rows=len(rows),with_candidate=sum(bool(r['candidates']) for r in result),
            ambiguous=sum(len(r['candidates'])>1 for r in result),without_candidate=sum(not r['candidates'] for r in result),
            approved_bindings=0,activated_bindings=0),items=result)

def unique(pairs):
    data=dict(pairs)
    if len(data)!=len(pairs):raise ValueError('Repeated JSON field')
    return data


def decode(raw):
    return json.loads(raw,object_pairs_hook=unique)


def stored(raw):
    data=decode(raw)
    return dict(items=data) if isinstance(data,list) else data


def reviewed_preview(source, report, review, folder):
    """Compile explicit human decisions into a disabled GraphicStyleStore binding preview."""
    for key in ('source_manifest_sha256','stored_catalogue_sha256','second_catalogue_sha256'):
        if review.get(key)!=report[key]:raise ValueError('Inputs changed since review')
    if (source.get('schema')!=2 or source.get('id')!='URI_SOCA_06' or source.get('status')!='PREVIEW_ONLY'
            or review.get('confirmed') is not True or not isinstance(review.get('decisions'),dict)):
        raise ValueError('Human review required')
    source_rows=index(source)
    if not 1<=len(source_rows)<=413 or set(review['decisions'])!=set(source_rows):
        raise ValueError('Incomplete review')
    used=set()
    bindings=[]
    for key,row in source_rows.items():
        choice=review['decisions'][key]
        if choice=='KEEP':continue
        if not isinstance(choice,dict) or set(choice)!={'concept','image','styles','meaningReviewed','personalChecked'}:
            raise ValueError('Explicit decision required')
        concept,image=choice['concept'],choice['image']
        if (choice['meaningReviewed'] is not True or choice['personalChecked'] is not True
                or not re.fullmatch('[A-Za-z0-9][A-Za-z0-9_.:-]{0,159}',concept)
                or concept in used or report['comparison'].get(concept)!=[]):
            raise ValueError('Unknown, protected, disputed or repeated target')
        if (not all(re.fullmatch('soca_[a-z0-9_]{1,140}',s) for s in (key,image))
                or image!=row['shared_image_id'] or source_rows.get(image,{}).get('shared_image_id')!=image
                or any(not isinstance(row.get(k),str) or not row[k].strip() for k in ('sl','uk','speech_sl','speech_uk'))):
            raise ValueError('Invalid shared meaning or bilingual text')
        styles=choice['styles']
        if not isinstance(styles,dict) or not styles or set(styles)-{'illustrated','realistic'}:
            raise ValueError('At least one reviewed style required')
        binding=dict(concept=concept,source=key,image=image,illustratedHash='',realisticHash='')
        for style,expected in styles.items():
            name=style.upper()+'/'+image+'.png'
            path=folder/name
            if (not re.fullmatch('[a-f0-9]{64}',expected) or row[style+'_path']!=name
                    or source['files'].get(name)!=expected or row[style+'_sha256']!=expected or source_rows[image][style+'_sha256']!=expected
                    or path.parent.is_symlink() or path.is_symlink() or not path.is_file()
                    or not 0<path.stat().st_size<=32*1024*1024):
                raise ValueError('Invalid reviewed image reference')
            with path.open('rb') as stream:
                actual=hashlib.file_digest(stream,'sha256').hexdigest()
            if actual!=expected:raise ValueError('Image changed after review')
            binding[style+'Hash']=actual
        bindings.append(binding)
        used.add(concept)
    return dict(enabled=False,activation='PREVIEW_ONLY',bindings=bindings,retained=len(source_rows)-len(bindings))


if __name__=='__main__':
    p=argparse.ArgumentParser(description=__doc__);p.add_argument('--manifest',type=Path,required=True);p.add_argument('--catalogue',type=Path,required=True);p.add_argument('--output',type=Path,required=True)
    p.add_argument('--second-catalogue',type=Path)
    p.add_argument('--review',type=Path,help='Private decisions against both exact inputs and staged manifest')
    args=p.parse_args();a=args.manifest.read_bytes();b=args.catalogue.read_bytes()
    c=None
    if args.second_catalogue:
        if args.second_catalogue.samefile(args.catalogue):p.error('Two separate catalogues required')
        c=args.second_catalogue.read_bytes()
    source=decode(a);first=stored(b);second=stored(c) if c is not None else None
    result=plan(source,first,second)
    if c is not None:
        result['second_catalogue_sha256']=hashlib.sha256(c).hexdigest()
        result['catalogue_order_equal']=[i['id'] for i in first['items']]==[i['id'] for i in second['items']]
        result['home_equal']=first.get('home')==second.get('home') if 'home' in first and 'home' in second else None
    result['source_manifest_sha256']=hashlib.sha256(a).hexdigest();result['stored_catalogue_sha256']=hashlib.sha256(b).hexdigest()
    if args.review:
        if c is None:p.error('Review requires two catalogues')
        result['reviewed_preview']=reviewed_preview(source,result,decode(args.review.read_bytes()),args.manifest.parent)
    # No overwrite of a reviewed decision file or existing patient data.
    with args.output.open('x',encoding='utf-8') as stream:json.dump(result,stream,ensure_ascii=False,indent=2)
    print(json.dumps(result['counts']))
