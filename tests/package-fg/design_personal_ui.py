"""Long manually protected AAC captions; synthetic disposable emulator only."""
def design_personal_ui(active):
 assert os.environ.get('GITHUB_ACTIONS')=='true' and shell('getprop ro.kernel.qemu').strip()=='1'
 path='/sdcard/Android/data/com.rehab2/files/NovaRehab/data/aac_items.json'
 original=shell('cat '+path);raw=json.loads(original);rows=raw if isinstance(raw,list) else raw['items'];by={r['id']:r for r in rows}
 labels={
  'thank_you':{'sl':'HVALA ZA VAŠO PRIJAZNO POMOČ','uk':'ДЯКУЮ ЗА ВАШУ ДОБРУ ДОПОМОГУ'},
  'eye':{'sl':'MOJE LEVO ALI DESNO OKO','uk':'МОЄ ЛІВЕ АБО ПРАВЕ ОКО'},
  'ear':{'sl':'MOJE LEVO ALI DESNO UHO','uk':'МОЄ ЛІВЕ АБО ПРАВЕ ВУХО'}}
 for key,texts in labels.items():
  entry=by[key];entry['userEdited']=True;entry['labelSl']=texts['sl'];entry['labelUk']=texts['uk'];entry['labelByLanguage']={**entry.get('labelByLanguage',{}),**texts}
 candidate=json.dumps(raw,ensure_ascii=False)
 def bounds(n):
  assert n is not None
  m=re.fullmatch(r'\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]',n.get('bounds',''));assert m
  return tuple(map(int,m.groups()))
 def verify(t,label):
  n=node(t,label);x,y,r,b=bounds(n);a,c,d,e=bounds(node(t,'com.rehab2:id/mainAacGridContainer'))
  assert a<=x<r<=d and c<=y<b<=e,(label,'caption outside grid')
  return n
 font=shell('settings get system font_scale').strip()
 try:
  adb('shell','am','force-stop',pkg);push_text(path,candidate)
  for scale in ('1.0','1.3','1.45','2.0'):
   shell('settings put system font_scale '+scale);restart()
   for language in ('sl','uk'):
    tag=scale+'-'+language
    if language=='uk':
     tap(save('p3-personal-language-entry'),'com.rehab2:id/txtStatusLanguageFlag');tap(save('p3-personal-language-options'),'UA')
    t=save('p3-personal-home-'+tag);verify(t,labels['thank_you'][language])
    grid=node(t,'com.rehab2:id/mainAacGridContainer');assert len(list(grid))==5 and all(len(list(row))==5 for row in grid)
    # Existing pain branch, no artificial Activity or private-method invocation.
    tap(t,'BOLI ME' if language=='sl' else 'БОЛИТЬ');t=save('p3-personal-pain-'+tag)
    for key in ('eye','ear'):verify(t,labels[key][language])
    restart()
    if language=='uk':
     tap(save('p3-personal-restore-flag'),'com.rehab2:id/txtStatusLanguageFlag');tap(save('p3-personal-restore-language'),'SI')
  assert json.loads(shell('cat '+path))==raw,'Presentation rewrote a protected personal entry'
  assert shell(f'cat {root}/active.properties')==active
  checks.append('Long protected SL/UK labels in actual home and pain grids at four font scales, same 5x5 structure, no catalogue rewrite or UUID change. Screenshot review required to judge glyph clipping.')
 finally:
  adb('shell','am','force-stop',pkg);push_text(path,original)
  shell('settings put system font_scale '+(font if re.fullmatch(r'[0-9.]+',font) else '1.0'));restart()
  assert shell('cat '+path)==original,'Failed to restore synthetic catalogue'
