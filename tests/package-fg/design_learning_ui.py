"""P3 learning layouts on a disposable emulator, using patient actions and no speech playback."""
def design_learning_ui(active,scales):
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
  for scale in scales:
   shell('settings put system font_scale '+scale);restart()
   for language in ('sl','uk'):
    pack=packs[language];tag=scale+'-'+language
    if language=='uk':
     tap(save('p3-learning-language-entry'),'com.rehab2:id/txtStatusLanguageFlag');tap(save('p3-learning-language-options'),'UA')
    t=save('p3-learning-home-'+tag);label=pack['screen.modules.label.learning']
    if node(t,label) is None:tap(t,pack['screen.modules.more'])
    click(label,'p3-learning-open-'+tag)
    click(pack['content.learning.category.objects'],'p3-learning-category-'+tag)
    click(pack['content.learning.mode.same_image'],'p3-learning-mode-'+tag)
    t=find(pack['screen.learning.8b4a9d6f2c45'],'p3-learning-voluntary-'+tag)
    assert visible(t,pack['screen.learning.8777a9d57be7'])
    click(pack['screen.learning.8b4a9d6f2c45'],'p3-learning-start-'+tag)
    # Word language is intentionally independent of UI language and remains SL.
    for i,word in enumerate(('water','bread','fish')):
     t=save('p3-learning-active-'+tag+'-'+str(i))
     if i==0:
      click(pack['screen.learning.48d25c032261'],'p3-learning-help-'+tag)
      save('p3-learning-help-visible-'+tag)
      click(pack['screen.learning.7d03e278e7bb'],'p3-learning-pause-'+tag)
      t=save('p3-learning-paused-'+tag)
      assert visible(t,pack['screen.learning.a7753802b39b']) and visible(t,pack['screen.learning.9a8b424098c6'])
      click(pack['screen.learning.a7753802b39b'],'p3-learning-resume-'+tag)
     click(packs['sl']['content.learning.word.'+word],'p3-learning-answer-'+tag+'-'+str(i))
     click(pack['screen.learning.c3528155a310'],'p3-learning-next-'+tag+'-'+str(i))
    t=save('p3-learning-completed-'+tag)
    for key in ('66d85a7d0ce4','36982e39d25e','e0aff8356872','15bfae2ab3fa'):
     assert visible(t,pack['screen.learning.'+key]),(tag,key)
    click(pack['screen.learning.15bfae2ab3fa'],'p3-learning-exit-'+tag)
    if language=='uk':
     tap(save('p3-learning-restore-flag'),'com.rehab2:id/txtStatusLanguageFlag');tap(save('p3-learning-restore-options'),'SI')
  assert shell(f'cat {root}/active.properties')==active
  checks.append('P3 learning actual image task, help, pause/resume, three answers and completed screen SL/UK fonts '+','.join(scales)+'. Word language stays independently SL; no speech-quality claim. Synthetic patient only.')
 finally:
  shell('settings put system font_scale '+(font if re.fullmatch(r'[0-9.]+',font) else '1.0'))
