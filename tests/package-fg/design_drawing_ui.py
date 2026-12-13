"""P3 drawing geometry on a disposable, network-blocked signed emulator."""
def design_drawing_ui(active):
 assert os.environ.get('GITHUB_ACTIONS')=='true' and shell('getprop ro.kernel.qemu').strip()=='1'
 probe=adb('shell','am','instrument','-w','-e','designSystemTest','true','com.novarehab.ui850/.DumpInstrumentation')
 (out/'p3-drawing-shared-design.txt').write_text(probe)
 assert 'designSystemTest=PASS installed APK:' in probe,probe
 packs={code:json.loads(Path(f'app/src/main/assets/localization/{code}.json').read_text()) for code in ('sl','uk')}
 sl=packs['sl']
 def bounds(n):
  assert n is not None
  match=re.fullmatch(r'\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]',n.get('bounds',''))
  assert match is not None
  return tuple(map(int,match.groups()))
 def visible(tree,label):
  n=node(tree,label);x1,y1,x2,y2=bounds(n);a,b,c,d=bounds(node(tree,'android:id/content'))
  assert a<=x1<x2<=c and b<=y1<y2<=d,(label,'clipped',bounds(n),(a,b,c,d))
  return n
 # Same protected opt-in as the existing drawing acceptance test.
 t=save('p3-drawing-before');grid=ET.tostring(node(t,'com.rehab2:id/mainAacGridContainer'),encoding='unicode')
 x1,y1,x2,y2=bounds(node(t,'com.rehab2:id/txtStatusSpeed'));x=(x1+x2)//2;y=(y1+y2)//2
 shell(f'input swipe {x} {y} {x} {y} 1300');time.sleep(1);pin('0416')
 tap(seek('com.rehab2:id/btnSettingsCatalog'),'com.rehab2:id/btnSettingsCatalog');pin('0416')
 tap(seek('▦ '+sl['ui.category.drawing']),'▦ '+sl['ui.category.drawing'])
 tap(seek(sl['setting.drawing.drawingEnabled.title']),sl['setting.drawing.drawingEnabled.title'])
 t=save('p3-drawing-opt-in');control=next(n for n in t.iter('node') if n.get('class')=='android.widget.Switch')
 if control.get('checked')!='true':
  x1,y1,x2,y2=bounds(control);shell(f'input tap {(x1+x2)//2} {(y1+y2)//2}')
 tap(save('p3-drawing-confirm'),sl['ui.confirm']);tap(seek(sl['ui.save']),sl['ui.save']);tap(save('p3-drawing-save-confirm'),sl['ui.confirm'])
 restart();assert ET.tostring(node(save('p3-drawing-opted-in'),'com.rehab2:id/mainAacGridContainer'),encoding='unicode')==grid
 font=shell('settings get system font_scale').strip()
 try:
  for scale in ('1.0','1.3','1.45','2.0'):
   shell('settings put system font_scale '+scale);restart()
   for language in ('sl','uk'):
    pack=packs[language];tag=scale+'-'+language
    if language=='uk':
     tap(save('p3-drawing-flag'),'com.rehab2:id/txtStatusLanguageFlag');tap(save('p3-drawing-language'),'UA')
    tree=save('p3-drawing-entry-'+tag);label=pack['screen.modules.label.drawing']
    if node(tree,label) is None:tap(tree,pack['screen.modules.more']);tree=save('p3-drawing-overflow-'+tag)
    tap(tree,label);tree=save('p3-drawing-home-'+tag);visible(tree,pack['drawing.exit'])
    tap(seek(pack['drawing.new']),pack['drawing.new']);tree=save('p3-drawing-choose-'+tag)
    visible(tree,pack['drawing.exit']);tap(seek(pack['drawing.start']),pack['drawing.start'])
    tree=save('p3-drawing-canvas-'+tag)
    for key in ('exit','tool.pen','color.blue','undo','redo','save','pause','done'):
     visible(tree,pack['drawing.'+key])
    x1,y1,x2,y2=bounds(visible(tree,pack['drawing.canvas']))
    assert x2-x1>=120 and y2-y1>=120,(tag,'Drawing canvas collapsed',x2-x1,y2-y1)
    assert node(tree,pack['drawing.undo']).get('enabled')=='false'
    assert node(tree,pack['drawing.redo']).get('enabled')=='false'
    tap(tree,pack['drawing.pause']);tree=save('p3-drawing-paused-'+tag)
    visible(tree,pack['drawing.resume']);visible(tree,pack['drawing.home']);visible(tree,pack['drawing.exit'])
    tap(tree,pack['drawing.resume']);tap(save('p3-drawing-resumed-'+tag),pack['drawing.done'])
    tree=save('p3-drawing-finished-'+tag);visible(tree,pack['drawing.home']);tap(tree,pack['drawing.exit'])
    if language=='uk':
     tap(save('p3-drawing-restore-flag'),'com.rehab2:id/txtStatusLanguageFlag');tap(save('p3-drawing-restore-language'),'SI')
  assert shell(f'cat {root}/active.properties')==active
  checks.append('P3 drawing SL/UK at fonts 1/1.3/1.45/2: protected opt-in, unchanged grid/UUID, home/choice/canvas/pause/completion, visible controls and noncollapsed canvas, disabled empty undo/redo; synthetic emulator, screenshots require visual review')
 finally:
  shell('settings put system font_scale '+(font if re.fullmatch(r'[0-9.]+',font) else '1.0'))
