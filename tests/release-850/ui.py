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
 for attempt in range(3):
  adb('shell','rm','-f',remote)
  result=adb('shell','am','instrument','-w','com.novarehab.ui850/.DumpInstrumentation')
  (out/'hierarchy-inspector-last.txt').write_text(result)
  raw=adb('shell','cat',remote,check=False)
  if raw.strip():return ET.fromstring(raw),raw
  # A restarting window may briefly have no accessibility root. Preserve the actual
  # instrumentation result and retry only this read, never repeat a user action.
  (out/f'hierarchy-inspector-missing-{attempt}.txt').write_text(result)
  time.sleep(1)
 (out/'hierarchy-failure-logcat.txt').write_text(adb('logcat','-d','-t','1500'))
 (out/'hierarchy-failure-activities.txt').write_text(shell('dumpsys activity activities'))
 (out/'hierarchy-failure-windows.txt').write_text(shell('dumpsys window windows'))
 (out/'hierarchy-failure.png').write_bytes(sp.run(['adb','exec-out','screencap','-p'],capture_output=True,check=True).stdout)
 # Emulator only. Capture the blocked application's Java stacks, not just the
 # inspector error, without restarting it or repeating any user operation.
 if shell('getprop ro.kernel.qemu').strip()=='1':
  pid=shell('pidof '+pkg).strip()
  if pid.isdigit():shell('kill -3 '+pid);time.sleep(2)
  (out/'hierarchy-failure-stacks.txt').write_text(adb('logcat','-d','-t','2500'))
  # Recent Android versions write SIGQUIT stacks to tombstoned, not logcat.
  # The root-enabled disposable CI emulator contains only synthetic data.
  trace_dir=out/'hierarchy-anr';trace_dir.mkdir(exist_ok=True)
  adb('pull','/data/anr',str(trace_dir),check=False)
 raise AssertionError('Inspector produced no hierarchy after three reads: '+result)
def save(name):
 print('UI checkpoint:',name,flush=True)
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
def scroll_page(tree,down=True):
 candidates=[n for n in tree.iter('node') if n.get('scrollable')=='true' and n.get('visible')!='false']
 assert candidates,'No visible scroll container'
 n=max(candidates,key=lambda n:len(list(n.iter())))
 x1,y1,x2,y2=map(int,re.findall(r'\d+',n.get('bounds')))
 x=(x1+x2)//2;top=y1+(y2-y1)//4;bottom=y1+3*(y2-y1)//4
 shell(f'input swipe {x} {bottom if down else top} {x} {top if down else bottom} 350')

def seek(label):
 for i in range(18):
  t=save('scroll-current')
  if node(t,label) is not None:return t
  scroll_page(t);time.sleep(.4)
 raise AssertionError('Cannot scroll to '+label)
def enter(text):adb('shell','input','text',text)
def hide_keyboard():
 if 'mInputShown=true' in shell('dumpsys input_method'):shell('input keyevent KEYCODE_BACK')
def pin(value):
 t=save('pin-entry')
 if 'authenticate_new_access' in globals() and authenticate_new_access(t,value):return
 n=next(n for n in t.iter('node') if n.get('class')=='android.widget.EditText')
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
def restart(trace_startup=False):
 adb('shell','am','force-stop',pkg);adb('shell','am','start','-n',pkg+'/.MainActivity')
 if trace_startup:
  # Capture the work while it is happening, not only after the delayed window
  # has finally drawn. Root-enabled synthetic emulator only; no extra UI waits.
  assert shell('getprop ro.kernel.qemu').strip()=='1'
  import threading
  def sample_startup():
   for sample in range(4):
    time.sleep(3)
    pid=shell('pidof '+pkg).strip()
    if pid.isdigit():shell('kill -3 '+pid)
  threading.Thread(target=sample_startup,daemon=True).start()
 time.sleep(7)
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
 checks.append('Signed 848 -> candidate install preserves complete pre-install file inventory')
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
 (out/'result.json').write_text(json.dumps({'checks':checks,'limitations':['synthetic profiles/camera; no physical tablet','no acoustic listening or real email delivery']},indent=2))
 print('PASS',json.dumps(checks))
finally:
 (out/'completed-checks.json').write_text(json.dumps(checks,indent=2))
 (out/'logcat.txt').write_text(adb('logcat','-d',check=False))
