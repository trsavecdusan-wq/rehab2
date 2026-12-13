"""Disposable emulator only; existing synthetic profile and signed upgrade harness."""
def design_system_ui(active):
 assert os.environ.get('GITHUB_ACTIONS')=='true' and shell('getprop ro.kernel.qemu').strip()=='1'
 probe=adb('shell','am','instrument','-w','-e','designSystemTest','true','com.novarehab.ui850/.DumpInstrumentation')
 (out/'design-system-native.txt').write_text(probe)
 assert 'designSystemTest=PASS installed APK:' in probe,probe
 for scale in ('1.0','1.3','1.45','2.0'):
  shell('settings put system font_scale '+scale);restart()
  for language in ('sl','uk'):
   if language=='uk':
    tap(save('p3-picker-'+scale),'com.rehab2:id/txtStatusLanguageFlag');tap(save('p3-language-'+scale),'UA')
   tree=save('p3-home-'+scale+'-'+language)
   assert node(tree,'com.rehab2:id/mainAacGridContainer') is not None
   for control in ('btnVideoCalls','btnPatientGallery','btnMirror'):
    n=node(tree,'com.rehab2:id/'+control)
    if n is not None:
     x1,y1,x2,y2=map(int,re.findall(r'\d+',n.get('bounds')));assert x2>x1 and y2>y1
   if language=='uk':
    tap(tree,'com.rehab2:id/txtStatusLanguageFlag');tap(save('p3-restore-'+scale),'SI')
 shell('settings put system font_scale 1.0');restart()
 catalogue='/sdcard/Android/data/com.rehab2/files/NovaRehab/data/aac_items.json'
 stored_catalogue=shell('cat '+catalogue)
 grid_file=data+'/shared_prefs/aac_grid_settings.xml'
 original_grid=shell('cat '+grid_file) if shell('if test -f '+grid_file+'; then echo yes; fi').strip()=='yes' else None
 try:
  for grid in (3,4,5,6):
   for scale in ('1.0','2.0'):
    adb('shell','am','force-stop',pkg)
    push_text(grid_file,f'<map><int name="aac_grid_size" value="{grid}" /></map>')
    shell('settings put system font_scale '+scale);restart()
    for language in ('sl','uk'):
     if language=='uk':
      tap(save('p3-grid-language'),'com.rehab2:id/txtStatusLanguageFlag');tap(save('p3-grid-picker'),'UA')
     if grid!=5:
      call_settings()
      preview_labels=[json.loads(Path('app/src/main/assets/localization/'+lang+'.json').read_text())['call.previewGrid'] for lang in ('sl','uk')]
      for attempt in range(18):
       options=save('p3-preview-options')
       chosen=next((label for label in preview_labels if node(options,label) is not None),None)
       if chosen:tap(options,chosen);break
       scroll_page(options)
      else:raise AssertionError('Missing translated grid preview')
     tree=save(f'p3-grid-{grid}-{scale}-{language}')
     container=node(tree,'com.rehab2:id/mainAacGridContainer');assert container is not None
     rows=list(container);assert len(rows)==grid,(grid,len(rows))
     assert all(len(list(row))==grid for row in rows),(grid,'columns')
     # The established V4 pain route must retain its actual child choices.
     if grid==5:
      tap(tree,'BOLI ME' if language=='sl' else 'БОЛИТЬ')
      children=save(f'p3-children-{scale}-{language}')
      assert node(children,'OKO' if language=='sl' else 'ОКО') is not None
      assert node(children,'UHO' if language=='sl' else 'ВУХО') is not None
      restart()
     if grid!=5:tap(tree,'com.rehab2:id/btnCloseCallPreview')
     if language=='uk':
      tap(save('p3-grid-language-return'),'com.rehab2:id/txtStatusLanguageFlag');tap(save('p3-grid-picker-return'),'SI')
 finally:
  adb('shell','am','force-stop',pkg)
  for path,value in ((grid_file,original_grid),):
   if value is None:shell('rm -f '+path)
   else:push_text(path,value)
  shell('settings put system font_scale 1.0');restart()
 assert shell('cat '+catalogue)==stored_catalogue,'Presentation changed catalogue'
 # Existing speech controls, not a second timing mechanism. Synthetic profile only.
 entry=node(save('p3-audit-entry'),'com.rehab2:id/txtStatusSpeed');assert entry is not None
 x1,y1,x2,y2=map(int,re.findall(r'\d+',entry.get('bounds')));x=(x1+x2)//2;y=(y1+y2)//2
 shell(f'input swipe {x} {y} {x} {y} 1300');time.sleep(1);pin('0416')
 tap(seek('com.rehab2:id/btnSettingsHubSpeech'),'com.rehab2:id/btnSettingsHubSpeech')
 for control in ('editFixedTopRowDelay','editSingleIconDelay','editSubIconDelay'):
  timing=seek('com.rehab2:id/'+control)
  label=node(timing,'com.rehab2:id/'+control).get('text','')
  assert '\n' in label and label.split('\n')[0].strip(), 'Timing picker lost its persistent label'
  tap(timing,'com.rehab2:id/'+control)
  tap(save('p3-delay-options-'+control),'100 ms')
  tap(seek('com.rehab2:id/'+control),'com.rehab2:id/'+control)
  options=save('p3-delay-selected-'+control)
  assert node(options,'100 ms').get('checked')=='true'
  tap(options,'0 ms')
 restart()
 entry=node(save('p3-delay-restart'),'com.rehab2:id/txtStatusSpeed');assert entry is not None
 x1,y1,x2,y2=map(int,re.findall(r'\d+',entry.get('bounds')));x=(x1+x2)//2;y=(y1+y2)//2
 shell(f'input swipe {x} {y} {x} {y} 1300');time.sleep(1);pin('0416')
 tap(seek('com.rehab2:id/btnSettingsHubSpeech'),'com.rehab2:id/btnSettingsHubSpeech')
 for control in ('editFixedTopRowDelay','editSingleIconDelay','editSubIconDelay'):
  tap(seek('com.rehab2:id/'+control),'com.rehab2:id/'+control)
  options=save('p3-delay-restored-'+control)
  assert node(options,'0 ms').get('checked')=='true'
  tap(options,'0 ms')
 checks.append('All three existing speech-pause controls save 100 ms and restore explicit 0 ms after restart.')
 # Real long diagnostic dialog: all actions must be separately reachable, even at 2x.
 shell('settings put system font_scale 2.0');restart()
 entry=node(save('p3-audit-entry-large'),'com.rehab2:id/txtStatusSpeed');assert entry is not None
 x1,y1,x2,y2=map(int,re.findall(r'\d+',entry.get('bounds')));x=(x1+x2)//2;y=(y1+y2)//2
 shell(f'input swipe {x} {y} {x} {y} 1300');time.sleep(1);pin('0416')
 tap(seek('com.rehab2:id/btnSettingsHubIcons'),'com.rehab2:id/btnSettingsHubIcons')
 tap(save('p3-audit-editor'),'com.rehab2:id/btnAacEditorAudit')
 for attempt in range(20):
  report=save('p3-audit-report');message=node(report,'android:id/message')
  if message is not None and 'Pregled shranjenih zapisov:' in message.get('text',''):break
  time.sleep(1)
 else:raise AssertionError('Audit report did not finish')
 bounds=[]
 for key in ('button1','button2','button3'):
  action=node(report,'android:id/'+key);assert action is not None,('Missing report action',key)
  box=tuple(map(int,re.findall(r'\d+',action.get('bounds'))));assert box[2]>box[0] and box[3]>box[1]
  bounds.append(box)
 assert all(bounds[i][3]<=bounds[i+1][1] for i in range(2)),'Overlapping report actions'
 tap(report,'android:id/button1');shell('settings put system font_scale 1.0');restart()
 assert shell(f'cat {root}/active.properties')==active
 checks.append('Design system native layout and zero speech delay regression; SL/UK at four font scales, 3/4/5/6 grids, V4 pain children and three vertical report actions at 2x. Catalogue/UUID preserved. Screenshots require visual review; no physical readability or acoustic latency claim.')
