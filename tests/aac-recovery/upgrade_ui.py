"""Existing harness; signed upgrade with a full synthetic catalogue, never a physical-device seed."""

def aac_recovery_upgrade(active,owner,pref,marker):
 assert os.environ.get('GITHUB_ACTIONS')=='true' and shell('getprop ro.kernel.qemu').strip()=='1'
 assert baseline_version=='1.2.964', baseline_version
 # Match the real second tablet's V4 presentation before either side of the upgrade.
 grid_setting=f'{root}/{owner}/grid-v4.properties'
 push_text(grid_setting,'_version=1\nenabled=true\n')
 external='/sdcard/Android/data/com.rehab2/files/NovaRehab'
 catalogue=external+'/data/aac_items.json'
 raw=json.loads(shell('cat '+catalogue));rows=raw if isinstance(raw,list) else raw['items'];by={r['id']:r for r in rows}
 assert len(by)>400 and len(by)==len(rows)
 # Reproduce the actual old generic PAIN pointer while retaining all existing nodes/edges.
 for key in ['eye','ear','neck','throat']:
  by[key]['imagePath']='system/pain.png';by[key]['iconSource']='SYSTEM'
 by['belly']['imagePath']='system/pain_belly.png'
 by['pain_light']['imagePath']='system/pain_mild.png'
 for key in ['eye','ear']:assert key in by['pain']['children']
 by['wc']['children']=['wc_wet','wc_dirty','wc_wet_and_dirty','nurse_help']
 by['please']['children']=['help','wait','repeat','slower','come_to_me','look_at_me','turn_me','fix_me','pogovor','socialno']
 personal='p1_personal_photo'
 rows.append(dict(id=personal,labelSl='Osebna slika',labelUk='Особисте фото',speakTextSl='Moj osebni stavek.',speakTextUk='Моя фраза.',
   imagePath='custom/p1-photo.png',audioSl='audio/p1-voice.wav',iconSource='CUSTOM_PHOTO',userEdited=True,meaningId='personal.test',
   children=[],isRootItem=False,isHiddenUntilParent=True,visibleUnderIds=['eye_left'],placements=[],futureExtension={'retained':True}))
 by['eye_left']['children'].append(personal)
 by['tea']['children'].append(personal)
 # The fixture bytes come from the baseline archive; no person's photograph or voice is used.
 with zipfile.ZipFile('build/ui850/baseline/rehab-release.apk') as archive:
  photo=archive.read('assets/NovaRehab/icons/system/pain.png')
 local=out/'synthetic-photo.png';local.write_bytes(photo)
 shell('mkdir -p '+external+'/icons/custom '+external+'/audio')
 adb('push',str(local),external+'/icons/custom/p1-photo.png')
 # An external filename alone is not a private patient image assignment. Seed
 # the same private binding format as an actual photo import, in this emulator
 # only. Preserve and compare the entire index and immutable original.
 image_index=f'{root}/{owner}/images.properties'
 old_index=shell('cat '+image_index) if shell('if test -f '+image_index+'; then echo yes; else echo no; fi').strip()=='yes' else '_version=1\n'
 assert '_version=1' in old_index,'Unsupported fixture private index version'
 original=f'{root}/{owner}/originals/00000000-0000-4000-8000-000000000001.png'
 shell('mkdir -p '+f'{root}/{owner}/originals');adb('push',str(local),original)
 push_text(image_index,old_index+'\np1_personal_photo=00000000-0000-4000-8000-000000000001.png\n')
 private_index_before=shell('cat '+image_index);private_hash_before=shell('sha256sum '+original)
 import io,wave
 audio=io.BytesIO()
 with wave.open(audio,'wb') as wav:wav.setnchannels(1);wav.setsampwidth(2);wav.setframerate(16000);wav.writeframes(b'\0\0'*1600)
 voice=out/'synthetic-voice.wav';voice.write_bytes(audio.getvalue());adb('push',str(voice),external+'/audio/p1-voice.wav')
 push_text(catalogue,json.dumps(raw,ensure_ascii=False));restart();before_home=save('aac-before-home')
 before=json.loads(shell('cat '+catalogue));assert before==raw,'Baseline unexpectedly rewrote synthetic catalogue'
 before_files=shell('find '+external+' -type f -exec sha256sum {} \\;')
 (out/'external-before.sha256').write_text(before_files)
 def all_hashes(value):return {line.split(None,1)[1]:line.split(None,1)[0] for line in value.splitlines() if line.strip()}
 before_hashes=all_hashes(before_files)
 adb('install','-r','build/ui850/candidate/rehab-release.apk');restart();after_home=save('aac-after-home')
 assert json.loads(shell('cat '+catalogue))==before,'An upgrade changed a stored node/field/link'
 assert shell(f'cat {root}/active.properties')==active and 'CI Contact' in shell('cat '+pref)
 assert 'enabled=true' in shell('cat '+grid_setting),'V4 patient setting changed'
 assert 'synthetic personal file' in shell('cat '+marker)
 assert shell('cat '+image_index)==private_index_before and shell('sha256sum '+original)==private_hash_before,'Private image assignment or original changed'
 after_hashes=all_hashes(shell('find '+external+' -type f -exec sha256sum {} \\;'))
 assert all(after_hashes.get(path)==value for path,value in before_hashes.items()),'Existing external source changed'
 def grid(t):return [n.get('content-desc') for n in t.iter('node') if n.get('content-desc')]
 assert grid(before_home)==grid(after_home),'Home icon order changed'
 checks.append('Signed 964 upgrade preserves all '+str(len(rows))+' synthetic catalogue records, every stored field/edge, all existing external hashes, private UUID marker and contacts; home order unchanged')
 probe=adb('shell','am','instrument','-w','-e','aacRecoveryTest','true','com.novarehab.ui850/.DumpInstrumentation')
 (out/'aac-recovery-probe.txt').write_text(probe);assert 'aacRecoveryTest=PASS:' in probe,probe
 checks.append(probe.strip())
 for label in ['OKO','UHO']:
  restart();tap(save('aac-home-'+label),'BOLI ME');pain=save('aac-pain-'+label)
  assert node(pain,label) is not None,('Missing pain route',label)
  tap(pain,label);parts=save('aac-parts-'+label)
  assert all(node(parts,side) is not None for side in ['LEVO','DESNO','OBE']),('Missing left/right/both choices',label)
 checks.append('Actual patient UI exposes eye and ear under pain, including all three side choices; screenshots require visual review')
 restart();tap(save('aac-home-drink'),'PIJAČA');tap(save('aac-drink'),'ČAJ')
 assert node(save('aac-personal-drink-route'),'OSEBNA SLIKA') is not None,'Stored personal drink route hidden by fixed choices'
 checks.append('Private imported image binding and immutable original preserved; inspect personal drink screenshot for actual image')
 checks.append('A saved personal child remains accessible alongside the approved tea choices')
 restart();tap(save('aac-home-toilet'),'TOALETA');toilet=save('aac-restored-toilet')
 for label in ['LULAT','BLATO','MENJAVA','SESTRA','MOKRA','UMAZANA']:assert node(toilet,label) is not None,('Missing approved toilet choice',label)
 checks.append('All six approved toilet choices remain visible with the old stored list and without rewriting its source')
 restart();tap(save('aac-home-help'),'RABIM');tap(save('aac-need-help'),'POMOČ')
 tap(save('aac-help-shortcuts'),'VEČ MOŽNOSTI');please=save('aac-restored-please')
 assert node(please,'MENJAVA') is not None,'The same diaper item is not reachable through PROSIM'
 checks.append('The same diaper item is visible through TOALETA and through POMOČ → PROSIM')
 assert json.loads(shell('cat '+catalogue))==before,'Navigation rewrote the catalogue'
 restart();audit_home=save('aac-audit-home');entry=node(audit_home,'com.rehab2:id/txtStatusSpeed')
 assert entry is not None,'Missing observed settings entry'
 x1,y1,x2,y2=map(int,re.findall(r'\d+',entry.get('bounds')));x=(x1+x2)//2;y=(y1+y2)//2
 shell(f'input swipe {x} {y} {x} {y} 1300');time.sleep(1)
 pin('0416') # Synthetic emulator profile only, existing administrator gate.
 tap(seek('com.rehab2:id/btnSettingsHubIcons'),'com.rehab2:id/btnSettingsHubIcons')
 tap(save('aac-audit-editor'),'com.rehab2:id/btnAacEditorAudit')
 for attempt in range(20):
  audit_tree=save('aac-audit-report');message=node(audit_tree,'android:id/message')
  audit_text=message.get('text','') if message is not None else ''
  if 'Pregled shranjenih zapisov:' in audit_text:break
  time.sleep(1)
 else:raise AssertionError('Complete audit did not finish')
 assert len(audit_text)>12000,'Fixture no longer covers the previous truncation boundary'
 assert '8. ' in audit_text,'Last workflow row is lost from full report'
 assert 'PERSONAL_SOURCE_UNAVAILABLE' not in audit_text,'Preserved private binding incorrectly reported missing'
 checks.append('Full protected on-device audit includes tail beyond 12000 characters and preserved private bindings')
 restart();save('aac-final-home')
 (out/'checks.json').write_text(json.dumps({'passed':checks,'scope':'signed synthetic upgrade and Android resolver, no patient records or live services'},indent=2))
