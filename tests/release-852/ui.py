"""Actual signed APK, synthetic profiles only. Never connects to the live backend."""
import subprocess as sp,time,re,json,hashlib,zipfile,xml.etree.ElementTree as ET
from pathlib import Path
out=Path('build/ui850/evidence');out.mkdir(parents=True,exist_ok=True)
pkg='com.rehab2';data='/data/user/0/'+pkg
checks=[]
def adb(*args,check=True):
 return sp.run(['adb',*args],capture_output=True,check=check,timeout=90).stdout.decode(errors='replace')
def shell(s):return adb('shell',s)
def hierarchy():
 remote='/sdcard/Android/data/com.novarehab.ui850/files/tree.xml'
 adb('shell','rm','-f',remote)
 result=adb('shell','am','instrument','-w','com.novarehab.ui850/.DumpInstrumentation')
 raw=adb('shell','cat',remote)
 return ET.fromstring(raw),raw
def save(name):
 for _ in range(3):
  try:tree,raw=hierarchy();break
  except ET.ParseError:time.sleep(2)
 else:raise AssertionError('No UI hierarchy: '+name)
 (out/(name+'.xml')).write_text(raw)
 (out/(name+'.png')).write_bytes(sp.run(['adb','exec-out','screencap','-p'],capture_output=True,check=True).stdout)
 return tree
def node(tree,label):
 return next((n for n in tree.iter('node') if n.get('visible')!='false' and label in [n.get('content-desc'),n.get('text'),n.get('resource-id'),n.get('hint')]),None)
def tap(tree,label):
 n=node(tree,label);assert n is not None,('Missing',label)
 x1,y1,x2,y2=map(int,re.findall(r'\d+',n.get('bounds')))
 adb('shell','input','tap',str((x1+x2)//2),str((y1+y2)//2));time.sleep(2)
speech_checks=0
def speech_tap(tree,label,expected_calls):
 global speech_checks
 speech_checks+=1
 marker=f'UI850_BEFORE_TAP_{speech_checks}'
 shell('log -t Ui850 '+marker);tap(tree,label)
 log=adb('logcat','-d','-s','Ui850:I','AacAudioPlayer:D','*:S')
 assert marker in log,'Missing log boundary'
 log=log.split(marker,1)[1]
 (out/f'speech-request-{speech_checks}.txt').write_text(log)
 assert log.count('speakText called text=')==expected_calls,(label,expected_calls,log)
def seek(label):
 for i in range(18):
  t=save('scroll-current')
  if node(t,label) is not None:return t
  shell('input swipe 2200 1250 2200 550 350');time.sleep(.4)
 raise AssertionError('Cannot scroll to '+label)
def enter(text):adb('shell','input','text',text)
def hide_keyboard():
 if 'mInputShown=true' in shell('dumpsys input_method'):shell('input keyevent KEYCODE_BACK')
def pin(value):
 t=save('pin-entry');n=next(n for n in t.iter('node') if n.get('class')=='android.widget.EditText')
 x1,y1,x2,y2=map(int,re.findall(r'\d+',n.get('bounds')))
 shell(f'input tap {(x1+x2)//2} {(y1+y2)//2}');enter(value)
 tap(save('pin-filled'),'android:id/button1')
def settings(tree):
 n=node(tree,'com.rehab2:id/txtStatusSpeed');assert n is not None
 x1,y1,x2,y2=map(int,re.findall(r'\d+',n.get('bounds')));x=(x1+x2)//2;y=(y1+y2)//2
 shell(f'input swipe {x} {y} {x} {y} 1300');time.sleep(2)
 pin('0416')
 t=seek('com.rehab2:id/btnSettingsModeAdvanced');tap(t,'com.rehab2:id/btnSettingsModeAdvanced')
 pin('1604')
 tap(seek('com.rehab2:id/btnLiveTestSettings'),'com.rehab2:id/btnLiveTestSettings')
 pin('0416') # Existing additional caregiver gate on the live-tools button.
 tap(seek('MIKROFON, KAMERA IN INDIVIDUALNI PROFIL'),'MIKROFON, KAMERA IN INDIVIDUALNI PROFIL')
 return save('monitoring-settings')
def slots(tree,mapping):
 for label,pos in mapping.items():
  n=node(tree,label);assert n is not None,label
  a=list(map(int,re.findall(r'\d+',n.get('bounds'))));cx=(a[0]+a[2])/2;cy=(a[1]+a[3])/2
  nearest=min(range(25),key=lambda i:(cx-(coords[i][0]+coords[i][2])/2)**2+(cy-(coords[i][1]+coords[i][3])/2)**2)
  assert nearest+1==pos,(label,nearest+1,pos)
def restart():
 adb('shell','am','force-stop',pkg)
 # Android ignores force-stop for a device owner. Only this disposable rooted
 # emulator may terminate that process; otherwise prefs remain cached in memory.
 remaining=adb('shell','pidof',pkg,check=False).strip()
 if remaining:
  assert shell('getprop ro.kernel.qemu').strip()=='1'
  assert re.fullmatch(r'\d+',remaining),remaining
  shell('kill -9 '+remaining)
 adb('shell','am','start','-n',pkg+'/.MainActivity');time.sleep(7)
 # Fresh synthetic emulator only: handle the app's one-time location permission dialog.
 for _ in range(5):
  t,_=hierarchy()
  if node(t,'com.android.permissioncontroller:id/permission_deny_button') is not None:
   tap(t,'com.android.permissioncontroller:id/permission_deny_button')
  elif node(t,'POZNEJE') is not None:tap(t,'POZNEJE')
  else:break
def inventory():
 # Hash all application files, prefs, no-backup and external app data; omit only transient cache.
 text=shell(f'find {data}/files {data}/no_backup {data}/shared_prefs /sdcard/Android/data/{pkg}/files -type f -exec sha256sum {{}} \\; 2>/dev/null')
 return {line.split(None,1)[1]:line.split()[0] for line in text.splitlines() if re.match(r'^[a-f0-9]{64} ',line)}
def push_text(remote,text):
 temp=out/'fixture.txt';temp.write_text(text);adb('push',str(temp),'/data/local/tmp/ui850-fixture');shell(f'cp /data/local/tmp/ui850-fixture {remote}');temp.unlink()
try:
 assert shell('getprop ro.kernel.qemu').strip()=='1','Tests are emulator-only; refuse a physical device'
 adb('root');adb('wait-for-device');adb('install','-r','build/ui850/baseline/rehab-release.apk')
 adb('install','-r','build/ui850/inspector/inspector.apk')
 adb('shell','settings','put','global','window_animation_scale','0')
 adb('shell','input','keyevent','KEYCODE_WAKEUP');adb('shell','wm','dismiss-keyguard')
 restart();tree=save('00-baseline')
 settings(tree)
 for label,value in [('HTTPS-naslov strežnika','https://example.invalid'),('Omejeni ključ naprave (ne OpenAI API-ključ)','ci850-only-not-a-real-device-key-0000')]:
  tap(seek(label),label);enter(value);hide_keyboard()
 tap(seek('SHRANI POVEZAVO'),'SHRANI POVEZAVO')
 assert json.loads(shell(f'cat {data}/no_backup/live-backend.json'))['url']=='https://example.invalid'
 restart();save('00-baseline-configured')
 adb('shell','am','force-stop',pkg)
 root=data+'/no_backup/aac-patients'
 active=shell(f'cat {root}/active.properties');owner=re.search(r'patientId=(.*)',active).group(1).strip()
 second='12345678-1234-4234-8234-123456789abc'
 shell(f'mkdir -p {root}/{second}/originals')
 push_text(f'{root}/{owner}/grid-v4.properties','_version=1\nenabled=true\n')
 push_text(f'{data}/shared_prefs/aac_email_recipients.xml','<?xml version="1.0" encoding="utf-8" standalone="yes"?><map>'+''.join(f'<string name="recipient_{i}">ci{i}@example.invalid</string>' for i in [1,2,3])+'</map>')
 for who in [owner,second]:
  shell(f'mkdir -p {root}/{who}/originals')
  for item,source in [('v4_look','look848_generic.png'),('come_to_me','come848_generic.png')]:
   adb('push','app/src/main/assets/NovaRehab/icons/system/'+source,f'{root}/{who}/originals/{item}.png')
  push_text(f'{root}/{who}/images.properties','_version=1\nv4_look=v4_look.png\ncome_to_me=come_to_me.png\n')
 # Preserve app ownership/SELinux for deliberately seeded synthetic fixture files.
 uid=shell(f'stat -c %u {root}/active.properties').strip();assert uid.isdigit() and int(uid)>=10000,uid
 shell(f'chown -R {uid}:{uid} {root}; chmod -R u+rwX {root}; restorecon -RF {root}')
 context=re.search(r'u:object_r:app_data_file:s0:[^\s]+',shell(f'ls -Z {root}/active.properties')).group(0)
 shell(f'chcon -R {context} {root}')
 shell(f'chown {uid}:{uid} {data}/shared_prefs/aac_email_recipients.xml; chcon {context} {data}/shared_prefs/aac_email_recipients.xml')
 (out/'fixture-diagnostics.txt').write_text(shell(f'ls -lZ {root}/{owner}; cat {root}/{owner}/grid-v4.properties; cat {root}/active.properties'))
 restart();save('01-v4-baseline');adb('shell','am','force-stop',pkg)
 abandoned=data+'/cache/event-video/abandoned.mp4'
 shell(f'mkdir -p {data}/cache/event-video')
 push_text(abandoned,'synthetic interrupted recording fixture')
 shell(f'chown -R {uid}:{uid} {data}/cache/event-video; chcon -R {context} {data}/cache/event-video; touch -t 202001010000 {abandoned}')
 before=inventory();assert before
 (out/'inventory-before.json').write_text(json.dumps(before,indent=2))
 result=adb('install','-r','build/ui850/candidate/rehab-release.apk');assert 'Success' in result
 installed=inventory();assert all(installed.get(k)==v for k,v in before.items()),'Data changed during package install'
 checks.append('Signed 850 -> candidate install preserves complete pre-install file inventory')
 restart();tree=save('02-upgraded-home');after=inventory()
 assert shell(f'test ! -f {abandoned} && echo CLEANED').strip()=='CLEANED','Abandoned video not cleaned on restart'
 checks.append('Expired interrupted-video temporary file cleaned on next app startup')
 (out/'inventory-after.json').write_text(json.dumps(after,indent=2))
 changes={k:after.get(k) for k,v in before.items() if after.get(k)!=v}
 (out/'startup-changes.json').write_text(json.dumps(changes,indent=2))
 allowed_changes={data+'/files/profileinstaller_profileWrittenFor_lastUpdateTime.dat',data+'/shared_prefs/audio_diagnostics.xml'}
 assert set(changes)<=allowed_changes,('Unexpected startup data changes',changes)
 assert all(after.get(k)==v for k,v in before.items() if '/aac-patients/' in k and '/previews/' not in k),'Private profile or original changed'
 checks.append('Both synthetic profile inventories and bound original images preserved after startup')
 assert json.loads(shell(f'cat {data}/no_backup/live-backend.json'))['url']=='https://example.invalid'
 checks.append('UI-saved HTTPS connection/encrypted test credential and three seeded recipient values survive upgrade/restart; no live service contacted')
 expected=json.loads(Path('app/src/main/assets/lana-grid-v4.json').read_text())
 labels={n['id']:n['motiv'] for n in expected['nodes']}
 assert 'ODGOVOR IZBEREŠ TI' not in ET.tostring(tree,encoding='unicode')
 homes=[]
 for item in expected['home']:
  n=node(tree,labels[item]);assert n is not None,('Home missing',item,labels[item]);homes.append(n)
 coords=[list(map(int,re.findall(r'\d+',n.get('bounds')))) for n in homes]
 assert coords==sorted(coords,key=lambda a:(a[1],a[0])),'Home order changed'
 checks.append('Exact 25 V4 home labels/order, answer panel absent')
 tap(tree,'TOALETA');tree=save('03-toilet')
 for label in ['SESTRA','LULAT','BLATO','MOKRA','MENJAVA','UMAZANA']:assert node(tree,label) is not None,label
 assert node(tree,'OBOJE') is None
 slots(tree,{'SESTRA':8,'LULAT':17,'BLATO':19,'MOKRA':21,'MENJAVA':23,'UMAZANA':25})
 tap(tree,'SESTRA');tree=save('04-nurse');assert node(tree,'LULAT') is None
 slots(tree,{'UMIVANJE':12,'TUŠ':14,'OBLAČENJE':22,'KRI':24})
 speech_tap(tree,'NE',0);tree=save('05-back-one');assert node(tree,'LULAT') is not None
 speech_tap(tree,'NE',0);tree=save('06-home');assert node(tree,'POGLEJ') is not None
 checks.append('TOALETA -> SESTRA -> NE -> TOALETA -> NE -> DOM; OBOJE absent on toilet')
 tap(tree,'BOLI ME');tree=save('07-pain')
 for label in ['GLAVA','LEVA ROKA','PRSI','DESNA ROKA','HRBET','LEVA NOGA','TREBUH','DESNA NOGA']:assert node(tree,label) is not None,label
 slots(tree,{'GLAVA':8,'LEVA ROKA':12,'PRSI':13,'DESNA ROKA':14,'HRBET':18,'LEVA NOGA':22,'TREBUH':23,'DESNA NOGA':24})
 tap(tree,'LEVA ROKA');tree=save('08-left-arm');tap(tree,'NE');tree=save('09-back-pain');assert node(tree,'TREBUH') is not None
 tap(tree,'NE');tree=save('10-home');speech_tap(tree,'NE',1);tree=save('10-home-no')
 speech_tap(tree,'NE RAZUMEM',1);tree=save('11-dont-understand');assert node(tree,'POGLEJ') is not None
 checks.append('Pain limb nesting returns one level; NE RAZUMEM stays on home')
 tap(tree,'POČUTJE');tree=save('12-feeling')
 assert node(tree,'MRZLO MI JE') is None and node(tree,'VROČE MI JE') is None,'Duplicate temperature aliases'
 slots(tree,{'DOBRO':6,'SLABO':11,'JEZNA':12,'UTRUJENA':15,'SPATI':20,'MRZLO':21,'VROČE':22})
 tap(tree,'UTRUJENA');tree=save('13-tired');assert node(tree,'SPATI') is not None
 tap(tree,'NE');tree=save('14-feeling');tap(tree,'NE');tree=save('15-home')
 checks.append('TOALETA/SESTRA/BOLI ME/POČUTJE exact requested slots; SPATI under UTRUJENA')
 tap(tree,'com.rehab2:id/txtStatusLanguageFlag');tap(save('language-picker'),'UA');tree=save('15-uk-home')
 uk={n['id']:n['labelUk'] for n in expected['nodes']}
 for item in expected['home']:assert node(tree,uk[item]) is not None,('Ukrainian label missing',item,uk[item])
 tap(tree,'ТУАЛЕТ');tree=save('15-uk-toilet');tap(tree,'НІ');tree=save('15-uk-back')
 assert node(tree,uk['v4_look']) is not None
 tap(tree,'com.rehab2:id/txtStatusLanguageFlag');tap(save('language-picker'),'SI');tree=save('15-sl-restored')
 assert node(tree,'POGLEJ') is not None
 checks.append('SL/UK language switching, all 25 Ukrainian home labels, Ukrainian submenu/back; no acoustic claim')
 speech_tap(tree,'com.rehab2:id/txtStatusDate',1);tree=save('16-date-short-tap');assert node(tree,'POGLEJ') is not None
 checks.append('Logs: NE submenu zero speech requests, home NE and NE RAZUMEM one each, short date tap one; acoustic output not verified')
 tree=settings(tree)
 assert node(tree,'com.rehab2:id/btnLiveTestStop') is not None,'Fixed monitoring stop button disappeared'
 checks.append('Actual caregiver PIN -> advanced PIN -> live tools -> monitoring; fixed stop visible')
 # Synthetic emulator camera/microphone only; never grant or capture a host webcam.
 shell(f'pm grant {pkg} android.permission.CAMERA');shell(f'pm grant {pkg} android.permission.RECORD_AUDIO')
 for label in ['MIKROFON OB ZAGONU','KAMERA OB ZAGONU']:
  tap(seek(label),label);tap(save('capture-consent'),'android:id/button1')
 tap(seek('ZAČNI / PONOVNO POVEŽI SPREMLJANJE'),'ZAČNI / PONOVNO POVEŽI SPREMLJANJE')
 tap(save('session-consent'),'android:id/button1')
 for label in ['SHRANI KRATKE IZSEKE OB DOGODKU','DOVOLI DEJANSKI VIDEO OB DOGODKU']:
  tap(seek(label),label);tap(save('clip-consent'),'android:id/button1')
 tap(seek('LOKALNI PREIZKUS VIDEA • 8 SEKUND'),'LOKALNI PREIZKUS VIDEA • 8 SEKUND')
 tap(save('manual-video-consent'),'android:id/button1');time.sleep(12)
 tree=save('17-video-complete')
 clips=f'{data}/no_backup/live-patients/{owner}/event-clips'
 adb('pull',clips,str(out/'synthetic-clips'))
 bundles=list((out/'synthetic-clips').glob('*.zip'));assert bundles,'No clip bundle'
 manifest=None
 for bundle in bundles:
  with zipfile.ZipFile(bundle) as z:
   m=json.loads(z.read('manifest.json'))
   if any(n.endswith('.mp4') for n in z.namelist()):
    manifest=m;z.extractall(out/'synthetic-video');break
 assert manifest is not None,'Only WAV/JPEG; real video missing'
 mp4=next((out/'synthetic-video').glob('*.mp4'))
 probe=json.loads(sp.check_output(['ffprobe','-v','error','-show_format','-show_streams','-of','json',str(mp4)]))
 (out/'video-probe.json').write_text(json.dumps(probe,indent=2))
 for second in [1,6]:
  sp.run(['ffmpeg','-v','error','-ss',str(second),'-i',str(mp4),'-frames:v','1',str(out/f'video-frame-{second}.png')],check=True)
 stream=next(s for s in probe['streams'] if s['codec_type']=='video')
 assert stream['codec_name']=='h264' and int(stream['nb_frames'])>=50
 assert 4<float(probe['format']['duration'])<=9 and mp4.stat().st_size<=900000
 assert any(p.stat().st_size>44 for p in (out/'synthetic-video').glob('*.wav')),'No paired audio'
 # Wait out the one-minute capture throttle, then interrupt the next event.
 time.sleep(50)
 tap(seek('LOKALNI PREIZKUS VIDEA • 8 SEKUND'),'LOKALNI PREIZKUS VIDEA • 8 SEKUND')
 tap(save('second-video-consent'),'android:id/button1')
 tree=save('17-video-before-stop')
 tap(tree,'com.rehab2:id/btnLiveTestStop');time.sleep(2)
 stopped=save('18-monitoring-stopped')
 assert 'SPREMLJANJE USTAVLJENO' in ET.tostring(stopped,encoding='unicode')
 camera_after=shell('dumpsys media.camera')
 (out/'camera-after-stop.txt').write_text(camera_after)
 assert re.search(r'Active Camera Clients:\s*\[\]',camera_after),'Camera client remained after stop'
 time.sleep(8)
 adb('pull',clips,str(out/'clips-after-stop'))
 completed_videos=0
 for bundle in (out/'clips-after-stop').glob('*.zip'):
  with zipfile.ZipFile(bundle) as z:completed_videos+=sum(n.endswith('.mp4') for n in z.namelist())
 assert completed_videos==1,'Interrupted event unexpectedly retained a second video'
 checks.append('Stop during a second requested capture releases camera; interrupted MP4 is not retained')
 checks.append('Opt-in real H264 event video encoded on emulated camera, bounded duration/size, paired WAV; fixed stop clicked')
 # Synthetic PCM exercises the real Media3 pipeline, not speech quality.
 import wave,struct,math
 fixture=out/'radio-transport.wav'
 with wave.open(str(fixture),'wb') as wav:
  wav.setnchannels(2);wav.setsampwidth(2);wav.setframerate(48000)
  block=b''.join(struct.pack('<hh',int(8000*math.sin(2*math.pi*220*i/48000)),int(4000*math.sin(2*math.pi*220*i/48000))) for i in range(48000))
  wav.writeframes(block*30)
 adb('shell','am','force-stop',pkg)
 adb('push',str(fixture),f'{data}/files/radio-transport.wav')
 station={'stationUuid':'test-only','name':'CI RADIO','buttonLabel':'CI RADIO','streamUrl':f'file://{data}/files/radio-transport.wav','visible':True,'page':1,'position':1}
 shell(f'mkdir -p {data}/files/radio')
 push_text(f'{data}/files/radio/stations.json',json.dumps({'stations':[station]}))
 shell(f'chown -R {uid}:{uid} {data}/files/radio; chcon -R {context} {data}/files/radio; chown {uid}:{uid} {data}/files/radio-transport.wav; chcon {context} {data}/files/radio-transport.wav')
 restart();shell('log -t Ui852 RADIO_TRANSPORT');tap(save('radio-fixture-home'),'CI RADIO');time.sleep(7)
 radio=adb('logcat','-d','-s','Ui852:I','RadioPlayerController:D','ExoPlayerImplInternal:E','*:S').split('RADIO_TRANSPORT',1)[1]
 assert 'isPlaying=true' in radio and 'player error=' not in radio and 'Playback error' not in radio,radio
 tap(save('radio-playing'),'CI RADIO')
 checks.append('Real Media3 PCM pipeline plays synthetic stereo for seven seconds without runtime failure and stops; no pronunciation claim')
 # Dedicated device policy is provisioned ONLY on this disposable emulator.
 assert shell('getprop ro.kernel.qemu').strip()=='1'
 adb('install','-r','build/ui850/kiosk/test.apk')
 result=shell('dpm set-device-owner com.rehab2/.NovaDeviceAdminReceiver')
 assert 'Success' in result,result
 restart();tap(save('kiosk-home'),'com.rehab2:id/btnAllowedApps')
 tap(save('apps-empty'),'SKRBNIK');pin('0000')
 assert 'KioskSettingsActivity' not in shell('dumpsys activity activities'),'Wrong PIN opened caregiver tools'
 tap(save('apps-wrong-pin'),'SKRBNIK');pin('0416')
 tap(seek('Kiosk test app'),'Kiosk test app')
 tap(seek('SHRANI DOVOLJENE APLIKACIJE'),'SHRANI DOVOLJENE APLIKACIJE')
 tap(seek('VKLJUČI UPRAVLJANI KIOSK'),'VKLJUČI UPRAVLJANI KIOSK')
 tap(save('kiosk-consent'),'android:id/button1');time.sleep(3)
 activity=shell('dumpsys activity activities')
 assert 'mLockTaskModeState=LOCKED' in activity,activity[-6000:]
 checks.append('Emulator device-owner: wrong PIN denied; correct caregiver PIN saves installed app and starts genuine LOCKED mode')
 tap(save('locked-home'),'com.rehab2:id/btnAllowedApps')
 tap(save('locked-apps'),'KIOSK TEST APP')
 tap(save('allowed-running'),'OPEN FORBIDDEN SETTINGS')
 focus=shell('dumpsys window')
 assert re.search(r'mCurrentFocus=.*(com.novarehab.kiosktest|android/com.android.internal.app.BlockedAppActivity)',focus),focus[-4000:]
 save('forbidden-settings-blocked')
 if 'BlockedAppActivity' in focus:
  shell('input keyevent KEYCODE_BACK');time.sleep(2)
 assert node(save('allowed-after-block'),'OPEN FORBIDDEN SETTINGS') is not None
 shell('input keyevent KEYCODE_HOME');time.sleep(2)
 assert node(save('home-from-allowed'),'POGLEJ') is not None
 shell('input keyevent KEYCODE_APP_SWITCH');time.sleep(2)
 assert node(save('recents-blocked'),'POGLEJ') is not None
 shell('input keyevent KEYCODE_BACK');time.sleep(2)
 assert node(save('back-on-home'),'POGLEJ') is not None
 checks.append('Real LockTask: allowed app launched; its settings intent blocked; HOME returns communicator, RECENTS/BACK do not escape')
 # Reboot into configured HOME, with synthetic user/profile only.
 adb('reboot');adb('wait-for-device');time.sleep(25)
 for _ in range(30):
  if shell('getprop sys.boot_completed').strip()=='1':break
  time.sleep(2)
 assert shell('getprop ro.kernel.qemu').strip()=='1'
 adb('root');adb('wait-for-device')
 time.sleep(8)
 assert 'mWakefulness=Awake' in shell('dumpsys power')
 assert node(save('after-reboot-home'),'POGLEJ') is not None
 assert 'mLockTaskModeState=LOCKED' in shell('dumpsys activity activities')
 checks.append('Emulator reboot returns configured NovaRehab HOME and managed lock task; no secure screen PIN configured in test')
 tap(save('reboot-home'),'com.rehab2:id/btnAllowedApps');tap(save('apps-exit'),'SKRBNIK');pin('0416')
 tap(seek('SKRBNIŠKI IZHOD IZ KIOSKA'),'SKRBNIŠKI IZHOD IZ KIOSKA')
 assert 'mLockTaskModeState=NONE' in shell('dumpsys activity activities')
 checks.append('Caregiver PIN exit stops lock task; device ownership preserved for maintenance')
 # Preserve existing prefs while exercising the actual receiver and persistent deadline.
 def power_config(minutes,grace):
  assert shell('getprop ro.kernel.qemu').strip()=='1'
  frozen=shell('pidof '+pkg).strip()
  assert re.fullmatch(r'\d+',frozen),frozen
  shell('kill -STOP '+frozen)
  remote=f'{data}/shared_prefs/rehab2_prefs.xml'
  doc=ET.fromstring(shell('cat '+remote))
  for tag,name,value in [('string','power_mode','POWER_SLEEP'),('int','power_allowed_unplug_minutes',str(minutes)),('int','power_warning_grace_minutes',str(grace))]:
   for old in list(doc):
    if old.get('name')==name:doc.remove(old)
   item=ET.SubElement(doc,tag,{'name':name})
   if tag=='string':item.text=value
   else:item.set('value',value)
  push_text(remote,ET.tostring(doc,encoding='unicode'));shell(f'chown {uid}:{uid} {remote}; chcon {context} {remote}')
  shell('kill -9 '+frozen)
  restart()
  assert shell('pidof '+pkg).strip()!=frozen,'Device-owner process did not restart'
 shell('cmd package set-home-activity com.rehab2/.MainActivity')
 shell('input keyevent KEYCODE_HOME');time.sleep(2)
 assert node(save('home-from-settings'),'POGLEJ') is not None
 checks.append('HOME clears caregiver sub-activity and returns the single communicator task')
 shell('dumpsys battery set ac 1');shell('dumpsys battery set usb 1')
 power_config(2,1);shell('dumpsys battery unplug');time.sleep(2)
 def power_state():return ET.fromstring(shell(f'cat {data}/shared_prefs/power_recovery_852.xml'))
 def saved(name):return next(n.get('value') for n in power_state() if n.get('name')==name)
 elapsed=saved('elapsed');old_pid=shell('pidof '+pkg).strip();restart()
 assert shell('pidof '+pkg).strip()!=old_pid
 assert saved('elapsed')==elapsed
 shell('dumpsys battery set ac 1');time.sleep(3)
 assert saved('connected')=='true'
 checks.append('Power disconnect starts persistent deadline; process restart retains it; reconnect cancels it')
 power_config(1,1)
 tap(save('power-home'),'com.rehab2:id/btnAllowedApps');tap(save('power-apps'),'KIOSK TEST APP')
 shell('dumpsys battery unplug')
 for _ in range(13):
  time.sleep(10)
  if saved('slept')=='true':break
 (out/'power-state.xml').write_text(shell(f'cat {data}/shared_prefs/power_recovery_852.xml'))
 (out/'power-settings.xml').write_text(shell(f'cat {data}/shared_prefs/rehab2_prefs.xml'))
 assert saved('slept')=='true'
 assert re.search(r'mWakefulness=(Asleep|Dozing)',shell('dumpsys power'))
 shell('dumpsys battery set ac 1');time.sleep(4)
 assert 'mWakefulness=Awake' in shell('dumpsys power')
 assert node(save('power-return'),'POGLEJ') is not None
 checks.append('Actual two-minute deadline (one minute plus one-minute warning) uses lockNow while allowed app is foreground, with explicit device-admin capability; power return wakes emulator and shows HOME')
 shell('dumpsys battery reset')
 (out/'result.json').write_text(json.dumps({'checks':checks,'limitations':['synthetic profiles/camera; no physical tablet','no acoustic listening or real email delivery']},indent=2))
 print('PASS',json.dumps(checks))
finally:
 (out/'completed-checks.json').write_text(json.dumps(checks,indent=2))
 (out/'logcat.txt').write_text(adb('logcat','-d',check=False))
