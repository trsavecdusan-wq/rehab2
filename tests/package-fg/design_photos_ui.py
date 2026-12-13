"""P3 actual activity, help and paused layouts; disposable synthetic emulator only."""
def design_photos_ui(active,scales):
 assert os.environ.get('GITHUB_ACTIONS')=='true' and shell('getprop ro.kernel.qemu').strip()=='1'
 packs={c:json.loads(Path(f'app/src/main/assets/localization/{c}.json').read_text()) for c in ('sl','uk')}
 sl=packs['sl']
 def bounds(n):
  assert n is not None
  m=re.fullmatch(r'\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]',n.get('bounds',''))
  assert m is not None
  return tuple(map(int,m.groups()))
 def visible(t,label):
  n=node(t,label)
  if n is None:return False
  x,y,r,b=bounds(n);a,c,d,e=bounds(node(t,'android:id/content'))
  return a<=x<r<=d and c<=y<b<=e
 def find(label,tag):
  for attempt in range(16):
   t=save(tag+'-'+str(attempt))
   if visible(t,label):return t
   containers=[n for n in t.iter('node') if n.get('scrollable')=='true']
   assert containers,(tag,label,'No scrolling region')
   x,y,r,b=bounds(containers[0]);a,c,d,e=bounds(node(t,'android:id/content'))
   assert a<=x<r<=d and c<=y<b<=e
   candidate=node(t,label)
   up=candidate is not None and bounds(candidate)[1]<c
   start=y+(b-y)//4;end=y+3*(b-y)//4
   shell(f'input swipe {(x+r)//2} {start if up else end} {(x+r)//2} {end if up else start} 300')
  raise AssertionError((tag,label,'Not fully reachable'))
 def click(label,tag):
  t=find(label,tag);x,y,r,b=bounds(node(t,label))
  shell(f'input tap {(x+r)//2} {(y+b)//2}');time.sleep(.6)

 def click_node(n):
  x,y,r,b=bounds(n);assert r>x and b>y
  shell(f'input tap {(x+r)//2} {(y+b)//2}');time.sleep(.6)
 def settings():
  restart();t=save('p3-photo-settings-entry');x,y,r,b=bounds(node(t,'com.rehab2:id/txtStatusSpeed'))
  shell(f'input swipe {(x+r)//2} {(y+b)//2} {(x+r)//2} {(y+b)//2} 1300');time.sleep(1);pin('0416')
 def optin(key):
  settings();click('com.rehab2:id/btnSettingsCatalog','p3-photo-catalog');pin('0416')
  click('▦ '+sl['ui.category.games'],'p3-photo-category')
  click(sl['setting.games.'+key+'.title'],'p3-photo-setting')
  t=save('p3-photo-toggle');control=next(n for n in t.iter('node') if n.get('class')=='android.widget.Switch')
  if control.get('checked')!='true':click_node(control)
  tap(save('p3-photo-confirm'),sl['ui.confirm']);click(sl['ui.save'],'p3-photo-save');tap(save('p3-photo-save-confirm'),sl['ui.confirm'])
 def open_games(pack,tag):
  t=save('p3-photo-entry-'+tag);label=pack['screen.modules.label.games']
  if node(t,label) is None:tap(t,pack['screen.modules.more'])
  click(label,'p3-photo-open-'+tag)
 probe=adb('shell','am','instrument','-w','-e','gamesTest','true','com.novarehab.ui850/.DumpInstrumentation')
 (out/'p3-photo-repository.txt').write_text(probe);assert 'gamesTest=PASS:' in probe
 design=adb('shell','am','instrument','-w','-e','designSystemTest','true','com.novarehab.ui850/.DumpInstrumentation')
 (out/'p3-photo-design.txt').write_text(design);assert 'designSystemTest=PASS installed APK:' in design,design
 for key in ('gamesEnabled','puzzlePhotosEnabled','memoriesPhotosEnabled'):optin(key)
 uid=shell(f'stat -c %u {data}').strip();assert uid.isdigit() and re.fullmatch(r'[0-9a-f-]{36}',owner)
 directory=f'{data}/no_backup/patient-gallery/{owner}'
 shell(f'mkdir -p {directory}');shell(f'cp /sdcard/Android/data/com.novarehab.ui850/files/fg-puzzle-source.jpg {directory}/ci-puzzle.jpg')
 shell(f'chown -R {uid}:{uid} {data}/no_backup/patient-gallery');photo_hash=shell(f'sha256sum {directory}/ci-puzzle.jpg').split()[0]
 settings();click('com.rehab2:id/btnSettingsHubPatient','p3-photo-patient');click('com.rehab2:id/btnTherapyRecords','p3-photo-therapy');pin('0416')
 for key in ('screen.therapy.7f90df2f62fa','screen.learningsettings.68aaceefb1c9','screen.learningsettings.85cc3c495340'):click(sl[key],'p3-photo-curation')
 t=save('p3-photo-source');click_node(next(n for n in t.iter('node') if n.get('resource-id')=='android:id/text1'))
 for index in range(2):
  t=save('p3-photo-caption');fields=[n for n in t.iter('node') if n.get('class')=='android.widget.EditText'];click_node(fields[index]);enter('CI_PHOTO');hide_keyboard()
 click(sl['screen.learningsettings.a0368ea902cc'],'p3-photo-curated');restart()
 font=shell('settings get system font_scale').strip()
 try:
  for scale in scales:
   shell('settings put system font_scale '+scale);restart()
   for language in ('sl','uk'):
    pack=packs[language];tag=scale+'-'+language
    if language=='uk':
     tap(save('p3-photo-language-entry'),'com.rehab2:id/txtStatusLanguageFlag');tap(save('p3-photo-language-options'),'UA')
    open_games(pack,tag)
    for kind in ('puzzle','memories'):
     name=tag+'-'+kind;click(pack['games.'+kind+'.title'],'p3-photo-kind-'+name)
     click(pack['games.'+kind+'.photo'].replace('{count}','1'),'p3-photo-choice-'+name)
     click(pack['games.start'],'p3-photo-start-'+name)
     find(pack['games.'+kind+'.reference'],'p3-photo-reference-'+name)
     click(pack['games.help'],'p3-photo-help-'+name)
     find(pack['games.next'],'p3-photo-help-visible-'+name);click(pack['games.next'],'p3-photo-help-dismiss-'+name)
     if kind=='puzzle':
      for i in (1,2):
       click(pack['games.puzzle.piece'].replace('{count}',str(i)),'p3-photo-piece-'+name+'-'+str(i))
       click(pack['games.puzzle.slot'].replace('{count}',str(i)),'p3-photo-slot-'+name+'-'+str(i))
     else:
      find(pack['games.memories.question.0'],'p3-photo-question-'+name)
      click(pack['games.memories.answer.0.2'],'p3-photo-skip-'+name)
      click(pack['games.next'],'p3-photo-next-'+name)
     find(pack['games.complete'],'p3-photo-complete-'+name)
     find(pack['games.memories.resultMeaning'] if kind=='memories' else pack['games.resultMeaning'],'p3-photo-result-'+name)
     click(pack['games.home'],'p3-photo-home-'+name)
    click(pack['games.exit'],'p3-photo-exit-'+tag)
    if language=='uk':
     tap(save('p3-photo-restore-flag'),'com.rehab2:id/txtStatusLanguageFlag');tap(save('p3-photo-restore-language'),'SI')
  assert shell(f'cat {root}/active.properties')==active
  assert shell(f'sha256sum {directory}/ci-puzzle.jpg').split()[0]==photo_hash
  checks.append('P3 photo puzzle and memories actual curation/permissions, reference/help, deliberate completion and result SL/UK fonts '+','.join(scales)+'. Synthetic source unchanged; no real patient photo.')
 finally:
  shell('settings put system font_scale '+(font if re.fullmatch(r'[0-9.]+',font) else '1.0'))
