# Loaded exclusively after the existing CI/qemu and network-block checks in ui.py.
def backup_reader_ui(active,owner,pref,marker):
 import hashlib
 candidate_hash=hashlib.sha256(Path('build/ui850/candidate/rehab-release.apk').read_bytes()).hexdigest()
 reader='com.novarehab.s0backup/com.novarehab.s0backup.BackupReader'
 legacy=data+'/files/NovaRehab2/aac/config/speech_api.json'
 shell('mkdir -p '+data+'/files/NovaRehab2/aac/config '+data+'/no_backup/s0-unreviewed')
 config=json.dumps(dict(apiKey='SYNTHETIC_NOT_AN_ACTUAL_KEY',voiceId='echo',speed=0.75,baseUrl='https://example.invalid/v1'))
 push_text(legacy,config)
 unknown=data+'/no_backup/s0-unreviewed/fixture.txt'
 push_text(unknown,'synthetic preservation sentinel')
 # Match application ownership/SELinux labeling of freshly prepared emulator fixtures.
 shell(f'chown -R {uid}:{uid} {data}/files/NovaRehab2 {data}/no_backup/s0-unreviewed')
 shell(f'restorecon -R {data}/files/NovaRehab2 {data}/no_backup/s0-unreviewed')
 adb('install','-r','build/ui850/backup-reader/backup-reader.apk')
 # Read-only inventory must expose the unknown file name without its contents.
 inventory_name=data+'/shared_prefs/s0_unreviewed_fixture.xml'
 push_text(inventory_name,'<?xml version="1.0"?><map><string name="secret">DO_NOT_EXPORT_THIS_VALUE</string></map>')
 shell(f'chown {uid}:{uid} {inventory_name}');shell('restorecon '+inventory_name)
 inventory=adb('shell','am','instrument','-w','-e','mode','inventory','-e','candidateHash',candidate_hash,reader)
 (out/'cold-preference-inventory.txt').write_text(inventory)
 assert 'status=PREFERENCE_NAMES_ONLY' in inventory and 's0_unreviewed_fixture' in inventory,inventory
 assert 'DO_NOT_EXPORT_THIS_VALUE' not in inventory and shell('cat '+legacy)==config
 shell('rm '+inventory_name)
 runtime=data+'/files/rList'
 assert shell('test -e '+runtime+' && echo PRESENT || echo ABSENT').strip()=='ABSENT'
 push_text(runtime,'SYNTHETIC_PRIVATE_TEXT_MUST_NOT_BE_PRINTED')
 shell(f'chown {uid}:{uid} {runtime}');shell('restorecon '+runtime)
 storage_inventory=adb('shell','am','instrument','-w','-e','mode','storage-inventory','-e','candidateHash',candidate_hash,reader)
 (out/'cold-storage-inventory.txt').write_text(storage_inventory)
 assert 'status=STORAGE_ROOT_NAMES_ONLY' in storage_inventory and 'private/s0-unreviewed/' in storage_inventory,storage_inventory
 assert 'synthetic preservation sentinel' not in storage_inventory and 'SYNTHETIC_NOT_AN_ACTUAL_KEY' not in storage_inventory
 assert 'unclassifiedRuntimeShape=UTF8_OTHER' in storage_inventory and 'unclassifiedRuntimeBytes=42' in storage_inventory,storage_inventory
 assert 'SYNTHETIC_PRIVATE_TEXT_MUST_NOT_BE_PRINTED' not in storage_inventory
 assert shell('cat '+runtime)=='SYNTHETIC_PRIVATE_TEXT_MUST_NOT_BE_PRINTED'
 assert shell('cat '+unknown)=='synthetic preservation sentinel' and shell('cat '+legacy)==config
 # Backup must fail rather than omit an unreviewed module; source credentials stay untouched.
 def backup():
  import base64,tempfile
  # The device-side secret is synthetic. Only an encrypted packet is transferred.
  binding=hashlib.sha256(b'RHB1.'+candidate_hash.encode()+b'.'+b'a'*64).hexdigest()
  with tempfile.TemporaryDirectory() as work:
   log=Path(work)/'status'
   with log.open('wb') as stdout:
    proc=sp.Popen(['adb','shell','am','instrument','-w','-r','-e','mode','backup','-e','candidateHash',candidate_hash,
                   '-e','keyCommitment',binding,reader],stdout=stdout,stderr=sp.DEVNULL)
    try:
     until=time.monotonic()+75
     while time.monotonic()<until:
      match=re.search(rb'INSTRUMENTATION_STATUS: handoff=RHB1\.([a-f0-9-]{36})\.([A-Za-z0-9_-]{563})\r?\n',log.read_bytes())
      if match:break
      if proc.poll() is not None:raise AssertionError('missing reader handshake')
      time.sleep(.1)
     else:raise AssertionError('reader handshake timeout')
     pub=Path(work)/'public.der'
     pub.write_bytes(base64.urlsafe_b64decode(match[2]+b'='))
     packet=Path(work)/'sealed.bin'
     sp.run(['openssl','pkeyutl','-encrypt','-pubin','-inkey',str(pub),'-keyform','DER','-out',str(packet),
             '-pkeyopt','rsa_padding_mode:oaep','-pkeyopt','rsa_oaep_md:sha256','-pkeyopt','rsa_mgf1_md:sha256'],input=b'a'*64,check=True)
     adb('push',str(packet),'/sdcard/Android/data/com.rehab2/files/backup-exports/handoff-'+match[1].decode()+'/sealed.bin')
     assert proc.wait(timeout=100)==0
    finally:
     if proc.poll() is None:proc.kill();proc.wait()
   return log.read_text().replace('\r','')
 rejected=backup()
 (out/'cold-backup-refused.txt').write_text(rejected)
 # Synthetic emulator only: preference filenames help diagnose strict inventory refusals.
 (out/'synthetic-preference-names.txt').write_text(shell('ls '+data+'/shared_prefs'))
 assert 'status=FAILED' in rejected and 'reason=SNAPSHOT_UNREVIEWED_STORAGE' in rejected,rejected
 assert shell('cat '+unknown)=='synthetic preservation sentinel'
 assert shell('cat '+legacy)==config
 # Remove only this disposable emulator's deliberate unknown fixture.
 shell('rm '+unknown);shell('rmdir '+data+'/no_backup/s0-unreviewed')
 # Keep the observed opaque file: backup preserves its bytes; staged restore
 # retains it separately instead of activating an unclassified runtime payload.
 original_active=shell(f'cat {root}/active.properties')
 original_contacts=shell('cat '+pref)
 accepted=backup()
 (out/'cold-backup-result.txt').write_text(accepted)
 # Disposable synthetic fixture only: never enable path inventories on a real profile.
 (out/'synthetic-storage-roots.txt').write_text('\n'.join(name+'\n'+shell('ls -la '+path) for name,path in [
  ('private',data+'/no_backup'),('files',data+'/files'),('external','/sdcard/Android/data/com.rehab2/files')]))
 assert 'status=VERIFIED_ENCRYPTED_BACKUP' in accepted,accepted
 values=dict(re.findall(r'^INSTRUMENTATION_RESULT: (\w+)=(.*)$',accepted,re.M))
 filename=values['file'];assert re.fullmatch(r'[a-f0-9-]{36}\.rhb',filename)
 local=out/'synthetic-cold-profile.rhb'
 adb('pull','/sdcard/Android/data/com.rehab2/files/backup-exports/'+filename,str(local))
 encrypted=local.read_bytes()
 assert hashlib.sha256(encrypted).hexdigest()==values['sha256']
 assert encrypted[:5]==b'RHBK\x02' and b'synthetic personal file' not in encrypted and b'SYNTHETIC_NOT_AN_ACTUAL_KEY' not in encrypted
 assert shell('cat '+legacy)==config
 assert shell('cat '+runtime)=='SYNTHETIC_PRIVATE_TEXT_MUST_NOT_BE_PRINTED'
 assert shell(f'cat {root}/active.properties')==original_active
 assert shell('cat '+pref)==original_contacts
 assert 'synthetic personal file' in shell('cat '+marker)
 assert not shell(f'find {data}/no_backup/backup-v1 -maxdepth 1 -type d -name "snapshot-*"').strip()
 assert not shell(f'find {data}/no_backup/backup-v1 -maxdepth 1 -type d -name "verify-*"').strip()
 adb('uninstall','com.novarehab.s0backup')
 checks.append('Signed cold backup reader refuses unknown storage; complete encrypted export independently hashed; original identity/contact/personal file and legacy speech credentials unchanged; no network or patient-module startup')
 adb('install','-r','build/ui850/candidate/rehab-release.apk');restart();save('after-verified-cold-backup-upgrade')
 assert shell(f'cat {root}/active.properties')==active
 assert 'synthetic personal file' in shell('cat '+marker)
 assert 'CI Contact' in shell('cat '+pref)
 # No device screen-lock credential is configured in this disposable emulator.
 pack=json.loads(Path('app/src/main/assets/localization/sl.json').read_text())
 if 'security.pin.archiveKey' in pack:
  def open_archive():
   n=node(seek('com.rehab2:id/txtStatusSpeed'),'com.rehab2:id/txtStatusSpeed')
   x1,y1,x2,y2=map(int,re.findall(r'\d+',n.get('bounds')));x=(x1+x2)//2;y=(y1+y2)//2
   shell(f'input swipe {x} {y} {x} {y} 1300');time.sleep(1)
   return seek(pack['security.pin.setupTitle'])
  def field(tree,index,value):
   f=[v for v in tree.iter('node') if v.get('class')=='android.widget.EditText'][index]
   x1,y1,x2,y2=map(int,re.findall(r'\d+',f.get('bounds')))
   shell(f'input tap {(x1+x2)//2} {(y1+y2)//2}');enter(value)
  gate=open_archive()
  assert filename[:8] in ''.join(v.get('text','') for v in gate.iter('node'))
  field(gate,0,'b'*64);hide_keyboard()
  tap(hierarchy()[0],'android:id/button1');time.sleep(3)
  assert node(hierarchy()[0],'com.rehab2:id/txtStatusSpeed') is not None
  gate=open_archive();field(gate,0,'a'*64);hide_keyboard()
  tap(hierarchy()[0],'android:id/button1');time.sleep(3)
  for i in range(2):
   form=seek(pack['security.pin.newTitle'])
   field(form,i,'628491')
  hide_keyboard();tap(hierarchy()[0],'android:id/button1');time.sleep(3)
  assert node(seek('com.rehab2:id/btnSettingsModeAdvanced'),'com.rehab2:id/btnSettingsModeAdvanced') is not None
  restart()
  n=node(seek('com.rehab2:id/txtStatusSpeed'),'com.rehab2:id/txtStatusSpeed')
  x1,y1,x2,y2=map(int,re.findall(r'\d+',n.get('bounds')));x=(x1+x2)//2;y=(y1+y2)//2
  shell(f'input swipe {x} {y} {x} {y} 1300');time.sleep(1)
  assert node(hierarchy()[0],pack['security.pin.setupTitle']) is None
  assert authenticate_new_access(hierarchy()[0],None)
  tap(seek('com.rehab2:id/btnSettingsHubVideoMessages'),'com.rehab2:id/btnSettingsHubVideoMessages')
  time.sleep(1)
  assert authenticate_new_access(hierarchy()[0],None)
  assert node(seek(pack['call.addContact']),pack['call.addContact']) is not None
  checks.append('Offline archive proof refused wrong key, enrolled PIN, reopened after restart, reused fresh admin authentication for contacts')
  restart()
 # Target only backup changes here. Full S0 remains a separate checkpoint scenario.
 probe=adb('shell','am','instrument','-w','-e','snapshotOnly','true','-e','snapshotInstalled','true','-e','s0CandidateHash',candidate_hash,'com.novarehab.ui850/.DumpInstrumentation')
 (out/'beta-s0-android.txt').write_text(probe);assert 'snapshotOnly=PASS' in probe,probe
 checks.append(probe.strip())
 (out/'checks.json').write_text(json.dumps({'passed':checks,'scope':'disposable signed emulator cold backup before upgrade; no real patient, no physical acceptance'},indent=2))
