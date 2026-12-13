"""Reviewed route activation/disable through existing protected editor, synthetic CI only."""
def legacy_routes_ui(active):
 assert os.environ.get('GITHUB_ACTIONS')=='true' and shell('getprop ro.kernel.qemu').strip()=='1'
 probe=adb('shell','am','instrument','-w','-e','legacyRouteTest','true','com.novarehab.ui850/.DumpInstrumentation')
 (out/'legacy-route-android.txt').write_text(probe);assert 'legacyRouteTest=PASS installed APK:' in probe,probe
 checks.append(probe.strip())
 sl=json.loads(Path('app/src/main/assets/localization/sl.json').read_text())
 path='/sdcard/Android/data/com.rehab2/files/NovaRehab/data/aac_items.json'
 before=shell('cat '+path);raw=json.loads(before);rows=raw if isinstance(raw,list) else raw['items']
 fixture=json.loads(Path('tests/aac-recovery/legacy-route-fixture.json').read_text())['items']
 replacements={x['id']:x for x in fixture}
 historical=set(json.loads(Path('app/src/main/assets/NovaRehab/data/legacy-route-review.json').read_text())['ids'])
 for row in rows:
  if row['id'] in replacements:
   # Retain actual starter labels/pictures; modify only the synthetic orphan graph.
   for key in ('children','visibleUnderIds','placements','isRootItem','isHiddenUntilParent','opensSubicons','activeForPatient','userEdited','locked','translationManualOverride'):
    row[key]=replacements[row['id']][key]
  else:
   row['children']=[k for k in row.get('children',[]) if k not in historical]
 for row in fixture:
  if not any(x['id']==row['id'] for x in rows):rows.append(row)
 def editor():
  restart();t=save('legacy-route-settings');n=node(t,'com.rehab2:id/txtStatusSpeed')
  x,y,r,b=map(int,re.findall(r'\d+',n.get('bounds')))
  shell(f'input swipe {(x+r)//2} {(y+b)//2} {(x+r)//2} {(y+b)//2} 1300');time.sleep(1);pin('0416')
  tap(seek('com.rehab2:id/btnSettingsHubIcons'),'com.rehab2:id/btnSettingsHubIcons')
  tap(seek(sl['aac.routes.title']),sl['aac.routes.title'])
 def message():
  for i in range(20):
   t=save('legacy-route-review-'+str(i))
   if node(t,sl['aac.routes.apply']) is not None:return t
   time.sleep(.5)
  raise AssertionError('No applicable route review')
 try:
  adb('shell','am','force-stop',pkg);push_text(path,json.dumps(raw,ensure_ascii=False));restart()
  preserved=shell('cat '+path);home=save('legacy-route-before')
  editor();t=message();tap(t,sl['aac.routes.apply'])
  for i in range(30):
   t=save('legacy-route-activation-'+str(i))
   if node(t,sl['aac.routes.saved']) is not None:break
   time.sleep(.5)
  else:raise AssertionError('Activation not confirmed')
  assert shell('cat '+path)==preserved and shell(f'cat {root}/active.properties')==active
  restart();after=save('legacy-route-after')
  assert shell('cat '+path)==preserved,'Startup changed the reviewed catalogue'
  def captions(t):return [n.get('content-desc') for n in t.iter('node') if n.get('content-desc')]
  assert captions(home)==captions(after),'Home changed'
  # Validate actual additional toilet choices, including page two. Other historical
  # categories can already be roots through the unchanged Main fallback placements.
  tap(after,'TOALETA');t=save('legacy-route-toilet')
  found=set();required={'TAKOJ','KMALU','ZELO NUJNO','PEČE','KRI','SRBI','BOLI'}
  for page in range(5):
   for key in required:
    if node(t,key) is not None:found.add(key)
   if found==required:break
   candidates=[n for n in t.iter('node') if n.get('content-desc') and n.get('clickable')=='true']
   assert candidates,'No AAC tile for page gesture'
   x,y,r,b=map(int,re.findall(r'\d+',candidates[0].get('bounds')))
   shell(f'input swipe {r-12} {(y+b)//2} {x+12} {(y+b)//2} 450');time.sleep(.4)
   t=save('legacy-route-toilet-page-'+str(page))
  (out/'legacy-route-ui-categories.json').write_text(json.dumps(sorted(found)))
  assert found==required,('Restored toilet choices not visible',found)
  editor();t=message();tap(t,sl['aac.routes.undo']);time.sleep(1)
  assert shell('cat '+path)==preserved and shell(f'cat {root}/active.properties')==active
  checks.append('Protected editor reviews, verifies backup, activates and disables route overlay; main grid and source bytes unchanged. Categories observed: '+','.join(sorted(found))+'. Full 58-route physical traversal remains separate.')
 finally:
  adb('shell','am','force-stop',pkg);push_text(path,before)
