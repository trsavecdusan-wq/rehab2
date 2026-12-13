"""Disposable CI emulator: geometry, synthetic photo save and unchanged home."""
def mirror_geometry_ui(active):
 assert os.environ.get('GITHUB_ACTIONS')=='true' and shell('getprop ro.kernel.qemu').strip()=='1'
 probe=adb('shell','am','instrument','-w','-e','mirrorGeometryTest','true','com.novarehab.ui850/.DumpInstrumentation')
 (out/'mirror-geometry-native.txt').write_text(probe)
 assert 'mirrorGeometryTest=PASS installed APK:' in probe,probe
 shell('pm grant com.rehab2 android.permission.CAMERA');restart()
 baseline=node(save('p2-home-before'),'com.rehab2:id/mainAacGridContainer')
 positions=[(n.get('resource-id'),n.get('text')) for n in baseline.iter('node')]
 for scale in ('1.0','2.0'):
  shell('settings put system font_scale '+scale);restart()
  for language in ('sl','uk'):
   if language=='uk':
    tap(save('p2-lang-'+scale),'com.rehab2:id/txtStatusLanguageFlag');tap(save('p2-picker-'+scale),'UA')
   pack=json.loads(Path('app/src/main/assets/localization/'+language+'.json').read_text())
   tap(save('p2-enter-'+scale+'-'+language),'com.rehab2:id/btnMirror');time.sleep(3)
   t=save('p2-preview-'+scale+'-'+language)
   for key in ('back','photo','switch'):
    n=node(t,pack['camera.mirror.'+key]);assert n is not None,('control missing',key)
    x1,y1,x2,y2=map(int,re.findall(r'\d+',n.get('bounds')));assert x2>x1 and y2>y1
   # Photo must still honor the previously saved disabled preference.
   assert node(t,pack['camera.mirror.photo']).get('enabled')=='false'
   for index in range(4):
    tap(t,pack['camera.mirror.switch']);time.sleep(1)
    t=save('p2-switch-'+scale+'-'+language+'-'+str(index))
    assert node(t,pack['camera.mirror.switch']).get('enabled')=='true'
   tap(t,pack['camera.mirror.back'])
   assert node(save('p2-exit-'+scale+'-'+language),'com.rehab2:id/mainAacGridContainer') is not None
   if language=='uk':
    tap(save('p2-lang-back-'+scale),'com.rehab2:id/txtStatusLanguageFlag');tap(save('p2-picker-back-'+scale),'SI')
 shell('settings put system font_scale 1.0');restart()
 after=node(save('p2-home-after'),'com.rehab2:id/mainAacGridContainer')
 assert positions==[(n.get('resource-id'),n.get('text')) for n in after.iter('node')]
 assert shell(f'cat {root}/active.properties')==active
 checks.append('Installed geometry and gallery probe; SL/UK short controls at 1.0/2.0 font scale, 16 lens switches, disabled photo honored, exit and unchanged grid/UUID. Preview scene orientation requires separate physical confirmation.')
