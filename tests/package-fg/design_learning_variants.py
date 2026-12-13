"""Remaining learning presentation variants, synthetic CI profile only; no voice playback."""
def design_learning_variants(active):
 assert os.environ.get('GITHUB_ACTIONS')=='true' and shell('getprop ro.kernel.qemu').strip()=='1'
 packs={c:json.loads(Path(f'app/src/main/assets/localization/{c}.json').read_text()) for c in ('sl','uk')}
 def bounds(n):
  assert n is not None
  m=re.fullmatch(r'\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]',n.get('bounds',''))
  assert m is not None
  return tuple(map(int,m.groups()))
 def visible(t,label):
  n=node(t,label)
  if n is None:return False
  x,y,r,b=bounds(n);a,c,d,e=bounds(node(t,'android:id/content'))
  return a<=x<r<=d and c<=y<b<=e
 def find(label,tag):
  for attempt in range(16):
   t=save(tag+'-'+str(attempt))
   if visible(t,label):return t
   containers=[n for n in t.iter('node') if n.get('scrollable')=='true']
   assert containers,(tag,label,'No scrolling region')
   x,y,r,b=bounds(containers[0]);a,c,d,e=bounds(node(t,'android:id/content'))
   assert a<=x<r<=d and c<=y<b<=e
   candidate=node(t,label)
   up=candidate is not None and bounds(candidate)[1]<c
   start=y+(b-y)//4;end=y+3*(b-y)//4
   shell(f'input swipe {(x+r)//2} {start if up else end} {(x+r)//2} {end if up else start} 300')
  raise AssertionError((tag,label,'Not fully reachable'))
 def click(label,tag):
  t=find(label,tag);x,y,r,b=bounds(node(t,label))
  shell(f'input tap {(x+r)//2} {(y+b)//2}');time.sleep(.6)


 font=shell('settings get system font_scale').strip()
 try:
  shell('settings put system font_scale 2.0');restart()
  cases=[('letters','word_image'),('colors','image_word'),('sequence','sequence_next'),('days','image_word'),('date','same_image'),('clock','spoken_image')]
  for language,pack in packs.items():
   if language=='uk':
    tap(save('p3-variants-language'),'com.rehab2:id/txtStatusLanguageFlag');tap(save('p3-variants-language-options'),'UA')
   for category,mode in cases:
    tag=language+'-'+category+'-'+mode
    t=save('p3-variants-home-'+tag);label=pack['screen.modules.label.learning']
    if node(t,label) is None:tap(t,pack['screen.modules.more'])
    click(label,'p3-variants-open-'+tag)
    click(pack['content.learning.category.'+category],'p3-variants-category-'+tag)
    click(pack['content.learning.mode.'+mode],'p3-variants-mode-'+tag)
    click(pack['screen.learning.8b4a9d6f2c45'],'p3-variants-start-'+tag)
    save('p3-variants-active-'+tag)
    click(pack['screen.learning.48d25c032261'],'p3-variants-help-'+tag)
    save('p3-variants-help-visible-'+tag)
    click(pack['screen.learning.7d03e278e7bb'],'p3-variants-pause-'+tag)
    t=find(pack['screen.learning.a7753802b39b'],'p3-variants-paused-'+tag)
    assert visible(t,pack['screen.learning.9a8b424098c6'])
    click(pack['screen.learning.15bfae2ab3fa'],'p3-variants-exit-'+tag)
   if language=='uk':
    tap(save('p3-variants-restore'),'com.rehab2:id/txtStatusLanguageFlag');tap(save('p3-variants-restore-options'),'SI')
  assert shell(f'cat {root}/active.properties')==active
  checks.append('Additional learning presentation: six category/mode variants SL/UK at font 2.0; start, help, pause and exit. Speech not played, words remain independently SL; screenshots require visual review.')
 finally:
  shell('settings put system font_scale '+(font if re.fullmatch(r'[0-9.]+',font) else '1.0'))
