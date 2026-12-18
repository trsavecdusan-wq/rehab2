"""Local owner enrollment on a disposable emulator only. No production credential/bypass."""
def authenticate_new_access(tree, requested_value):
 assert os.environ.get('GITHUB_ACTIONS')=='true' and shell('getprop ro.kernel.qemu').strip()=='1'
 packs=[json.loads(Path('app/src/main/assets/localization/'+lang+'.json').read_text()) for lang in ('sl','uk')]
 owner=next((p for p in packs if node(tree,p['security.pin.owner']) is not None),None)
 if owner is None:return False
 if node(tree,owner['security.pin.setupTitle']) is not None:
  # This is the disposable VM's OS lock, not the physical tablets' lock or PIN.
  shell('locksettings set-pin 954267')
  result=shell('locksettings verify --old 954267')
  assert 'verified' in result.lower(), 'Synthetic emulator owner credential did not verify'
  tap(tree,owner['security.pin.owner'])
  deadline=time.monotonic()+25
  while True:
   credential,_=hierarchy()
   fields=[n for n in credential.iter('node') if n.get('class')=='android.widget.EditText' and n.get('package') in ('com.android.settings','com.android.systemui')]
   if fields:break
   assert time.monotonic()<deadline,'Missing Android owner credential prompt'
   time.sleep(.5)
  field=fields[0];x1,y1,x2,y2=map(int,re.findall(r'\d+',field.get('bounds')))
  shell(f'input tap {(x1+x2)//2} {(y1+y2)//2}');enter('954267');shell('input keyevent KEYCODE_ENTER')
  deadline=time.monotonic()+25
  while True:
   form,_=hierarchy()
   if node(form,owner['security.pin.newTitle']) is not None:break
   assert time.monotonic()<deadline,'Owner confirmation did not reach enrollment'
   time.sleep(.5)
  for index in range(2):
   # Numeric IME resizes/repositions the dialog after focusing the first field.
   # Reusing its old second-field coordinates could press CANCEL instead.
   form=save('s0-auth-enrollment-field-'+str(index))
   assert node(form,owner['security.pin.newTitle']) is not None
   fields=[n for n in form.iter('node') if n.get('class')=='android.widget.EditText']
   assert len(fields)==2
   field=fields[index]
   x1,y1,x2,y2=map(int,re.findall(r'\d+',field.get('bounds')))
   shell(f'input tap {(x1+x2)//2} {(y1+y2)//2}');enter('628491')
  hide_keyboard();form=save('s0-auth-enrollment-complete');tap(form,owner['security.pin.save']);time.sleep(3)
  checks.append('New device access requires real Android owner confirmation and repeated personal PIN; emulator synthetic credentials only')
  return True
 # Central admin/advanced gate: both were enrolled above for this synthetic profile.
 fields=[n for n in tree.iter('node') if n.get('class')=='android.widget.EditText']
 assert len(fields)==1
 field=fields[0];x1,y1,x2,y2=map(int,re.findall(r'\d+',field.get('bounds')))
 shell(f'input tap {(x1+x2)//2} {(y1+y2)//2}');enter('628491');hide_keyboard()
 tap(hierarchy()[0],'android:id/button1');time.sleep(3)
 return True

def auth_ui():
 pack=json.loads(Path('app/src/main/assets/localization/sl.json').read_text())
 def open_gate():
  tree=save('s0-auth-home');n=node(tree,'com.rehab2:id/txtStatusSpeed');assert n is not None
  x1,y1,x2,y2=map(int,re.findall(r'\d+',n.get('bounds')));x=(x1+x2)//2;y=(y1+y2)//2
  shell(f'input swipe {x} {y} {x} {y} 1300');return save('s0-auth-gate')
 tree=open_gate();assert node(tree,pack['security.pin.setupTitle']) is not None
 tap(tree,pack['security.pin.cancel']);assert node(save('s0-auth-cancelled'),'com.rehab2:id/txtStatusSpeed') is not None
 tree=open_gate();assert authenticate_new_access(tree,None)
 assert node(save('s0-auth-settings'),'com.rehab2:id/btnSettingsModeAdvanced') is not None
 restart();tree=open_gate()
 assert node(tree,pack['security.pin.setupTitle']) is None
 assert authenticate_new_access(tree,None)
 assert node(save('s0-auth-reopened'),'com.rehab2:id/btnSettingsModeAdvanced') is not None
 tap(seek('com.rehab2:id/btnSettingsModeAdvanced'),'com.rehab2:id/btnSettingsModeAdvanced');pin('synthetic-role')
 assert node(seek('com.rehab2:id/btnSettingsHubAdvanced'),'com.rehab2:id/btnSettingsHubAdvanced') is not None
 save('s0-auth-advanced')
 # Optional banner since 1076. Use only the enrolled synthetic owner and
 # the same settings controls a caregiver uses. No real profile mutation.
 if os.environ.get('VIDEO_UI_SCENARIO')=='beta_s0':
  assert os.environ.get('GITHUB_ACTIONS')=='true' and shell('getprop ro.kernel.qemu').strip()=='1'
  # seek(Advanced) moved down past Patient. The Android tree can retain
  # clipped nodes with a negative bottom, which are not touch targets.
  for _ in range(6):
   t=save("s0-auth-scroll-up")
   patient=node(t,"com.rehab2:id/btnSettingsHubPatient")
   if patient is not None:
    _,top,_,bottom=map(int,re.findall(r'-?\d+',patient.get("bounds")))
    if bottom-top>=80:break
   scroll_page(t,down=False);time.sleep(.6)
  else:raise AssertionError("Patient hub did not scroll into view")
  for label in ('com.rehab2:id/btnSettingsHubPatient','com.rehab2:id/btnPatientPersonalization',pack['screen.personal.38aea7b0f2a5']):
   tap(seek(label),label)
  label=pack['graphics.urgentBar']
  tree=seek(label)
  assert node(tree,label).get('checked')=='false','Expected fresh profile to start without optional banner'
  tap(tree,label)
  assert node(save('s0-banner-enabled'),label).get('checked')=='true'
  checks.append('Optional help banner enabled through authenticated synthetic patient settings')
 restart()
 checks.append('Cancelling owner enrollment preserves communicator; enrolled admin and advanced PIN persist across app restart')
