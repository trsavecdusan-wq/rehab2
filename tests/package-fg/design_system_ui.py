"""Disposable emulator only; existing synthetic profile and signed upgrade harness."""
def design_system_ui(active):
 assert os.environ.get('GITHUB_ACTIONS')=='true' and shell('getprop ro.kernel.qemu').strip()=='1'
 probe=adb('shell','am','instrument','-w','-e','designSystemTest','true','com.novarehab.ui850/.DumpInstrumentation')
 (out/'design-system-native.txt').write_text(probe)
 assert 'designSystemTest=PASS installed APK:' in probe,probe
 for scale in ('1.0','1.3','1.45','2.0'):
  shell('settings put system font_scale '+scale);restart()
  for language in ('sl','uk'):
   if language=='uk':
    tap(save('p3-picker-'+scale),'com.rehab2:id/txtStatusLanguageFlag');tap(save('p3-language-'+scale),'UA')
   tree=save('p3-home-'+scale+'-'+language)
   assert node(tree,'com.rehab2:id/mainAacGridContainer') is not None
   for control in ('btnVideoCalls','btnPatientGallery','btnMirror'):
    n=node(tree,'com.rehab2:id/'+control)
    if n is not None:
     x1,y1,x2,y2=map(int,re.findall(r'\d+',n.get('bounds')));assert x2>x1 and y2>y1
   if language=='uk':
    tap(tree,'com.rehab2:id/txtStatusLanguageFlag');tap(save('p3-restore-'+scale),'SI')
 shell('settings put system font_scale 1.0');restart()
 assert shell(f'cat {root}/active.properties')==active
 checks.append('Design system native layout and zero speech delay regression; home SL/UK at 1/1.3/1.45/2 captured for visual review. No physical readability or latency claim.')
