"""Signed upgrade + real UI with synthetic profiles only; no live service contacted."""
from pathlib import Path
exec(Path('tests/release-850/ui.py').read_text().split('try:\n adb(\'root\')')[0])
import html
def call_settings(first=False):
 t=save('home-settings');n=node(t,'com.rehab2:id/txtStatusSpeed');assert n is not None
 x1,y1,x2,y2=map(int,re.findall(r'\d+',n.get('bounds')));x=(x1+x2)//2;y=(y1+y2)//2
 shell(f'input swipe {x} {y} {x} {y} 1300');time.sleep(1);pin('0416')
 # Advanced access is deliberately session-scoped; unlock after every restart.
 tap(seek('com.rehab2:id/btnSettingsModeAdvanced'),'com.rehab2:id/btnSettingsModeAdvanced');pin('1604')
 tap(seek('com.rehab2:id/btnSettingsModuleVideoCalls'),'com.rehab2:id/btnSettingsModuleVideoCalls');pin('0416')
 return save('call-settings')
try:
 adb('root');adb('wait-for-device');adb('install','-r','build/ui850/baseline/rehab-release.apk');adb('install','-r','build/ui850/inspector/inspector.apk')
 shell('settings put global window_animation_scale 0');shell('settings put global transition_animation_scale 0');shell('input keyevent KEYCODE_WAKEUP');shell('wm dismiss-keyguard')
 restart();save('baseline-852');adb('shell','am','force-stop',pkg)
 root=data+'/no_backup/aac-patients';active=shell(f'cat {root}/active.properties');owner=re.search(r'patientId=(.*)',active).group(1).strip()
 contacts=[dict(iconId='person_dusan',name='CI Contact',group='family',outgoing=True,incoming=False,showSymbols=True)]
 pref=data+'/shared_prefs/aac_calls_v1_'+owner+'.xml'
 push_text(pref,'<map><string name="contacts">'+html.escape(json.dumps(contacts))+'</string></map>')
 marker=root+'/'+owner+'/ci-upgrade-marker.txt';push_text(marker,'synthetic personal file - preserve across update')
 adb('install','-r','build/ui850/candidate/rehab-release.apk');restart();save('upgraded-candidate')
 assert shell(f'cat {root}/active.properties')==active
 assert 'synthetic personal file' in shell('cat '+marker)
 assert 'CI Contact' in shell('cat '+pref);checks.append('Signed upgrade 852 -> candidate preserves synthetic UUID, private file and contact choices')
 tree=call_settings(True);assert node(tree,'VIDEO KLICI / ВІДЕОДЗВІНКИ') is not None
 checks.append('Real UI: settings -> advanced PIN -> visible video calls button -> admin PIN -> call settings')
 for grid in (3,4,5,6):
  if grid!=3:restart();call_settings()
  # Update only synthetic grid preference while stopped, then navigate normally.
  adb('shell','am','force-stop',pkg)
  push_text(data+'/shared_prefs/aac_grid_settings.xml',f'<map><int name="aac_grid_size" value="{grid}" /></map>')
  restart();call_settings()
  tap(seek('PREDOGLED KLICNE MREŽE / ПЕРЕГЛЯД'),'PREDOGLED KLICNE MREŽE / ПЕРЕГЛЯД');time.sleep(2)
  t=save('preview-'+str(grid));container=node(t,'com.rehab2:id/mainAacGridContainer');assert container is not None
  rows=list(container);assert len(rows)==grid,(grid,len(rows))
  assert all(len(list(row))==grid for row in rows),(grid,'columns')
  assert node(t,'KONČAJ PREDOGLED / ЗАВЕРШИТИ ПЕРЕГЛЯД') is not None
  tap(t,'KONČAJ PREDOGLED / ЗАВЕРШИТИ ПЕРЕГЛЯД');assert node(save('restored-'+str(grid)),'com.rehab2:id/txtStatusSpeed') is not None
  checks.append(f'{grid}x{grid} preview retains all rows and columns; exit restores status header')
 restart();call_settings();tap(seek('PREDOGLED IZBIRE KONTAKTA'),'PREDOGLED IZBIRE KONTAKTA')
 tap(save('contacts'),'CI CONTACT');t=save('selected-contact');assert node(t,'POKLIČI / ЗАТЕЛЕФОНУВАТИ') is not None;assert node(t,'PREKLIČI / СКАСУВАТИ') is not None
 checks.append('Permitted synthetic contact has separate call/cancel selection screen')
 (out/'checks.json').write_text(json.dumps({'passed':checks,'notTested':['physical tablet','mobile networks','real voices','incoming background calls']},indent=2))
except Exception as e:
 (out/'failure.txt').write_text(repr(e));raise
finally:
 (out/'logcat.txt').write_text(adb('logcat','-d',check=False))

