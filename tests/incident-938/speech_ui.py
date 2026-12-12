def speech948_ui(owner):
 assert os.environ.get('GITHUB_ACTIONS')=='true' and shell('getprop ro.kernel.qemu').strip()=='1'
 sl=json.loads(Path('app/src/main/assets/localization/sl.json').read_text())
 prefs=data+'/shared_prefs/patient_voice_roles.xml'
 def snapshot():
  return shell('if test -f '+prefs+'; then cat '+prefs+'; fi')
 def entry():
  restart();t=save('speech-948-entry');n=node(t,'com.rehab2:id/txtStatusSpeed');assert n is not None
  x1,y1,x2,y2=map(int,re.findall(r'\d+',n.get('bounds')));x=(x1+x2)//2;y=(y1+y2)//2
  shell(f'input swipe {x} {y} {x} {y} 1300');time.sleep(1);pin('0416')
  tap(seek('com.rehab2:id/btnSettingsHubSpeech'),'com.rehab2:id/btnSettingsHubSpeech')
  tap(seek('com.rehab2:id/btnTestSpeechApi'),'com.rehab2:id/btnTestSpeechApi')
 def choose(index,value):
  t=save('speech-948-picker-'+str(index));spinners=[n for n in t.iter('node') if n.get('class')=='android.widget.Spinner']
  assert len(spinners)==3
  x1,y1,x2,y2=map(int,re.findall(r'\d+',spinners[index].get('bounds')))
  shell(f'input tap {(x1+x2)//2} {(y1+y2)//2}')
  tap(seek(value),value)
 before=snapshot();entry()
 choose(0,'echo');choose(1,'0,75 ×');choose(2,'Українська')
 tap(seek(sl['speech.preview']),sl['speech.preview'])
 assert node(save('speech-948-no-key-preview'),sl['speech.previewUnavailable']) is not None
 assert snapshot()==before,'Preview wrote saved patient selection'
 tap(seek('android:id/button2'),'android:id/button2')
 assert snapshot()==before,'Cancel wrote saved patient selection'
 entry();choose(0,'echo');choose(1,'0,75 ×')
 tap(seek('android:id/button1'),'android:id/button1')
 selection=ET.fromstring(snapshot())
 assert selection.find("string[@name='"+owner+".speed']").text=='0.75'
 assert any(n.text=='echo' and n.get('name','').startswith(owner+'.patient.') for n in selection.findall('string'))
 entry();t=save('speech-948-reopened-after-restart')
 assert node(t,'echo') is not None and node(t,'0,75 ×') is not None
 tap(t,'android:id/button2')
 checks.append('Real PIN-protected voice dialog: unsaved preview without service is explicit, Cancel changes no preference, Save works without key, selected voice/rate survive process restart; no listening claim')
 restart()
