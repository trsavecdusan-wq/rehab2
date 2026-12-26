"""P3 actual activity, help and paused layouts; disposable synthetic emulator only."""
def design_games_ui(active,scales):
 assert os.environ.get('GITHUB_ACTIONS')=='true' and shell('getprop ro.kernel.qemu').strip()=='1'
 packs={c:json.loads(Path(f'app/src/main/assets/localization/{c}.json').read_text()) for c in ('sl','uk')}
 sl=packs['sl']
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
 t=save('p3-games-before');grid=ET.tostring(node(t,'com.rehab2:id/mainAacGridContainer'),encoding='unicode')
 x,y,r,b=bounds(node(t,'com.rehab2:id/txtStatusSpeed'))
 shell(f'input swipe {(x+r)//2} {(y+b)//2} {(x+r)//2} {(y+b)//2} 1300');time.sleep(1);pin('0416')
 click('com.rehab2:id/btnSettingsCatalog','p3-games-settings');pin('0416')
 click('▦ '+sl['ui.category.games'],'p3-games-category')
 click(sl['setting.games.gamesEnabled.title'],'p3-games-permission')
 t=save('p3-games-permission-dialog');control=next(n for n in t.iter('node') if n.get('class')=='android.widget.Switch')
 if control.get('checked')!='true':
  x,y,r,b=bounds(control);shell(f'input tap {(x+r)//2} {(y+b)//2}')
 tap(save('p3-games-permission-confirm'),sl['ui.confirm']);click(sl['ui.save'],'p3-games-save');tap(save('p3-games-save-confirm'),sl['ui.confirm'])
 restart();assert ET.tostring(node(save('p3-games-enabled'),'com.rehab2:id/mainAacGridContainer'),encoding='unicode')==grid
 font=shell('settings get system font_scale').strip()
 try:
  for scale in scales:
   shell('settings put system font_scale '+scale);restart()
   for language in ('sl','uk'):
    pack=packs[language];tag=scale+'-'+language
    if language=='uk':
     tap(save('p3-games-language-entry'),'com.rehab2:id/txtStatusLanguageFlag');tap(save('p3-games-language-options'),'UA')
    t=save('p3-games-entry-'+tag);label=pack['screen.modules.label.games']
    if node(t,label) is None:tap(t,pack['screen.modules.more'])
    click(label,'p3-games-open-'+tag)
    for kind in ('memory','blocks','bubbles','butterfly','sorting','garden','coffee'):
     name=tag+'-'+kind
     click(pack['games.'+kind+'.title'],'p3-games-choice-'+name)
     assert node(save('p3-games-one-touch-'+name),pack['games.start']) is None
     t=save('p3-games-active-'+name);assert visible(t,pack['p005.back'])
     if kind!='blocks':click(pack['games.help'],'p3-games-help-entry-'+name)
     t=save('p3-games-help-'+name);assert visible(t,pack['p005.back'])
     if kind=='memory':
      symbols={pack['games.symbol.'+str(i)] for i in range(6)}
      cards=[n.get('content-desc') for n in t.iter('node') if n.get('class')=='android.widget.Button' and n.get('content-desc') in symbols]
      assert len(cards)==4,(name,'Expected configured two pairs',cards)
      click(pack['games.next'],'p3-games-hide-help-'+name)
      for symbol in dict.fromkeys(cards):
       positions=[i+1 for i,value in enumerate(cards) if value==symbol];assert len(positions)==2
       for position in positions:
        click(pack['games.hiddenCard'].replace('{count}',str(position)),'p3-games-match-'+name+'-'+str(position))
      expected=pack['games.memory.result'].replace('{pairs}','2').replace('{attempts}','2').replace('{misses}','0')
      result=find(pack['games.complete'],'p3-games-result-'+name)
      assert node(result,expected) is None and node(result,pack['games.resultMeaning']) is None
      click(pack['games.home'],'p3-games-result-home-'+name)
      continue
     click(pack['games.pause'],'p3-games-pause-entry-'+name)
     t=save('p3-games-paused-'+name)
     for key in ('resume','stop'):assert visible(t,pack['games.'+key]),(name,key)
     click(pack['games.stop'],'p3-games-stop-'+name)
    click(pack['p005.back'],'p3-games-exit-'+tag)
    if language=='uk':
     tap(save('p3-games-restore-flag'),'com.rehab2:id/txtStatusLanguageFlag');tap(save('p3-games-restore-options'),'SI')
  assert shell(f'cat {root}/active.properties')==active
  checks.append('P3 actual seven non-photo games SL/UK fonts '+','.join(scales)+': protected opt-in, explicit start/help, memory completed by four actual card choices, picture result without scores, other games pause/resume controls and voluntary stop; unchanged UUID/home grid. Synthetic sessions only; no photo-game or other completed-result claim.')
 finally:
  shell('settings put system font_scale '+(font if re.fullmatch(r'[0-9.]+',font) else '1.0'))
