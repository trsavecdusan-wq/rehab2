"""Called by existing signed-upgrade harness, guarded to disposable CI emulator only."""
def incident938_upgrade(active,owner,pref,marker):
 assert os.environ.get('GITHUB_ACTIONS')=='true' and shell('getprop ro.kernel.qemu').strip()=='1'
 assert baseline_version=='1.2.938',baseline_version
 sl=json.loads(Path('app/src/main/assets/localization/sl.json').read_text())
 contacts=[dict(iconId='person_dusan',name='CI Contact A',group='family',phone='+386 (31) 123-456',email='',language='sl',outgoing=True,incoming=False,showSymbols=True),
           dict(iconId='friend',name='CI Contact B',group='friends',phone='00380 50 123 4567',email='',language='uk',outgoing=False,incoming=False,showSymbols=True)]
 def seed(value):
  adb('shell','am','force-stop',pkg)
  push_text(pref,'<map><boolean name="enabled" value="true"/><string name="contacts">'+html.escape(value)+'</string></map>')
 def raw_contacts():return ET.fromstring(shell('cat '+pref)).find("string[@name='contacts']").text
 seed(json.dumps(contacts))
 # Network is already blocked by the harness. A missing no_backup credential
 # reproduces the observed startup failure, independent of any remote service.
 assert shell('if test -f '+data+'/no_backup/live-backend.json; then echo EXISTS; else echo ABSENT; fi').strip()=='ABSENT'
 for attempt in range(2):
  previous_crashes=adb('logcat','-b','crash','-d').count('CallPushWork$Companion.history')
  restart()
  deadline=time.monotonic()+30
  while True:
   crash=adb('logcat','-b','crash','-d')
   if crash.count('CallPushWork$Companion.history')>previous_crashes:break
   assert time.monotonic()<deadline,'Baseline did not reproduce a new startup crash'
   time.sleep(1)
  assert 'screen.monitor.caa114206cf8' in crash and 'CallPushWork$Companion.history' in crash,crash
  # WorkManager/push may restart the process after the Activity has crashed.
  # Require a NEW actual crash stack, not absence of any background process.
 checks.append('Actual signed public 938 reproduces missing-backend crash on two consecutive startup attempts with two valid synthetic contacts')
 (out/'baseline-crash.txt').write_text(crash)
 before_contacts=raw_contacts()
 before_marker=shell('cat '+marker)
 adb('install','-r','build/ui850/candidate/rehab-release.apk')
 candidate_version=re.search(r'versionName=(\S+)',shell('dumpsys package '+pkg)).group(1)
 adb('install','-r','build/incident-938-probe/probe.apk')
 probe=adb('shell','am','instrument','-w','com.rehab2.incidentprobe/com.rehab2.incidentprobe.IncidentInstrumentation')
 (out/'isolated-startup-contact-probe.txt').write_text(probe)
 assert 'result=PASS ' in probe,probe
 checks.append(probe.strip())
 for attempt in range(5):
  restart();assert node(save('repaired-start-'+str(attempt)),'com.rehab2:id/txtStatusSpeed') is not None
  assert raw_contacts()==before_contacts
  assert shell(f'cat {root}/active.properties')==active
  assert shell('cat '+marker)==before_marker
 checks.append('Signed in-place 938 -> '+candidate_version+' upgrade and five force-stop/restart cycles preserve UUID, both phone contacts, permissions and private marker; communicator opens without credentials')
 call_settings()
 assert node(save('backend-not-configured'),sl['call.backendUnavailable']) is not None
 tap(seek(sl['call.background']),sl['call.background'])
 assert 'CallSettingsActivity' in shell('dumpsys activity activities')
 assert raw_contacts()==before_contacts
 checks.append('PIN-gated call settings show localized backend problem; notification setup does not crash or alter contacts')
 # Corruption only in the disposable emulator, never in the patient's profile.
 for i,value in enumerate(['{broken',json.dumps([contacts[0],contacts[0],contacts[1]])]):
  seed(value);restart();assert node(save('corrupt-contacts-home-'+str(i)),'com.rehab2:id/txtStatusSpeed') is not None
  call_settings();assert node(seek(sl['call.contactsPreserved']),sl['call.contactsPreserved']) is not None
  assert raw_contacts()==value,'Damaged original was replaced'
 checks.append('Malformed JSON and duplicate identities leave communicator/settings accessible and preserve the exact damaged original')
 seed(before_contacts);restart()
 assert raw_contacts()==before_contacts
 # A real emulator reboot, distinct from an app process restart.
 adb('reboot');adb('wait-for-device')
 deadline=time.monotonic()+80
 while shell('getprop sys.boot_completed').strip()!='1':
  assert time.monotonic()<deadline,'Emulator reboot timeout'
  time.sleep(2)
 adb('root');adb('wait-for-device')
 shell('input keyevent KEYCODE_WAKEUP');shell('wm dismiss-keyguard')
 restart();assert node(save('repaired-after-reboot'),'com.rehab2:id/txtStatusSpeed') is not None
 assert raw_contacts()==before_contacts and shell(f'cat {root}/active.properties')==active
 checks.append('Reboot preserves contacts/UUID and communicator startup without backend')
 if int(candidate_version.split('.')[-1])>=946:
  exec(Path('tests/incident-938/recovery_ui.py').read_text(),globals())
  recovery946(active,pref,before_contacts)
 if int(candidate_version.split('.')[-1])>=948:
  probe='com.rehab2.incidentprobe/com.rehab2.incidentprobe.IncidentInstrumentation'
  result=adb('shell','am','instrument','-w','-e','speech','test',probe)
  (out/'speech-948-probe.txt').write_text(result)
  assert 'INSTRUMENTATION_RESULT: speech=PASS ' in result,result
  result=adb('shell','am','instrument','-w','-e','speech','inspect',probe)
  (out/'speech-948-persistence.txt').write_text(result)
  assert 'PASS persisted' in result,result
  checks.append('Isolated actual Android preference/coordinator/cache tests: two roles, three rates, SL/UK, no-key save, strict legacy separation, no A-B-A stale selection and process restart persistence; synthetic codec fixture only')
  # Synthetic PCM is sufficient for event ordering; never upload patient speech to CI.
  import wave
  fixture=out/'synthetic-gate-fixture.wav'
  with wave.open(str(fixture),'wb') as w:
   w.setnchannels(1);w.setsampwidth(2);w.setframerate(8000);w.writeframes(bytes(16000))
  target='/sdcard/Android/data/com.rehab2.incidentprobe/files'
  shell('mkdir -p '+target);adb('push',str(fixture),target+'/retained-speech.wav')
  result=adb('shell','am','instrument','-w','-e','speech','race',probe)
  (out/'speech-native-gate-ordering.txt').write_text(result)
  assert 'speechRace=PASS ' in result,result
  checks.append('Real native player gate ordering: stale and duplicate acknowledgements cannot replay; stop releases player; denial recovers; preference change invalidates pending speech. Synthetic silence: no acoustic or microphone claim')
  exec(Path('tests/incident-938/speech_ui.py').read_text(),globals())
  speech948_ui(owner)
 (out/'checks.json').write_text(json.dumps({'passed':checks,'notTested':['physical speech listening','all contact matrix cases','private real-patient database backup']},indent=2))
