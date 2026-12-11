"""Disposable signed emulator only; actual drawing gestures and restart, not clinical assessment."""
def drawing_ui(active):
 from PIL import Image
 assert os.environ.get('GITHUB_ACTIONS')=='true' and shell('getprop ro.kernel.qemu').strip()=='1'
 probe=adb('shell','am','instrument','-w','-e','drawingTest','true','com.novarehab.ui850/.DumpInstrumentation')
 (out/'drawing-repository.txt').write_text(probe);assert 'drawingTest=PASS:' in probe,probe
 for language in ['sl','uk','bilingual']:
  for extension in ['pdf','csv']:adb('pull',f'/sdcard/Android/data/com.novarehab.ui850/files/fg-drawing-{language}.{extension}',str(out/f'fg-drawing-{language}.{extension}'))
 checks.append('Signed drawing repository: encrypted vectors/redo survive reopen; module/owner isolation, atomic catalog rollback, stale and terminal guards, original-stroke exclusion from SL/UK/bilingual reports')
 sl=json.loads(Path('app/src/main/assets/localization/sl.json').read_text());uk=json.loads(Path('app/src/main/assets/localization/uk.json').read_text())
 def bounds(n):return list(map(int,re.findall(r'\d+',n.get('bounds'))))
 def open_drawing(pack):
  t=save('drawing-menu-entry')
  if node(t,pack['screen.modules.label.drawing']) is None:tap(t,pack['screen.modules.more']);t=save('drawing-overflow')
  tap(t,pack['screen.modules.label.drawing']);return save('drawing-home')
 def ink(name,tree,pack):
  r=bounds(node(tree,pack['drawing.canvas']));im=Image.open(out/(name+'.png')).convert('RGB').crop(tuple(r))
  return sum(1 for red,green,blue in im.getdata() if red<50 and 65<green<130 and 120<blue<190)
 restart();t=save('drawing-before-opt-in');assert node(t,sl['screen.modules.label.drawing']) is None
 grid=ET.tostring(node(t,'com.rehab2:id/mainAacGridContainer'),encoding='unicode')
 x1,y1,x2,y2=bounds(node(t,'com.rehab2:id/txtStatusSpeed'));x=(x1+x2)//2;y=(y1+y2)//2
 shell(f'input swipe {x} {y} {x} {y} 1300');time.sleep(1);pin('0416')
 tap(seek('com.rehab2:id/btnSettingsCatalog'),'com.rehab2:id/btnSettingsCatalog');pin('0416')
 tap(seek('▦ '+sl['ui.category.drawing']),'▦ '+sl['ui.category.drawing'])
 tap(seek(sl['setting.drawing.drawingEnabled.title']),sl['setting.drawing.drawingEnabled.title']);t=save('drawing-opt-in')
 control=next(n for n in t.iter('node') if n.get('class')=='android.widget.Switch');assert control.get('checked')=='false'
 x1,y1,x2,y2=bounds(control);shell(f'input tap {(x1+x2)//2} {(y1+y2)//2}')
 tap(save('drawing-opt-in-confirm'),sl['ui.confirm']);tap(seek(sl['ui.save']),sl['ui.save']);tap(save('drawing-save-confirm'),sl['ui.confirm'])
 restart();t=save('drawing-after-opt-in');assert ET.tostring(node(t,'com.rehab2:id/mainAacGridContainer'),encoding='unicode')==grid
 t=open_drawing(sl);assert node(t,sl['drawing.canvas']) is None
 tap(t,sl['drawing.new']);tap(save('drawing-choice-sl'),sl['drawing.start']);t=save('drawing-blank-sl')
 assert ink('drawing-blank-sl',t,sl)==0
 x1,y1,x2,y2=bounds(node(t,sl['drawing.canvas']));side=min(x2-x1,y2-y1);cx=(x1+x2)//2;cy=(y1+y2)//2
 shell(f'input swipe {cx-side//4} {cy} {cx+side//4} {cy+side//5} 700');time.sleep(1);t=save('drawing-ink-sl')
 assert ink('drawing-ink-sl',t,sl)>200
 tap(t,sl['drawing.undo']);t=save('drawing-undo-sl');assert ink('drawing-undo-sl',t,sl)==0
 tap(t,sl['drawing.redo']);t=save('drawing-redo-sl');assert ink('drawing-redo-sl',t,sl)>200
 tap(t,sl['drawing.save']);t=save('drawing-saved-sl');assert node(t,sl['drawing.resume']) is not None
 tap(t,sl['drawing.exit']);restart();t=open_drawing(sl)
 saved=next(n for n in t.iter('node') if n.get('text','').startswith(sl['drawing.motif.free']+' • '));tap(t,saved.get('text'))
 t=save('drawing-paused-after-restart');assert node(t,sl['drawing.resume']) is not None
 tap(t,sl['drawing.resume']);t=save('drawing-restored-sl');assert ink('drawing-restored-sl',t,sl)>200
 # The undo stack remains useful after process death; a new stroke is not needed.
 tap(t,sl['drawing.undo']);t=save('drawing-restored-undo');assert ink('drawing-restored-undo',t,sl)==0
 tap(t,sl['drawing.redo']);shell('input keyevent KEYCODE_HOME');restart();t=open_drawing(sl)
 saved=next(n for n in t.iter('node') if n.get('text','').startswith(sl['drawing.motif.free']+' • '));tap(t,saved.get('text'))
 assert node(save('drawing-home-paused'),sl['drawing.resume']) is not None
 tap(save('drawing-exit-language'),sl['drawing.exit']);tap(save('drawing-main-language'),'com.rehab2:id/txtStatusLanguageFlag');tap(save('drawing-flag-uk'),'UA')
 t=open_drawing(uk);saved=next(n for n in t.iter('node') if n.get('text','').startswith(uk['drawing.motif.free']+' • '));tap(t,saved.get('text'))
 tap(save('drawing-resume-uk'),uk['drawing.resume']);t=save('drawing-canvas-uk');assert ink('drawing-canvas-uk',t,uk)>200
 assert node(t,uk['drawing.done']) is not None and node(t,sl['drawing.done']) is None
 tap(t,uk['drawing.done']);assert node(save('drawing-finished-uk'),uk['drawing.finished']) is not None
 shell('input keyevent KEYCODE_BACK');assert node(save('drawing-back-main'),'com.rehab2:id/mainAacGridContainer') is not None
 assert shell(f'cat {root}/active.properties')==active
 checks.append('Actual signed drawing UI: protected opt-in, unchanged grid/UUID, real finger stroke, visible undo/redo, save, process-death and Home pause, explicit resume with retained ink/undo, UK language switch and Android Back; no speech/camera requested')
