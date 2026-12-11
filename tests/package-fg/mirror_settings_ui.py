"""Synthetic only: legacy source preserved and old protected entry edits the canonical catalog."""
def mirror_settings_ui(active):
 assert os.environ.get('GITHUB_ACTIONS')=='true' and shell('getprop ro.kernel.qemu').strip()=='1'
 probe=adb('shell','am','instrument','-w','-e','mirrorSettingsTest','true','com.novarehab.ui850/.DumpInstrumentation')
 (out/'mirror-settings-native.txt').write_text(probe);assert 'mirrorSettingsTest=PASS:' in probe,probe
 sl=json.loads(Path('app/src/main/assets/localization/sl.json').read_text());uk=json.loads(Path('app/src/main/assets/localization/uk.json').read_text())
 legacy=data+'/shared_prefs/mirror_'+owner+'.xml';before=shell('cat '+legacy)
 shell('pm grant com.rehab2 android.permission.CAMERA');restart()
 grid=node(save('mirror-settings-grid-before'),'com.rehab2:id/mainAacGridContainer')
 positions=[(n.get('resource-id'),n.get('text')) for n in grid.iter('node')]
 tap(save('mirror-settings-open'),'com.rehab2:id/btnMirror');time.sleep(3)
 t=save('mirror-settings-preserved');assert node(t,sl['screen.camera.257a7ab9a91c']).get('enabled')=='false'
 assert node(t,sl['screen.camera.00697616d9fc']).get('enabled')=='true';tap(t,sl['screen.camera.7003728b6bab'])
 def settings():
  t=save('mirror-settings-entry');n=node(t,'com.rehab2:id/txtStatusSpeed');x1,y1,x2,y2=map(int,re.findall(r'\d+',n.get('bounds')));x=(x1+x2)//2;y=(y1+y2)//2
  shell(f'input swipe {x} {y} {x} {y} 1300');time.sleep(1);pin('0416')
 settings();tap(seek('com.rehab2:id/btnSettingsHubCommunicator'),'com.rehab2:id/btnSettingsHubCommunicator')
 tap(seek('com.rehab2:id/btnSettingsModuleMirror'),'com.rehab2:id/btnSettingsModuleMirror');pin('0416')
 tap(save('mirror-settings-existing-menu'),sl['screen.settings.mirror'])
 t=save('mirror-settings-central-route');assert node(t,sl['setting.mirror.mirrorPhoto.title']) is not None
 tap(t,sl['setting.mirror.mirrorPhoto.title']);t=save('mirror-settings-help');assert sl['setting.mirror.mirrorPhoto.help'] in ET.tostring(t,encoding='unicode')
 control=next(n for n in t.iter('node') if n.get('class')=='android.widget.Switch');assert control.get('checked')=='false'
 x1,y1,x2,y2=map(int,re.findall(r'\d+',control.get('bounds')));shell(f'input tap {(x1+x2)//2} {(y1+y2)//2}')
 tap(save('mirror-settings-stage'),sl['ui.confirm']);tap(seek(sl['ui.save']),sl['ui.save']);tap(save('mirror-settings-commit'),sl['ui.confirm'])
 restart();tap(save('mirror-settings-camera-after'),'com.rehab2:id/btnMirror');time.sleep(3)
 t=save('mirror-settings-camera-enabled');assert node(t,sl['screen.camera.257a7ab9a91c']).get('enabled')=='true'
 tap(t,sl['screen.camera.00697616d9fc']);time.sleep(2);assert node(save('mirror-settings-lens'),'↻ KAMERA').get('enabled')=='true'
 tap(save('mirror-settings-return'),sl['screen.camera.7003728b6bab'])
 after=node(save('mirror-settings-grid-after'),'com.rehab2:id/mainAacGridContainer');assert positions==[(n.get('resource-id'),n.get('text')) for n in after.iter('node')]
 tap(save('mirror-settings-language'),'com.rehab2:id/txtStatusLanguageFlag');tap(save('mirror-settings-uk'),'UA')
 settings();tap(seek('com.rehab2:id/btnSettingsCatalog'),'com.rehab2:id/btnSettingsCatalog');pin('0416')
 tap(seek('▦ '+uk['ui.category.mirror']),'▦ '+uk['ui.category.mirror']);tap(seek(uk['setting.mirror.mirrorRearSeconds.title']),uk['setting.mirror.mirrorRearSeconds.title'])
 t=save('mirror-settings-help-uk');assert uk['setting.mirror.mirrorRearSeconds.help'] in ET.tostring(t,encoding='unicode')
 tap(t,uk['ui.cancel']);restart()
 assert shell('cat '+legacy)==before and shell(f'cat {root}/active.properties')==active
 checks.append('Mirror: four legacy preferences migrated once; old PIN-protected route reaches shared catalog, real camera respects disabled photo and confirmed edit, restart/lens/SL-UK help; legacy source, UUID and main grid unchanged')
