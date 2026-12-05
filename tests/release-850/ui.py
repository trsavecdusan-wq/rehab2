"""Actual signed APK, synthetic profiles only. Never connects to the live backend."""
import subprocess as sp,time,re,json,hashlib,xml.etree.ElementTree as ET
from pathlib import Path
out=Path('build/ui850/evidence');out.mkdir(parents=True,exist_ok=True)
pkg='com.rehab2';data='/data/user/0/'+pkg
checks=[]
def adb(*args,check=True):
 return sp.run(['adb',*args],capture_output=True,check=check,timeout=90).stdout.decode(errors='replace')
def shell(s):return adb('shell',s)
def save(name):
 for _ in range(3):
  adb('shell','uiautomator','dump','/sdcard/ui850.xml',check=False)
  raw=adb('shell','cat','/sdcard/ui850.xml',check=False)
  try:tree=ET.fromstring(raw);break
  except ET.ParseError:time.sleep(2)
 else:raise AssertionError('No UI hierarchy: '+name)
 (out/(name+'.xml')).write_text(raw)
 (out/(name+'.png')).write_bytes(sp.run(['adb','exec-out','screencap','-p'],capture_output=True,check=True).stdout)
 return tree
def node(tree,label):
 return next((n for n in tree.iter('node') if n.get('content-desc')==label or n.get('text')==label or n.get('resource-id')==label),None)
def tap(tree,label):
 n=node(tree,label);assert n is not None,('Missing',label)
 x1,y1,x2,y2=map(int,re.findall(r'\d+',n.get('bounds')))
 adb('shell','input','tap',str((x1+x2)//2),str((y1+y2)//2));time.sleep(2)
def restart():
 adb('shell','am','force-stop',pkg);adb('shell','am','start','-n',pkg+'/.MainActivity');time.sleep(7)
 # Fresh synthetic emulator only: handle the app's one-time location permission dialog.
 for _ in range(3):
  adb('shell','uiautomator','dump','/sdcard/ui850.xml',check=False)
  raw=adb('shell','cat','/sdcard/ui850.xml',check=False)
  t=ET.fromstring(raw)
  if node(t,'com.android.permissioncontroller:id/permission_deny_button') is None:break
  tap(t,'com.android.permissioncontroller:id/permission_deny_button')
def inventory():
 # Hash all application files, prefs, no-backup and external app data; omit only transient cache.
 text=shell(f'find {data}/files {data}/no_backup {data}/shared_prefs /sdcard/Android/data/{pkg}/files -type f -exec sha256sum {{}} \\; 2>/dev/null')
 return {line.split(None,1)[1]:line.split()[0] for line in text.splitlines() if re.match(r'^[a-f0-9]{64} ',line)}
def push_text(remote,text):
 temp=out/'fixture.txt';temp.write_text(text);adb('push',str(temp),'/data/local/tmp/ui850-fixture');shell(f'cp /data/local/tmp/ui850-fixture {remote}');temp.unlink()
try:
 adb('root');adb('wait-for-device');adb('install','-r','build/ui850/baseline/rehab-release.apk')
 adb('shell','settings','put','global','window_animation_scale','0')
 adb('shell','input','keyevent','KEYCODE_WAKEUP');adb('shell','wm','dismiss-keyguard')
 restart();save('00-baseline')
 adb('shell','am','force-stop',pkg)
 root=data+'/no_backup/aac-patients'
 active=shell(f'cat {root}/active.properties');owner=re.search(r'patientId=(.*)',active).group(1).strip()
 second='12345678-1234-4234-8234-123456789abc'
 shell(f'mkdir -p {root}/{second}/originals')
 push_text(f'{root}/{owner}/grid-v4.properties','enabled=true\n')
 for who in [owner,second]:
  shell(f'mkdir -p {root}/{who}/originals')
  for item,source in [('v4_look','look848_generic.png'),('come_to_me','come848_generic.png')]:
   adb('push','app/src/main/assets/NovaRehab/icons/system/'+source,f'{root}/{who}/originals/{item}.png')
  push_text(f'{root}/{who}/images.properties','v4_look=v4_look.png\ncome_to_me=come_to_me.png\n')
 # Preserve app ownership/SELinux for deliberately seeded synthetic fixture files.
 uid=shell(f'stat -c %u {root}/active.properties').strip();assert uid.isdigit() and int(uid)>=10000,uid
 shell(f'chown -R {uid}:{uid} {root}; chmod -R u+rwX {root}; restorecon -RF {root}')
 (out/'fixture-diagnostics.txt').write_text(shell(f'ls -lZ {root}/{owner}; cat {root}/{owner}/grid-v4.properties; cat {root}/active.properties'))
 restart();save('01-v4-baseline');adb('shell','am','force-stop',pkg)
 before=inventory();assert before
 (out/'inventory-before.json').write_text(json.dumps(before,indent=2))
 result=adb('install','-r','build/ui850/candidate/rehab-release.apk');assert 'Success' in result
 installed=inventory();assert all(installed.get(k)==v for k,v in before.items()),'Data changed during package install'
 checks.append('Signed 848 -> candidate install preserves complete pre-install file inventory')
 restart();tree=save('02-upgraded-home');after=inventory()
 (out/'inventory-after.json').write_text(json.dumps(after,indent=2))
 changes={k:after.get(k) for k,v in before.items() if after.get(k)!=v}
 (out/'startup-changes.json').write_text(json.dumps(changes,indent=2))
 assert all(after.get(k)==v for k,v in before.items() if '/aac-patients/' in k and '/previews/' not in k),'Private profile or original changed'
 checks.append('Both synthetic profile inventories and bound original images preserved after startup')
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
 tap(tree,'SESTRA');tree=save('04-nurse');assert node(tree,'LULAT') is None
 tap(tree,'NE');tree=save('05-back-one');assert node(tree,'LULAT') is not None
 tap(tree,'NE');tree=save('06-home');assert node(tree,'POGLEJ') is not None
 checks.append('TOALETA -> SESTRA -> NE -> TOALETA -> NE -> DOM; OBOJE absent on toilet')
 tap(tree,'BOLI ME');tree=save('07-pain')
 for label in ['GLAVA','LEVA ROKA','PRSI','DESNA ROKA','HRBET','LEVA NOGA','TREBUH','DESNA NOGA']:assert node(tree,label) is not None,label
 tap(tree,'LEVA ROKA');tree=save('08-left-arm');tap(tree,'NE');tree=save('09-back-pain');assert node(tree,'TREBUH') is not None
 tap(tree,'NE');tree=save('10-home');tap(tree,'NE RAZUMEM');tree=save('11-dont-understand');assert node(tree,'POGLEJ') is not None
 checks.append('Pain limb nesting returns one level; NE RAZUMEM stays on home')
 (out/'result.json').write_text(json.dumps({'checks':checks,'limitations':['synthetic profiles/camera; no physical tablet','no acoustic listening or real email delivery']},indent=2))
 print('PASS',json.dumps(checks))
finally:
 (out/'completed-checks.json').write_text(json.dumps(checks,indent=2))
 (out/'logcat.txt').write_text(adb('logcat','-d',check=False))
