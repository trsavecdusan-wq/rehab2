def recovery946(active,contacts_path,contacts_before):
 assert os.environ.get('GITHUB_ACTIONS')=='true' and shell('getprop ro.kernel.qemu').strip()=='1'
 probe='com.rehab2.incidentprobe/com.rehab2.incidentprobe.IncidentInstrumentation'
 # Three real Java process crashes in the PROBE UID, using the signed app's guard.
 # No production hook capable of crashing or modifying the patient's app is added.
 for count in range(1,4):
  result=adb('shell','am','instrument','-w','-e','recovery','crash',probe)
  (out/('recovery-probe-crash-'+str(count)+'.txt')).write_text(result)
  result=adb('shell','am','instrument','-w','-e','recovery','inspect',probe)
  (out/('recovery-probe-state-'+str(count)+'.txt')).write_text(result)
  assert '"consecutiveFailures": '+str(count) in result,result
  assert 'needed='+str(count>=3).lower() in result,result
  assert 'synthetic-secret-never-export' not in result,result
 checks.append('Signed startup guard records three real isolated Java crashes, enters recovery only at threshold and never exports exception message')
 recovery=data+'/shared_prefs/startup_recovery_946.xml'
 version_code=int(re.search(r'versionCode=(\d+)',shell('dumpsys package '+pkg)).group(1))
 def seed(count,version=version_code):
  adb('shell','am','force-stop',pkg)
  push_text(recovery,'<map><long name="version" value="'+str(version)+'"/><int name="failures" value="'+str(count)+'"/><string name="module">calls</string></map>')
 seed(3)
 restart();t=save('recovery-946-threshold')
 sl=json.loads(Path('app/src/main/assets/localization/sl.json').read_text())
 assert node(t,sl['recovery.title']) is not None
 assert node(t,'com.rehab2:id/txtStatusSpeed') is None
 assert ET.fromstring(shell('cat '+contacts_path)).find("string[@name='contacts']").text==contacts_before
 tap(seek(sl['recovery.retry']),sl['recovery.retry'])
 # Wrong PIN cannot reset the gate or launch the communicator.
 pin('0000');assert node(save('recovery-946-wrong-pin'),'com.rehab2:id/txtStatusSpeed') is None
 assert ET.fromstring(shell('cat '+recovery)).find("int[@name='failures']").get('value')=='3'
 # Back first hides the keyboard; explicitly cancel the still-open PIN dialog.
 tap(save('recovery-946-cancel-wrong-pin'),'android:id/button2')
 tap(seek(sl['recovery.isolate']),sl['recovery.isolate']);pin('0416')
 tap(save('recovery-946-isolate-confirm'),'android:id/button1')
 time.sleep(5);assert node(save('recovery-946-isolated-home'),'com.rehab2:id/txtStatusSpeed') is not None
 assert ET.fromstring(shell('cat '+recovery)).find("boolean[@name='optional_isolated']").get('value')=='true'
 assert ET.fromstring(shell('cat '+contacts_path)).find("string[@name='contacts']").text==contacts_before
 assert shell(f'cat {root}/active.properties')==active
 checks.append('Actual recovery UI requires caregiver PIN; wrong PIN does not reset gate; controlled optional isolation starts communicator and retains contacts, permissions and UUID')
 seed(2)
 restart();time.sleep(5);assert node(save('recovery-946-healthy-reset'),'com.rehab2:id/txtStatusSpeed') is not None
 assert ET.fromstring(shell('cat '+recovery)).find("int[@name='failures']").get('value')=='0'
 seed(3,11132)
 restart();time.sleep(5);assert node(save('recovery-946-new-version'),'com.rehab2:id/txtStatusSpeed') is not None
 checks.append('Healthy foreground resets consecutive failures; failures in old installed version allow the newer signed repair a normal startup')
