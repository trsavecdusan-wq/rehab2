"""Signed upgrade + real UI with synthetic profiles only; no live service contacted."""
from pathlib import Path
exec(Path('tests/release-850/ui.py').read_text().split('try:\n adb(\'root\')')[0])
import html
import os
# This destructive synthetic-profile suite is exclusively a disposable CI emulator test.
# Refuse a physical device even if someone invokes the script locally by mistake.
assert os.environ.get('GITHUB_ACTIONS') == 'true', 'CI emulator only'
assert shell('getprop ro.kernel.qemu').strip() == '1', 'Refusing physical device'
exec(Path('tests/beta-s0/auth_ui.py').read_text())
def call_settings(first=False):
 t=save('home-settings');n=node(t,'com.rehab2:id/txtStatusSpeed');assert n is not None
 x1,y1,x2,y2=map(int,re.findall(r'\d+',n.get('bounds')));x=(x1+x2)//2;y=(y1+y2)//2
 shell(f'input swipe {x} {y} {x} {y} 1300');time.sleep(1);pin('0416')
 # Advanced access is deliberately session-scoped; unlock after every restart.
 tap(seek('com.rehab2:id/btnSettingsModeAdvanced'),'com.rehab2:id/btnSettingsModeAdvanced');pin('1604')
 tap(seek('com.rehab2:id/btnSettingsModuleVideoCalls'),'com.rehab2:id/btnSettingsModuleVideoCalls');pin('0416')
 return save('call-settings')

def guide(name):
 t=save('guide-entry-'+name);tap(t,'com.rehab2:id/btnSettingsGuide')
 t=save('guide-first-'+name);assert node(t,'com.rehab2:id/btnGuideNext') is not None
 tap(t,'com.rehab2:id/btnGuideNext');t=save('guide-next-'+name)
 assert any(n.get('text','').startswith('2 / ') for n in t.iter('node'))
 tap(t,'com.rehab2:id/btnGuidePrevious');t=save('guide-previous-'+name)
 assert any(n.get('text','').startswith('1 / ') for n in t.iter('node'))
 if node(t,'com.rehab2:id/btnGuideShowSetting') is not None:
  tap(t,'com.rehab2:id/btnGuideShowSetting')
 else:tap(t,'ZAPRI VODIČ')
 assert node(save('guide-return-'+name),'com.rehab2:id/btnSettingsGuide') is not None
 assert node(save('guide-dialog-closed-'+name),'ZAPRI VODIČ') is None

def invitation_handoff():
 invite='novarehab://pair?invite='+'a'*64+'.'+'b'*48
 adb('shell','am','instrument','-w','-e','clipboard',invite,'com.novarehab.ui850/.DumpInstrumentation')
 restart();assert node(save('existing-profile-ignores-clipboard'),'com.rehab2:id/txtStatusSpeed') is not None
 checks.append('Existing patient profile is not redirected by a clipboard invitation')
 # Disposable CI emulator only, guarded above. Never on a physical tablet.
 adb('shell','am','force-stop',pkg);adb('shell','pm','clear',pkg)
 adb('shell','am','instrument','-w','-e','clipboard',invite,'com.novarehab.ui850/.DumpInstrumentation')
 restart();time.sleep(3)
 t=save('fresh-install-invitation-handoff');assert node(t,'POVEŽI') is not None
 assert any('Osebno povabilo je pripravljeno' in n.get('text','') for n in t.iter('node'))
 checks.append('Fresh signed install opens copied personal invitation automatically; app network blocked by emulator firewall')

def clinical_ui(active):
 # Synthetic CI profile only. Use the existing PIN UI, never a production bypass.
 t=save('clinical-entry');n=node(t,'com.rehab2:id/txtStatusSpeed');assert n is not None
 x1,y1,x2,y2=map(int,re.findall(r'\d+',n.get('bounds')));x=(x1+x2)//2;y=(y1+y2)//2
 shell(f'input swipe {x} {y} {x} {y} 1300');time.sleep(1);pin('0416')
 tap(seek('com.rehab2:id/btnSettingsHubPatient'),'com.rehab2:id/btnSettingsHubPatient')
 tap(seek('com.rehab2:id/btnTherapyRecords'),'com.rehab2:id/btnTherapyRecords');pin('0416')
 sl=json.loads(Path('app/src/main/assets/localization/sl.json').read_text())
 tap(seek(sl['therapy.add']),sl['therapy.add'])
 tap(seek(sl['therapy.start']),sl['therapy.start']);tap(save('clinical-start-date'),'android:id/button1')
 tap(save('clinical-plan'),'android:id/button1')
 tap(seek('ZAČNI OBISK'),'ZAČNI OBISK')
 assert node(save('clinical-session-running'),'KONČAJ OBISK') is not None
 assert node(save('clinical-no-double-start'),'ZAČNI OBISK') is None
 tap(seek('KONČAJ OBISK'),'KONČAJ OBISK')
 t=save('clinical-note-entry');tap(t,sl['patient.eventField.notes']);enter('CI_ONLY_PRIVATE_NOTE');hide_keyboard();tap(save('clinical-note'),'android:id/button1')
 tap(seek(sl['therapy.edit']),sl['therapy.edit']);tap(seek(sl['therapy.end']),sl['therapy.end'])
 tap(save('clinical-end-date'),'android:id/button1');tap(save('clinical-complete-source'),'android:id/button1')
 tap(seek(sl['ui.report']),sl['ui.report'])
 t=save('clinical-report-review');assert 'CI_ONLY_PRIVATE_NOTE' not in ET.tostring(t,encoding='unicode')
 assert node(t,'PREGLEJ PDF') is not None and node(t,'IZVOZI CSV') is not None
 tap(t,'PREGLEJ PDF');tap(save('clinical-pdf-preview'),'SHRANI PDF');t=save('clinical-saf-pdf')
 assert any(n.get('package','').endswith('.documentsui') for n in t.iter('node'))
 tap(t,'android:id/button1');time.sleep(2)
 pdf=shell('ls /sdcard/Download/REHAB.pdf').strip();assert pdf.endswith('.pdf')
 adb('pull',pdf,str(out/'synthetic-clinical-report.pdf'))
 assert (out/'synthetic-clinical-report.pdf').read_bytes().startswith(b'%PDF-')
 tap(save('clinical-preview-return'),'NAZAJ')
 tap(seek(sl['ui.report']),sl['ui.report'])
 tap(save('clinical-csv-review'),'IZVOZI CSV');tap(save('clinical-saf-csv'),'android:id/button1');time.sleep(2)
 csv=shell('cat /sdcard/Download/REHAB-therapy-course.csv')
 assert '#REHAB_THERAPY_COURSE' in csv and 'record_number' in csv and 'CI_ONLY_PRIVATE_NOTE' not in csv
 import csv as csv_reader,io
 rows=list(csv_reader.reader(io.StringIO(csv),delimiter=';'));row=dict(zip(rows[1],rows[3]))
 assert row['completed_visits']=='1' and int(row['known_actual_ms'])>0 and row['unknown_durations']=='0' and row['end_date'],row
 tap(seek('VSA OBDOBJA'),'VSA OBDOBJA');tap(seek('PACIENT'),'PACIENT')
 tap(seek('ARHIVIRAJ PACIENTA'),'ARHIVIRAJ PACIENTA')
 assert node(seek('PONOVNO AKTIVIRAJ PACIENTA'),'PONOVNO AKTIVIRAJ PACIENTA') is not None
 tap(seek('PONOVNO AKTIVIRAJ PACIENTA'),'PONOVNO AKTIVIRAJ PACIENTA')
 tap(seek('ŠIFRIRANA KOPIJA TERAPEVTSKIH ZAPISOV'),'ŠIFRIRANA KOPIJA TERAPEVTSKIH ZAPISOV')
 pin('ci-only-password-1234');time.sleep(3)
 tap(save('clinical-encrypted-saf'),'android:id/button1');time.sleep(2)
 adb('pull','/sdcard/Download/REHAB-terapija.rhb',str(out/'synthetic-clinical-backup.rhb'))
 encrypted=(out/'synthetic-clinical-backup.rhb').read_bytes()
 assert encrypted[:4]==b'RHBK' and b'CI_ONLY_PRIVATE_NOTE' not in encrypted
 for password,success in [('wrong-password-1234',False),('ci-only-password-1234',True)]:
  tap(seek('OBNOVI TERAPEVTSKE ZAPISE TEGA PACIENTA'),'OBNOVI TERAPEVTSKE ZAPISE TEGA PACIENTA')
  pin(password)
  t=seek('REHAB-terapija.rhb')
  # DocumentsUI grid tiles have separate preview/nameplate hit targets.
  # Use its visible list control, then tap the containing file row, never Preview.
  if node(t,'List view') is not None:
   tap(t,'List view');t=seek('REHAB-terapija.rhb')
  parents={child:parent for parent in t.iter() for child in parent}
  row=node(t,'REHAB-terapija.rhb')
  while row is not None and not parents.get(row,ET.Element('missing')).get('resource-id','').endswith(':id/dir_list'):
   row=parents.get(row)
  assert row is not None,'Missing DocumentsUI file row'
  x1,y1,x2,y2=map(int,re.findall(r'\d+',row.get('bounds')))
  click=adb('shell','am','instrument','-w','-e','documentTap',f'{(x1+x2)//2},{(y1+y2)//2}','com.novarehab.ui850/.DumpInstrumentation')
  assert 'documentTap=PASS' in click,click
  expected='Terapevtski zapisi so obnovljeni.' if success else 'Dejanje ni uspelo.'
  deadline=time.monotonic()+30
  while True:
   t=save('clinical-restored-'+str(success));text=ET.tostring(t,encoding='unicode')
   if expected in text:break
   assert time.monotonic()<deadline,('Restore did not complete',expected)
   time.sleep(1)
 tap(seek('OBDOBJA IN OBISKI'),'OBDOBJA IN OBISKI')
 assert any(sl['therapy.type.other'].upper() in n.get('text','').upper() for n in save('clinical-history-retained').iter('node'))
 assert shell(f'cat {data}/no_backup/aac-patients/active.properties')==active
 checks.append('Protected clinical UI: plan, measured session, private note, complete period, reviewed PDF/CSV SAF exports, encrypted SAF backup, wrong password rejected, valid restore, archive/reactivate with retained history and unchanged communicator UUID')
 restart()

try:
 adb('root');adb('wait-for-device');adb('install','-r','build/ui850/baseline/rehab-release.apk');adb('install','-r','build/ui850/inspector/inspector.apk')
 # Pairing auto-starts for a personal link. Block this synthetic app's network at
 # the disposable emulator firewall rather than ever contacting a live backend.
 uid=re.search(r'userId=(\d+)',shell('dumpsys package '+pkg)).group(1)
 for command in ('iptables','ip6tables'):
  shell(f'{command} -I OUTPUT -m owner --uid-owner {uid} -j REJECT')
 shell('settings put global window_animation_scale 0');shell('settings put global transition_animation_scale 0');shell('input keyevent KEYCODE_WAKEUP');shell('wm dismiss-keyguard')
 baseline_version=re.search(r'versionName=(\S+)',shell('dumpsys package '+pkg)).group(1)
 restart();save('baseline');adb('shell','am','force-stop',pkg)
 root=data+'/no_backup/aac-patients';active=shell(f'cat {root}/active.properties');owner=re.search(r'patientId=(.*)',active).group(1).strip()
 contacts=[dict(iconId='person_dusan',name='CI Contact',group='family',outgoing=True,incoming=False,showSymbols=True)]
 pref=data+'/shared_prefs/aac_calls_v1_'+owner+'.xml'
 push_text(pref,'<map><string name="contacts">'+html.escape(json.dumps(contacts))+'</string></map>')
 marker=root+'/'+owner+'/ci-upgrade-marker.txt';push_text(marker,'synthetic personal file - preserve across update')
 if os.environ.get('VIDEO_UI_SCENARIO')=='s0_backup_reader':
  exec(Path('tests/beta-s0/backup-reader/emulator.py').read_text())
  backup_reader_ui(active,owner,pref,marker)
  raise SystemExit(0)
 if os.environ.get('VIDEO_UI_SCENARIO')=='incident938':
  exec(Path('tests/incident-938/upgrade_ui.py').read_text())
  incident938_upgrade(active,owner,pref,marker)
  raise SystemExit(0)
 if os.environ.get('VIDEO_UI_SCENARIO')=='aac_recovery':
  exec(Path('tests/aac-recovery/upgrade_ui.py').read_text())
  aac_recovery_upgrade(active,owner,pref,marker)
  raise SystemExit(0)
 if os.environ.get('VIDEO_UI_SCENARIO') in ('mirror_settings','mirror_geometry'):
  push_text(data+'/shared_prefs/mirror_'+owner+'.xml','<map><boolean name="photo" value="false"/><boolean name="sound" value="false"/><int name="rear_seconds" value="10"/><int name="idle_seconds" value="0"/></map>')
  push_text(data+'/shared_prefs/modules_'+owner+'.xml','<map><string name="order">mirror,video,gallery,apps,music,learning,games,drawing</string><int name="height" value="80"/><boolean name="gallery" value="false"/><boolean name="music" value="false"/></map>')
 adb('install','-r','build/ui850/candidate/rehab-release.apk');restart();save('upgraded-candidate')
 assert shell(f'cat {root}/active.properties')==active
 assert 'synthetic personal file' in shell('cat '+marker)
 assert 'CI Contact' in shell('cat '+pref);checks.append('Signed upgrade '+baseline_version+' -> candidate preserves synthetic UUID, private file and contact choices')
 tap(save('video-menu-entry'),'com.rehab2:id/btnVideoCalls')
 tap(save('video-menu-contacts'),'CI CONTACT')
 t=save('video-menu-selected');assert node(t,'POKLIČI') is not None
 tap(t,'PREKLIČI');tap(save('video-menu-cancelled'),'NAZAJ')
 assert node(save('video-menu-home'),'com.rehab2:id/txtStatusSpeed') is not None
 assert shell('cat '+pref).find('CI Contact')>=0 and shell(f'cat {root}/active.properties')==active
 checks.append('Existing bottom VIDEO opens permitted contacts, call/cancel selection and returns home without moving grid or modifying profile')
 images=adb('shell','am','instrument','-w','-e','imageTest','true','com.novarehab.ui850/.DumpInstrumentation')
 (out/'image-transport.txt').write_text(images)
 assert 'imageTest=PASS:' in images,images
 checks.append('Installed APK Android codecs: eight EXIF orientations, >2 MiB source immutable, transport bounds, metadata stripped, invalid input rejected')
 if os.environ.get('VIDEO_UI_SCENARIO')=='design_surfaces':
  exec(Path('tests/package-fg/design_surfaces_ui.py').read_text())
  design_surfaces_ui(active)
  (out/'checks.json').write_text(json.dumps({'passed':checks,'scope':'P3 gallery, recovery and call diagnostics presentation; synthetic emulator, screenshots require visual review; no physical or live call claim'},indent=2))
  raise SystemExit(0)
 if os.environ.get('VIDEO_UI_SCENARIO') in ('design_modules','design_modules_middle'):
  exec(Path('tests/package-fg/design_modules_ui.py').read_text())
  design_modules_ui(active,('1.3','1.45') if os.environ.get('VIDEO_UI_SCENARIO')=='design_modules_middle' else ('1.0','2.0'))
  (out/'checks.json').write_text(json.dumps({'passed':checks,'scope':'P3 radio and module presentation; visual review separate'},indent=2))
  raise SystemExit(0)
 if os.environ.get('VIDEO_UI_SCENARIO')=='design_system':
  exec(Path('tests/package-fg/design_system_ui.py').read_text())
  design_system_ui(active)
  (out/'checks.json').write_text(json.dumps({'passed':checks,'scope':'initial design system and speech timing; full P3 acceptance still required'},indent=2))
  raise SystemExit(0)
 if os.environ.get('VIDEO_UI_SCENARIO')=='mirror_geometry':
  exec(Path('tests/package-cd/mirror_geometry_ui.py').read_text())
  mirror_geometry_ui(active)
  (out/'checks.json').write_text(json.dumps({'passed':checks,'scope':'signed mirror preview and photo geometry; synthetic emulator/inspector only, physical scene separately required'},indent=2))
  raise SystemExit(0)
 if os.environ.get('VIDEO_UI_SCENARIO')=='settings_storage':
  storage=adb('shell','am','instrument','-w','-e','orientationStorageTest','true','com.novarehab.ui850/.DumpInstrumentation')
  (out/'orientation-storage.txt').write_text(storage)
  assert 'orientationStorageTest=PASS installed APK:' in storage,storage
  checks.append('Actual signed APK: orientation read preserves corrupt, oversized, missing and legacy sources; bounded atomic writes, Unicode/extensions and interrupted-write recovery; synthetic inspector UID only')
  (out/'checks.json').write_text(json.dumps({'passed':checks,'scope':'signed upgrade and orientation storage failure regression; synthetic emulator and inspector sandbox only'},indent=2))
  raise SystemExit(0)
 if os.environ.get('VIDEO_UI_SCENARIO')=='call_speech':
  speech=adb('shell','am','instrument','-w','-e','callSpeechTest','true','com.novarehab.ui850/.DumpInstrumentation')
  (out/'call-speech-test.txt').write_text(speech)
  assert 'callSpeechTest=PASS:' in speech,speech
  checks.append('Actual signed APK speech renderer, four language pairs with distinct synthetic cached audio, original fallback, stale/cancelled delivery and profile guard; no human voice or real call claimed')
  (out/'checks.json').write_text(json.dumps({'passed':checks,'scope':'focused signed Android speech renderer and upgrade; synthetic inspector sandbox only'},indent=2))
  raise SystemExit(0)
 if os.environ.get('VIDEO_UI_SCENARIO')=='settings_review':
  exec(Path('tests/package-fg/settings_review_ui.py').read_text())
  settings_review_ui(active)
  (out/'checks.json').write_text(json.dumps({'passed':checks,'scope':'signed atomic review, explicit UI confirmation, resume and PDF; synthetic emulator only'},indent=2))
  raise SystemExit(0)
 if os.environ.get('VIDEO_UI_SCENARIO')=='mirror_settings':
  exec(Path('tests/package-fg/mirror_settings_ui.py').read_text())
  mirror_settings_ui(active)
  exec(Path('tests/package-fg/module_settings_ui.py').read_text())
  module_settings_ui(active)
  (out/'checks.json').write_text(json.dumps({'passed':checks,'scope':'signed mirror preference migration and existing PIN route; synthetic emulator only'},indent=2))
  raise SystemExit(0)
 if os.environ.get('VIDEO_UI_SCENARIO') in ('design_learning_small','design_learning_large'):
  exec(Path('tests/package-fg/design_learning_ui.py').read_text())
  design_learning_ui(active,('1.0','1.3') if os.environ['VIDEO_UI_SCENARIO']=='design_learning_small' else ('1.45','2.0'))
  (out/'checks.json').write_text(json.dumps({'passed':checks,'scope':'actual learning/help/completion presentation; synthetic emulator only'},indent=2))
  raise SystemExit(0)
 if os.environ.get('VIDEO_UI_SCENARIO')=='design_learning_variants':
  exec(Path('tests/package-fg/design_learning_variants.py').read_text())
  design_learning_variants(active)
  (out/'checks.json').write_text(json.dumps({'passed':checks,'scope':'remaining learning presentation; synthetic emulator only'},indent=2))
  raise SystemExit(0)
 if os.environ.get('VIDEO_UI_SCENARIO')=='design_reports':
  exec(Path('tests/package-fg/design_reports_ui.py').read_text())
  design_reports_ui(active)
  (out/'checks.json').write_text(json.dumps({'passed':checks,'scope':'therapist and document presentation; synthetic emulator only'},indent=2))
  raise SystemExit(0)
 if os.environ.get('VIDEO_UI_SCENARIO') in ('beta_s0','s0_storage_access'):
  probe=adb('shell','am','instrument','-w','-e','s0SafetyTest','true','com.novarehab.ui850/.DumpInstrumentation')
  (out/'beta-s0-android.txt').write_text(probe)
  assert 's0SafetyTest=PASS' in probe,probe
  ota=adb('shell','am','instrument','-w','-e','otaSafetyTest','true','com.novarehab.ui850/.DumpInstrumentation')
  (out/'beta-s0-ota.txt').write_text(ota)
  assert 'otaSafetyTest=PASS' in ota,ota
  checks.append(ota.strip())
  checks.append(probe.strip())
  auth_ui()
  if os.environ.get('VIDEO_UI_SCENARIO')=='beta_s0':
   exec(Path('tests/beta-s0/help_ui.py').read_text())
   help_ui()
  exec(Path('tests/beta-s0/recovery_help_ui.py').read_text())
  recovery_help_ui()
  (out/'checks.json').write_text(json.dumps({'passed':checks,'scope':'guarded editor and 100 fixed-order repetitions; synthetic inspector UID only'},indent=2))
  raise SystemExit(0)
 if os.environ.get('VIDEO_UI_SCENARIO')=='soca_collection':
  probe=adb('shell','am','instrument','-w','-e','socaCollectionTest','true','com.novarehab.ui850/.DumpInstrumentation')
  (out/'soca-collection-android.txt').write_text(probe)
  assert 'socaCollectionTest=PASS' in probe,probe
  checks.append(probe.strip())
  (out/'checks.json').write_text(json.dumps({'passed':checks,'scope':'installed APK collection import; synthetic inspector UID only'},indent=2))
  raise SystemExit(0)
 if os.environ.get('VIDEO_UI_SCENARIO')=='legacy_routes':
  exec(Path('tests/aac-recovery/legacy_routes_ui.py').read_text())
  legacy_routes_ui(active)
  (out/'checks.json').write_text(json.dumps({'passed':checks,'scope':'reviewed route activation and rollback; isolated synthetic profiles only'},indent=2))
  raise SystemExit(0)
 if os.environ.get('VIDEO_UI_SCENARIO') in ('design_calls_small','design_calls_large'):
  exec(Path('tests/package-fg/design_calls_ui.py').read_text())
  design_calls_ui(active,os.environ['VIDEO_UI_SCENARIO']=='design_calls_small')
  (out/'checks.json').write_text(json.dumps({'passed':checks,'scope':'isolated installed incoming/WebView presentation only; no real-call or media-quality claim'},indent=2))
  raise SystemExit(0)
 if os.environ.get('VIDEO_UI_SCENARIO') in ('design_photos_small','design_photos_large'):
  exec(Path('tests/package-fg/design_photos_ui.py').read_text())
  design_photos_ui(active,('1.0','1.3') if os.environ['VIDEO_UI_SCENARIO']=='design_photos_small' else ('1.45','2.0'))
  (out/'checks.json').write_text(json.dumps({'passed':checks,'scope':'actual photo games, synthetic source only'},indent=2))
  raise SystemExit(0)
 if os.environ.get('VIDEO_UI_SCENARIO')=='design_personal':
  exec(Path('tests/package-fg/design_personal_ui.py').read_text())
  design_personal_ui(active)
  (out/'checks.json').write_text(json.dumps({'passed':checks,'scope':'actual protected long AAC captions; synthetic emulator only'},indent=2))
  raise SystemExit(0)
 if os.environ.get('VIDEO_UI_SCENARIO') in ('design_games_small','design_games_large'):
  exec(Path('tests/package-fg/design_games_ui.py').read_text())
  design_games_ui(active,('1.0','1.3') if os.environ['VIDEO_UI_SCENARIO']=='design_games_small' else ('1.45','2.0'))
  (out/'checks.json').write_text(json.dumps({'passed':checks,'scope':'actual non-photo game presentation; synthetic emulator only'},indent=2))
  raise SystemExit(0)
 if os.environ.get('VIDEO_UI_SCENARIO')=='games':
  exec(Path('tests/package-fg/games_ui.py').read_text())
  games_ui(active)
  (out/'checks.json').write_text(json.dumps({'passed':checks,'scope':'signed games UI, protected configuration, common encrypted persistence; synthetic emulator only'},indent=2))
  raise SystemExit(0)
 if os.environ.get('VIDEO_UI_SCENARIO')=='design_music':
  exec(Path('tests/package-fg/design_music_ui.py').read_text())
  design_music_ui(active)
  (out/'checks.json').write_text(json.dumps({'passed':checks,'scope':'populated music presentation, synthetic emulator only'},indent=2))
  raise SystemExit(0)
 if os.environ.get('VIDEO_UI_SCENARIO')=='music':
  exec(Path('tests/package-fg/music_ui.py').read_text())
  music_ui(active)
  (out/'checks.json').write_text(json.dumps({'passed':checks,'scope':'signed local music and native PCM playback; synthetic emulator only'},indent=2))
  raise SystemExit(0)
 if os.environ.get('VIDEO_UI_SCENARIO')=='design_drawing':
  exec(Path('tests/package-fg/design_drawing_ui.py').read_text())
  design_drawing_ui(active)
  (out/'checks.json').write_text(json.dumps({'passed':checks,'scope':'drawing presentation matrix, synthetic emulator only'},indent=2))
  raise SystemExit(0)
 if os.environ.get('VIDEO_UI_SCENARIO')=='drawing':
  exec(Path('tests/package-fg/drawing_ui.py').read_text())
  drawing_ui(active)
  (out/'checks.json').write_text(json.dumps({'passed':checks,'scope':'signed drawing UI and shared encrypted persistence; synthetic emulator only'},indent=2))
  raise SystemExit(0)
 if os.environ.get('VIDEO_UI_SCENARIO') in ('phone_home','design_phone'):
  exec(Path('tests/package-fg/phone_home_ui.py').read_text())
  phone_home_ui(('1.0','1.3','1.45','2.0') if os.environ.get('VIDEO_UI_SCENARIO')=='design_phone' else ('1.3',))
  (out/'checks.json').write_text(json.dumps({'passed':checks,'scope':'focused signed phone home; no real pairing or media call'},indent=2))
  raise SystemExit(0)
 if os.environ.get('VIDEO_UI_SCENARIO') in ('package_cd','package_e','package_fg'):
  database=adb('shell','am','instrument','-w','-e','databaseTest','true','com.novarehab.ui850/.DumpInstrumentation')
  (out/'database-test.txt').write_text(database)
  assert 'databaseTest=PASS:' in database,database
  checks.append('Installed APK real Android Keystore and SQLite transactions, encrypted payload, reopen, profile isolation, conflict rejection, idempotent restore')
  shell('pm grant com.rehab2 android.permission.CAMERA')
  restart();before_grid=node(save('mirror-before'),'com.rehab2:id/mainAacGridContainer')
  positions=[(n.get('resource-id'),n.get('text')) for n in before_grid.iter('node')]
  tap(save('mirror-open'),'com.rehab2:id/btnMirror');time.sleep(3)
  mirror=save('mirror-front');assert node(mirror,'↻ KAMERA').get('enabled')=='true'
  assert node(mirror,'com.rehab2:id/volumeSeek') is not None or node(mirror,'com.rehab2:id/radioAndStatusHeader') is not None
  tap(mirror,'↻ KAMERA');time.sleep(2);assert node(save('mirror-back'),'↻ KAMERA').get('enabled')=='true'
  tap(save('mirror-capture'),'● FOTOGRAFIJA');time.sleep(2);assert node(save('mirror-saved'),'● FOTOGRAFIJA').get('enabled')=='true'
  photos=shell(f'find {data}/no_backup/patient-gallery/{owner} -type f').splitlines();assert len(photos)==1
  tap(save('mirror-exit'),'◀ NAZAJ');after_grid=node(save('mirror-restored'),'com.rehab2:id/mainAacGridContainer')
  assert positions==[(n.get('resource-id'),n.get('text')) for n in after_grid.iter('node')]
  checks.append('Emulator front/rear mirror, preserved header, private photograph, immediate return with unchanged grid identities and text')
  tap(save('language-picker-entry'),'com.rehab2:id/txtStatusLanguageFlag');tap(save('language-picker-uk'),'UA')
  assert node(save('modules-uk-immediate'),'com.rehab2:id/btnMirror').get('text')=='ДЗЕРКАЛО'
  tap(save('mirror-uk-open'),'com.rehab2:id/btnMirror');time.sleep(2)
  t=save('mirror-uk-controls')
  assert all(node(t,label) is not None for label in ['◀ НАЗАД','● ФОТО','↻ КАМЕРА'])
  tap(t,'◀ НАЗАД')
  tap(save('language-picker-return'),'com.rehab2:id/txtStatusLanguageFlag');tap(save('language-picker-sl'),'SI')
  assert node(save('modules-sl-immediate'),'com.rehab2:id/btnMirror').get('text')=='OGLEDALO'
  checks.append('SL/UK flag changes bottom module labels immediately; mirror controls shown in Ukrainian; return to Slovenian')
  shell('pm revoke com.rehab2 android.permission.CAMERA');restart();tap(save('mirror-denied'),'com.rehab2:id/btnMirror');time.sleep(1)
  shell('input keyevent KEYCODE_BACK');assert node(save('mirror-permission-cancel'),'com.rehab2:id/mainAacGridContainer') is not None
  checks.append('Camera permission cancellation leaves communicator available')
  clinical_ui(active)
  if os.environ.get('VIDEO_UI_SCENARIO') in ('package_e','package_fg'):
   exec(Path('tests/package-e/learning_ui.py').read_text())
   learning_ui(active)
  if os.environ.get('VIDEO_UI_SCENARIO')=='package_fg':
   exec(Path('tests/package-fg/localization_ui.py').read_text())
   localization_ui(active)
  invitation_handoff()
  (out/'checks.json').write_text(json.dumps({'passed':checks,'notTested':['physical mirror image quality','100 physical cycles','incoming call during mirror','physical removable SD and full patient backup']},indent=2))
  raise SystemExit(0)
 if os.environ.get('VIDEO_UI_SCENARIO')=='localization':
  exec(Path('tests/package-fg/localization_ui.py').read_text())
  localization_ui(active)
  (out/'checks.json').write_text(json.dumps({'passed':checks,'scope':'focused localization, signed upgrade and image codecs; clinical, learning, mirror and call UI not rerun'},indent=2))
  raise SystemExit(0)
 if os.environ.get('VIDEO_UI_SCENARIO')=='handoff':
  invitation_handoff()
  (out/'checks.json').write_text(json.dumps({'passed':checks,'scope':'focused handoff regression; other UI scenarios not rerun'},indent=2))
  raise SystemExit(0)
 tree=call_settings(True);assert node(tree,'VIDEO KLICI') is not None
 tap(seek('DIAGNOSTIKA KLICEV'),'DIAGNOSTIKA KLICEV');t=save('call-diagnostics')
 assert node(t,'KOPIRAJ DIAGNOSTIKO') is not None and node(t,'IZVOZI DIAGNOSTIKO') is not None
 assert any('Dovoljenje za zvočne nastavitve: Dovoljeno' in n.get('text','') for n in t.iter('node'))
 tap(t,'KOPIRAJ DIAGNOSTIKO');shell('input keyevent KEYCODE_BACK');time.sleep(1)
 checks.append('Call diagnostics opens with version, network, granted audio routing permission and copy/export controls')
 checks.append('Real UI: settings -> advanced PIN -> visible video calls button -> admin PIN -> call settings')
 # Read-only help must neither create a contact nor trigger an invitation or save a setting.
 contacts_before=shell('cat '+pref);owner_before=shell(f'cat {root}/active.properties')
 guide('calls');assert shell('cat '+pref)==contacts_before
 shell('input keyevent KEYCODE_BACK');time.sleep(1)
 guide('hub')
 for key in ('Patient','Communicator','Speech','Orientation','Advanced'):
  target='com.rehab2:id/btnSettingsHub'+key;tap(seek(target),target);guide(key.lower())
  shell('input keyevent KEYCODE_BACK');time.sleep(1)
 for key in ('Icons','Backup'):
  target='com.rehab2:id/btnSettingsHub'+key;tap(seek(target),target);guide(key.lower())
  shell('input keyevent KEYCODE_BACK');time.sleep(1)
 assert shell('cat '+pref)==contacts_before
 assert shell(f'cat {root}/active.properties')==owner_before
 # The simplified contact card reaches the real settings, retaining the existing admin gate.
 for _ in range(4): scroll_page(hierarchy()[0],False)
 tap(seek('com.rehab2:id/btnSettingsHubVideoMessages'),'com.rehab2:id/btnSettingsHubVideoMessages')
 assert node(save('contact-card-pin'),'android:id/button1') is not None;pin('0416')
 assert node(save('contact-card-destination'),'VIDEO KLICI') is not None
 checks.append('Guides on hub, five main sections, icons, backup and calls navigate read-only; patient/contact preserved; contact card retains PIN gate')
 label='SAMODEJNI PREPIS KLICA'
 t=seek(label);assert node(t,label).get('checked')=='true'
 tap(t,label);assert node(save('transcription-off'),label).get('checked')=='false'
 adb('install','-r','build/ui850/candidate/rehab-release.apk')
 restart();call_settings();assert node(seek(label),label).get('checked')=='false'
 tap(seek(label),label);restart();call_settings();assert node(seek(label),label).get('checked')=='true'
 checks.append('Patient transcription defaults on; caregiver opt-out survives reinstall and restart; opt-in persists across restart')

 for grid in (3,4,5,6):
  if grid!=3:restart();call_settings()
  # Update only synthetic grid preference while stopped, then navigate normally.
  adb('shell','am','force-stop',pkg)
  push_text(data+'/shared_prefs/aac_grid_settings.xml',f'<map><int name="aac_grid_size" value="{grid}" /></map>')
  restart();call_settings()
  tap(seek('PREDOGLED KLICNE MREŽE'),'PREDOGLED KLICNE MREŽE');time.sleep(2)
  t=save('preview-'+str(grid));container=node(t,'com.rehab2:id/mainAacGridContainer');assert container is not None
  rows=list(container);assert len(rows)==grid,(grid,len(rows))
  assert all(len(list(row))==grid for row in rows),(grid,'columns')
  assert node(t,'KONČAJ PREDOGLED / ЗАВЕРШИТИ ПЕРЕГЛЯД') is not None
  tap(t,'KONČAJ PREDOGLED / ЗАВЕРШИТИ ПЕРЕГЛЯД');assert node(save('restored-'+str(grid)),'com.rehab2:id/txtStatusSpeed') is not None
  checks.append(f'{grid}x{grid} preview retains all rows and columns; exit restores status header')
 restart();call_settings();tap(seek('PREDOGLED IZBIRE KONTAKTA'),'PREDOGLED IZBIRE KONTAKTA')
 tap(save('contacts'),'CI CONTACT');t=save('selected-contact');assert node(t,'POKLIČI') is not None;assert node(t,'PREKLIČI') is not None
 checks.append('Permitted synthetic contact has separate call/cancel selection screen')
 invitation_handoff()
 (out/'checks.json').write_text(json.dumps({'passed':checks,'notTested':['physical tablet','mobile networks','real voices','incoming background calls']},indent=2))
except Exception as e:
 (out/'failure.txt').write_text(repr(e));raise
finally:
 (out/'completed-checks.json').write_text(json.dumps(checks,indent=2))
 (out/'logcat.txt').write_text(adb('logcat','-d',check=False))

