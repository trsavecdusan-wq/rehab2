"""P3 presentation acceptance on a network-blocked, disposable emulator only."""
def design_modules_ui(active,scales=('1.0','2.0')):
 assert os.environ.get('GITHUB_ACTIONS')=='true' and shell('getprop ro.kernel.qemu').strip()=='1'
 packs={lang:json.loads(Path('app/src/main/assets/localization/'+lang+'.json').read_text()) for lang in ('sl','uk')}
 sl=packs['sl']
 # Opt in through the existing protected settings. Do not touch real profiles.
 t=save('p3-module-settings');n=node(t,'com.rehab2:id/txtStatusSpeed')
 x1,y1,x2,y2=map(int,re.findall(r'\d+',n.get('bounds')));x=(x1+x2)//2;y=(y1+y2)//2
 shell(f'input swipe {x} {y} {x} {y} 1300');time.sleep(1);pin('0416')
 tap(seek('com.rehab2:id/btnSettingsCatalog'),'com.rehab2:id/btnSettingsCatalog');pin('0416')
 tap(seek('▦ '+sl['ui.category.games']),'▦ '+sl['ui.category.games'])
 tap(seek(sl['setting.games.gamesEnabled.title']),sl['setting.games.gamesEnabled.title'])
 t=save('p3-games-opt-in');control=next(n for n in t.iter('node') if n.get('class')=='android.widget.Switch')
 if control.get('checked')!='true':
  x1,y1,x2,y2=map(int,re.findall(r'\d+',control.get('bounds')));shell(f'input tap {(x1+x2)//2} {(y1+y2)//2}')
 tap(save('p3-games-opt-in-confirm'),sl['ui.confirm']);tap(seek(sl['ui.save']),sl['ui.save']);tap(save('p3-games-save'),sl['ui.confirm'])
 restart();adb('shell','am','force-stop',pkg)
 stations=[dict(stationUuid='ci-radio-full',name='Radio Antena (105.2 MHz)',buttonLabel='Radio\nAntena (105.',streamUrl='https://invalid.example/never-play',page=1,position=1),dict(stationUuid='ci-radio-custom',name='Another station',buttonLabel='MOJ RADIO',streamUrl='https://invalid.example/never-play2',page=1,position=2)]
 radio=data+'/files/radio/stations.json';shell('mkdir -p '+data+'/files/radio');shell('chown '+uid+':'+uid+' '+data+'/files/radio');push_text(radio,json.dumps(dict(stations=stations)))
 radio_before=shell('cat '+radio)
 def open_module(pack,which):
  t=save('p3-module-entry')
  label=pack['screen.modules.label.'+which]
  if node(t,label) is None:tap(t,pack['screen.modules.more']);t=save('p3-module-overflow')
  tap(t,label);time.sleep(1)
 for scale in scales:
  shell('settings put system font_scale '+scale);restart()
  for language in ('sl','uk'):
   pack=packs[language]
   if language=='uk':
    tap(save('p3-module-language'),'com.rehab2:id/txtStatusLanguageFlag');tap(save('p3-module-language-options'),'UA')
   t=save('p3-radio-'+scale+'-'+language)
   assert node(t,'com.rehab2:id/txtRadioTile1').get('content-desc','').casefold()=='radio antena (105.2 mhz)'
   assert node(t,'com.rehab2:id/txtRadioTile2').get('content-desc','').casefold()=='moj radio'
   open_module(pack,'learning');t=save('p3-learning-'+scale+'-'+language)
   exit_label=pack['p005.back'];assert node(t,exit_label) is not None
   tap(t,exit_label)
   open_module(pack,'games');t=save('p3-games-'+scale+'-'+language)
   assert node(t,pack['games.start']) is None
   tap(seek(pack['games.memory.title']),pack['games.memory.title'])
   t=save('p3-games-choice-'+scale+'-'+language);assert node(t,pack['games.start']) is None and node(t,pack['games.pause']) is not None
   tap(seek(pack['p005.back']),pack['p005.back'])
   tap(save('p3-music-entry'),'com.rehab2:id/txtRadioTile6');t=save('p3-music-'+scale+'-'+language)
   assert node(t,pack['music.empty']) is not None
   tap(t,pack['p005.back'])
   if language=='uk':
    tap(save('p3-module-language-restore'),'com.rehab2:id/txtStatusLanguageFlag');tap(save('p3-module-language-restore-options'),'SI')
 assert shell('cat '+radio)==radio_before,'Display rewrote saved radio labels'
 assert shell(f'cat {root}/active.properties')==active
 shell('settings put system font_scale 1.0');restart()
 checks.append('P3 full radio names/custom labels and unchanged station file; learning, games voluntary start/exit and empty music in SL/UK at font scales '+','.join(scales)+'. Synthetic emulator only, screenshots need visual review.')
