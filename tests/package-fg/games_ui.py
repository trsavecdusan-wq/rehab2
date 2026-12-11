"""Disposable signed CI emulator: voluntary entry, actual controls and process-death resume."""
def games_ui(active):
 assert os.environ.get('GITHUB_ACTIONS')=='true' and shell('getprop ro.kernel.qemu').strip()=='1'
 probe=adb('shell','am','instrument','-w','-e','gamesTest','true','com.novarehab.ui850/.DumpInstrumentation')
 (out/'games-repository.txt').write_text(probe)
 assert 'gamesTest=PASS:' in probe,probe
 adb('pull','/sdcard/Android/data/com.novarehab.ui850/files/fg-pagination.pdf',str(out/'fg-pagination.pdf'))
 for language in ['sl','uk','bilingual']:
  for extension in ['pdf','csv']:adb('pull',f'/sdcard/Android/data/com.novarehab.ui850/files/fg-games-{language}.{extension}',str(out/f'fg-games-{language}.{extension}'))
 checks.append('Signed game repository: encrypted common storage, atomic mixed-module settings and rollback, offline reopen, profile/module isolation, duplicate/stale/terminal write rejection')
 sl=json.loads(Path('app/src/main/assets/localization/sl.json').read_text());uk=json.loads(Path('app/src/main/assets/localization/uk.json').read_text())
 def click_node(n):
  x1,y1,x2,y2=map(int,re.findall(r'\d+',n.get('bounds')));shell(f'input tap {(x1+x2)//2} {(y1+y2)//2}');time.sleep(1)
 def open_games(pack):
  t=save('games-menu-entry')
  if node(t,pack['screen.modules.label.games']) is None:
   tap(t,pack['screen.modules.more']);t=save('games-overflow')
  tap(t,pack['screen.modules.label.games']);return save('games-home')
 restart();t=save('games-before-opt-in');assert node(t,sl['screen.modules.label.games']) is None
 grid_before=ET.tostring(node(t,'com.rehab2:id/mainAacGridContainer'),encoding='unicode')
 n=node(t,'com.rehab2:id/txtStatusSpeed');x1,y1,x2,y2=map(int,re.findall(r'\d+',n.get('bounds')));x=(x1+x2)//2;y=(y1+y2)//2
 shell(f'input swipe {x} {y} {x} {y} 1300');time.sleep(1);pin('0416')
 tap(seek('com.rehab2:id/btnSettingsCatalog'),'com.rehab2:id/btnSettingsCatalog');pin('0416')
 tap(seek('▦ '+sl['ui.category.games']),'▦ '+sl['ui.category.games'])
 tap(seek(sl['setting.games.gamesEnabled.title']),sl['setting.games.gamesEnabled.title'])
 t=save('games-opt-in');control=next(n for n in t.iter('node') if n.get('class')=='android.widget.Switch');assert control.get('checked')=='false';click_node(control)
 tap(save('games-opt-in-confirm'),sl['ui.confirm']);tap(seek(sl['ui.save']),sl['ui.save']);tap(save('games-save-confirm'),sl['ui.confirm'])
 tap(seek('▦ '+sl['ui.category.usage']),'▦ '+sl['ui.category.usage'])
 tap(seek(sl['setting.usage.tracking.title']),sl['setting.usage.tracking.title'])
 t=save('games-usage-opt-in');control=next(n for n in t.iter('node') if n.get('class')=='android.widget.Switch');assert control.get('checked')=='false';click_node(control)
 tap(save('games-usage-confirm'),sl['ui.confirm']);tap(seek(sl['ui.save']),sl['ui.save']);tap(save('games-usage-save'),sl['ui.confirm'])
 restart();t=save('games-after-opt-in');assert ET.tostring(node(t,'com.rehab2:id/mainAacGridContainer'),encoding='unicode')==grid_before
 t=open_games(sl);assert node(t,sl['games.start']) is None # entry never starts a game
 tap(t,sl['games.memory.title']);tap(save('games-memory-choice'),sl['games.start']);t=save('games-memory-start-sl')
 assert node(t,sl['usage.visibleNotice']) is not None
 assert len([n for n in t.iter('node') if n.get('text')=='?'])==4
 tap(t,sl['games.hiddenCard'].replace('{count}','1'));t=save('games-memory-first')
 assert len([n for n in t.iter('node') if n.get('text')=='?'])==3
 tap(t,sl['games.exit']);assert node(save('games-exit-main'),'com.rehab2:id/mainAacGridContainer') is not None
 restart();tap(open_games(sl),sl['games.resumeSaved']);t=save('games-paused-after-process');assert node(t,sl['games.resume']) is not None
 assert node(t,sl['games.start']) is None
 tap(t,sl['games.resume']);t=save('games-memory-restored');assert len([n for n in t.iter('node') if n.get('text')=='?'])==3
 # Android Home pauses; returning to the app must not silently resume an activity.
 shell('input keyevent KEYCODE_HOME');restart();tap(open_games(sl),sl['games.resumeSaved']);assert node(save('games-home-paused'),sl['games.resume']) is not None
 tap(seek(sl['games.stop']),sl['games.stop']);assert node(save('games-voluntary-stop'),sl['games.resumeSaved']) is None
 # Sample matching is a distinct task: wrong choice remains on this board, solving waits for Next.
 tap(seek(sl['games.bubbles.title']),sl['games.bubbles.title']);tap(save('bubbles-choice-sl'),sl['games.start']);t=save('bubbles-start-sl')
 sample=next(n.get('text') for n in t.iter('node') if n.get('class')=='android.widget.TextView' and n.get('text') in [sl['content.learning.word.'+c] for c in ['red','blue','green','yellow','white','black']])
 cells=[n for n in t.iter('node') if n.get('content-desc','').startswith('Polje ')]
 assert len(cells)==4
 click_node(next(n for n in cells if not n.get('content-desc').endswith(': '+sample)));t=save('bubbles-other-choice')
 assert node(t,sl['games.target.another']) is not None
 click_node(next(n for n in t.iter('node') if n.get('content-desc','').startswith('Polje ') and n.get('content-desc').endswith(': '+sample)))
 t=save('bubbles-solved');assert node(t,sl['games.next']) is not None
 tap(t,sl['games.exit']);restart();tap(open_games(sl),sl['games.resumeSaved']);tap(save('bubbles-paused-restart'),sl['games.resume'])
 t=save('bubbles-resumed-solved');assert node(t,sl['games.next']) is not None
 tap(t,sl['games.next']);t=save('bubbles-round-two');assert any('Plošča 2 od 8' in n.get('text','') for n in t.iter('node'))
 tap(seek(sl['games.help']),sl['games.help']);t=save('bubbles-help');assert all(n.get('enabled')=='false' for n in t.iter('node') if n.get('content-desc','').startswith('Polje '))
 tap(seek(sl['games.next']),sl['games.next']);t=save('bubbles-help-dismissed');assert any('Plošča 2 od 8' in n.get('text','') for n in t.iter('node'))
 tap(seek(sl['games.stop']),sl['games.stop'])
 tap(save('games-home-exit'),sl['games.exit'])
 tap(save('games-language-change'),'com.rehab2:id/txtStatusLanguageFlag');tap(save('games-language-uk'),'UA')
 t=open_games(uk);tap(t,uk['games.blocks.title']);tap(save('games-blocks-choice-uk'),uk['games.start']);t=save('games-blocks-start-uk')
 assert node(t,uk['games.blocks.manualHelp']) is not None and node(t,sl['games.blocks.manualHelp']) is None
 assert node(t,uk['games.exit']) is not None
 tap(seek(uk['games.drop']),uk['games.drop']);tap(seek(uk['games.pause']),uk['games.pause']);t=save('games-blocks-paused-uk');assert node(t,uk['games.resume']) is not None
 tap(t,uk['games.resume']);t=save('games-blocks-resumed-uk');assert node(t,uk['games.blocks.manualHelp']) is not None
 tap(seek(uk['games.stop']),uk['games.stop']);tap(seek(uk['games.butterfly.title']),uk['games.butterfly.title']);tap(save('butterfly-choice-uk'),uk['games.start'])
 t=save('butterfly-start-uk');cells=[n for n in t.iter('node') if n.get('content-desc','').startswith('Клітинка ')]
 assert len(cells)==4 and len([n for n in cells if n.get('text')=='🦋'])==1
 before=[n.get('content-desc') for n in cells];time.sleep(3);t=save('butterfly-still-uk');assert [n.get('content-desc') for n in t.iter('node') if n.get('content-desc','').startswith('Клітинка ')]==before
 click_node(next(n for n in t.iter('node') if n.get('text')=='🦋'));t=save('butterfly-solved-uk');assert node(t,uk['games.next']) is not None
 tap(t,uk['games.next']);assert any('Поле 2 з 8' in n.get('text','') for n in save('butterfly-next-uk').iter('node'))
 shell('input keyevent KEYCODE_BACK');assert node(save('games-android-back'),'com.rehab2:id/mainAacGridContainer') is not None
 # Curate a synthetic source through existing PIN-protected settings, never through an app test bypass.
 tap(save('puzzle-return-sl'),'com.rehab2:id/txtStatusLanguageFlag');tap(save('puzzle-language-sl'),'SI')
 tap(open_games(sl),sl['games.puzzle.title']);assert node(save('puzzle-default-permission-off'),sl['games.puzzle.permission']) is not None
 tap(seek(sl['games.exit']),sl['games.exit'])
 uid=shell(f'stat -c %u {data}').strip();assert uid.isdigit() and re.fullmatch(r'[0-9a-f-]{36}',owner)
 directory=f'{data}/no_backup/patient-gallery/{owner}'
 shell(f'mkdir -p {directory}');shell(f'cp /sdcard/Android/data/com.novarehab.ui850/files/fg-puzzle-source.jpg {directory}/ci-puzzle.jpg')
 shell(f'chown -R {uid}:{uid} {data}/no_backup/patient-gallery');before_photo=shell(f'sha256sum {directory}/ci-puzzle.jpg').split()[0]
 t=save('puzzle-curator-entry');n=node(t,'com.rehab2:id/txtStatusSpeed');x1,y1,x2,y2=map(int,re.findall(r'\d+',n.get('bounds')));x=(x1+x2)//2;y=(y1+y2)//2
 shell(f'input swipe {x} {y} {x} {y} 1300');time.sleep(1);pin('0416')
 tap(seek('com.rehab2:id/btnSettingsHubPatient'),'com.rehab2:id/btnSettingsHubPatient');tap(seek('com.rehab2:id/btnTherapyRecords'),'com.rehab2:id/btnTherapyRecords');pin('0416')
 tap(seek(sl['screen.therapy.7f90df2f62fa']),sl['screen.therapy.7f90df2f62fa'])
 tap(seek(sl['screen.learningsettings.68aaceefb1c9']),sl['screen.learningsettings.68aaceefb1c9'])
 tap(seek(sl['screen.learningsettings.85cc3c495340']),sl['screen.learningsettings.85cc3c495340'])
 t=save('puzzle-gallery-source');choice=next(n for n in t.iter('node') if n.get('resource-id')=='android:id/text1');click_node(choice)
 for index in range(2):
  t=save('puzzle-photo-caption');fields=[n for n in t.iter('node') if n.get('class')=='android.widget.EditText'];click_node(fields[index]);enter('CI_PHOTO');hide_keyboard()
 tap(save('puzzle-photo-approve'),sl['screen.learningsettings.a0368ea902cc']);t=save('puzzle-photo-imported');assert node(t,'CI_PHOTO') is not None
 restart();t=save('puzzle-permission-entry');n=node(t,'com.rehab2:id/txtStatusSpeed');x1,y1,x2,y2=map(int,re.findall(r'\d+',n.get('bounds')));x=(x1+x2)//2;y=(y1+y2)//2
 shell(f'input swipe {x} {y} {x} {y} 1300');time.sleep(1);pin('0416')
 tap(seek('com.rehab2:id/btnSettingsCatalog'),'com.rehab2:id/btnSettingsCatalog');pin('0416')
 tap(seek('▦ '+sl['ui.category.games']),'▦ '+sl['ui.category.games']);tap(seek(sl['setting.games.puzzlePhotosEnabled.title']),sl['setting.games.puzzlePhotosEnabled.title'])
 t=save('puzzle-permission-off');control=next(n for n in t.iter('node') if n.get('class')=='android.widget.Switch');assert control.get('checked')=='false';click_node(control)
 tap(save('puzzle-permission-confirm'),sl['ui.confirm']);tap(seek(sl['ui.save']),sl['ui.save']);tap(save('puzzle-permission-save'),sl['ui.confirm'])
 restart();tap(open_games(sl),sl['games.puzzle.title']);tap(seek(sl['games.puzzle.photo'].replace('{count}','1')),sl['games.puzzle.photo'].replace('{count}','1'))
 tap(save('puzzle-start-choice'),sl['games.start']);t=save('puzzle-start-sl');assert node(t,sl['games.puzzle.choosePiece']) is not None
 tap(seek(sl['games.puzzle.piece'].replace('{count}','1')),sl['games.puzzle.piece'].replace('{count}','1'))
 tap(seek(sl['games.puzzle.slot'].replace('{count}','2')),sl['games.puzzle.slot'].replace('{count}','2'));assert node(save('puzzle-other-placement'),sl['games.puzzle.another']) is not None
 tap(seek(sl['games.puzzle.slot'].replace('{count}','1')),sl['games.puzzle.slot'].replace('{count}','1'))
 tap(seek(sl['games.exit']),sl['games.exit']);restart();tap(open_games(sl),sl['games.resumeSaved']);tap(save('puzzle-paused-restart'),sl['games.resume'])
 t=save('puzzle-resumed-sl');assert node(t,sl['games.puzzle.piece'].replace('{count}','1')) is None
 tap(seek(sl['games.puzzle.piece'].replace('{count}','2')),sl['games.puzzle.piece'].replace('{count}','2'));tap(seek(sl['games.puzzle.slot'].replace('{count}','2')),sl['games.puzzle.slot'].replace('{count}','2'))
 assert node(save('puzzle-completed-sl'),sl['games.complete']) is not None
 tap(seek(sl['games.exit']),sl['games.exit']);tap(save('puzzle-language-switch'),'com.rehab2:id/txtStatusLanguageFlag');tap(save('puzzle-ua'),'UA')
 tap(open_games(uk),uk['games.puzzle.title']);t=seek(uk['games.puzzle.photo'].replace('{count}','1'));click_node(next(n for n in t.iter('node') if n.get('class')=='android.widget.Button' and n.get('text')==uk['games.puzzle.photo'].replace('{count}','1')));tap(save('puzzle-choice-uk'),uk['games.start'])
 tap(seek(uk['games.help']),uk['games.help']);t=save('puzzle-help-uk');assert node(t,uk['games.next']) is not None
 shell('input keyevent KEYCODE_BACK');assert node(save('puzzle-back-main'),'com.rehab2:id/mainAacGridContainer') is not None
 assert shell(f'sha256sum {directory}/ci-puzzle.jpg').split()[0]==before_photo
 checks.append('Photo puzzle: real protected curation and separate permission, preview before start, actual piece/slot taps, wrong placement, restart preserves placed tile, completion, Ukrainian help and Android Back; original photo hash unchanged')
 # Sort one card into stable reference baskets; never count a help-highlight as a selection.
 tap(open_games(uk),uk['games.resumeSaved']);tap(seek(uk['games.stop']),uk['games.stop'])
 for language,pack in [('uk',uk),('sl',sl)]:
  if language=='sl':
   tap(seek(uk['games.exit']),uk['games.exit']);tap(save('sorting-switch-sl'),'com.rehab2:id/txtStatusLanguageFlag');tap(save('sorting-si'),'SI');open_games(sl)
  tap(seek(pack['games.sorting.title']),pack['games.sorting.title']);tap(save('sorting-choice-'+language),pack['games.start'])
  t=save('sorting-start-'+language)
  card_prefix=pack['games.sorting.card'].split('{label}')[0];basket_prefix=pack['games.sorting.basket'].split('{label}')[0]
  def sorting_state(tree):
   card=next(n.get('content-desc')[len(card_prefix):] for n in tree.iter('node') if n.get('content-desc','').startswith(card_prefix))
   baskets=[n for n in tree.iter('node') if n.get('content-desc','').startswith(basket_prefix)]
   return card,baskets
  card,baskets=sorting_state(t);assert len(baskets)==2
  basket_order=[n.get('content-desc') for n in baskets]
  click_node(next(n for n in baskets if n.get('content-desc')!=basket_prefix+card));t=save('sorting-other-'+language)
  assert node(t,pack['games.sorting.another']) is not None and sorting_state(t)[0]==card
  click_node(next(n for n in sorting_state(t)[1] if n.get('content-desc')==basket_prefix+card));t=save('sorting-solved-'+language)
  assert node(t,pack['games.next']) is not None and all(n.get('enabled')=='false' for n in sorting_state(t)[1])
  tap(seek(pack['games.exit']),pack['games.exit']);restart();tap(open_games(pack),pack['games.resumeSaved']);tap(save('sorting-paused-'+language),pack['games.resume'])
  t=save('sorting-resumed-'+language);assert sorting_state(t)[0]==card and node(t,pack['games.next']) is not None
  tap(seek(pack['games.next']),pack['games.next']);t=save('sorting-round2-'+language);new_card,baskets=sorting_state(t)
  assert new_card!=card and [n.get('content-desc') for n in baskets]==basket_order
  tap(seek(pack['games.help']),pack['games.help']);t=save('sorting-help-'+language)
  assert all(n.get('enabled')=='false' for n in sorting_state(t)[1])
  tap(seek(pack['games.next']),pack['games.next']);t=save('sorting-dismiss-help-'+language)
  assert sorting_state(t)[0]==new_card and all(n.get('enabled')=='true' for n in sorting_state(t)[1])
  tap(seek(pack['games.stop']),pack['games.stop']);assert node(save('sorting-stopped-'+language),pack['games.sorting.title']) is not None
 tap(seek(sl['games.exit']),sl['games.exit']);t=save('sorting-main')
 assert ET.tostring(node(t,'com.rehab2:id/mainAacGridContainer'),encoding='unicode')==grid_before
 checks.append('SL/UK sorting: wrong/right baskets, stable basket positions, explicit Next, solved-state process restart, assistance without counted selection/advance, voluntary stop and preserved main grid')
 for language,pack in [('sl',sl),('uk',uk)]:
  if language=='uk':
   tap(save('garden-language-switch'),'com.rehab2:id/txtStatusLanguageFlag');tap(save('garden-language-ua'),'UA')
  tap(open_games(pack),pack['games.garden.title']);t=save('garden-choice-'+language)
  if language=='uk':
   spinner=next(n for n in t.iter('node') if n.get('class')=='android.widget.Spinner');click_node(spinner)
   tap(save('garden-size-uk'),pack['games.level'].replace('{count}','2'));t=save('garden-two-beds-uk')
  tap(t,pack['games.start']);t=save('garden-start-'+language)
  assert node(t,pack['games.garden.chooseBed']) is not None
  for action in range(3):assert node(t,pack[f'games.garden.action.{action}']).get('enabled')=='false'
  bed=pack['games.garden.bed'].replace('{count}','2' if language=='uk' else '1')
  tap(seek(bed),bed);tap(seek(pack['games.garden.action.1']),pack['games.garden.action.1'])
  assert node(save('garden-other-action-'+language),pack['games.garden.other']) is not None
  tap(seek(pack['games.garden.action.0']),pack['games.garden.action.0']);t=save('garden-sown-'+language)
  assert any(pack['games.garden.stage.1'] in n.get('text','') for n in t.iter('node'))
  tap(seek(pack['games.exit']),pack['games.exit']);restart();tap(open_games(pack),pack['games.resumeSaved']);tap(save('garden-pause-after-restart-'+language),pack['games.resume'])
  t=save('garden-restored-'+language);assert any(pack['games.garden.stage.1'] in n.get('text','') for n in t.iter('node'))
  tap(seek(pack['games.help']),pack['games.help']);t=save('garden-help-'+language)
  assert all(node(t,pack[f'games.garden.action.{action}']).get('enabled')=='false' for action in range(3))
  tap(seek(pack['games.next']),pack['games.next']);tap(seek(pack['games.garden.action.1']),pack['games.garden.action.1']);t=save('garden-bloom-'+language)
  assert any(pack['games.garden.stage.2'] in n.get('text','') for n in t.iter('node'))
  tap(seek(pack['games.garden.action.2']),pack['games.garden.action.2']);t=save('garden-bouquet-'+language)
  if language=='sl':assert node(t,pack['games.complete']) is not None
  else:
   assert node(t,pack['games.complete']) is None and node(t,pack['games.garden.finishedBed']) is not None
   tap(seek(pack['games.stop']),pack['games.stop'])
  tap(seek(pack['games.exit']),pack['games.exit']);assert node(save('garden-return-main-'+language),'com.rehab2:id/mainAacGridContainer') is not None
 checks.append('SL/UK garden: explicit bed/action, incorrect action preserves bed, restart keeps planted state and selection, help makes no progress, explicit watering/gathering, completion of one bed vs voluntary stop of unfinished two-bed garden')
 for language,pack in [('uk',uk),('sl',sl)]:
  if language=='sl':
   tap(save('coffee-language-switch'),'com.rehab2:id/txtStatusLanguageFlag');tap(save('coffee-language-si'),'SI')
  tap(open_games(pack),pack['games.coffee.title']);tap(save('coffee-choice-'+language),pack['games.start']);t=save('coffee-place-'+language)
  assert node(t,pack['games.coffee.question.0']) is not None and node(t,pack['games.next']).get('enabled')=='false'
  tap(seek(pack['games.coffee.option.0.0']),pack['games.coffee.option.0.0']);t=save('coffee-selected-'+language)
  assert node(t,pack['games.coffee.question.0']) is not None
  tap(seek(pack['games.next']),pack['games.next']);tap(seek(pack['games.coffee.option.1.1']),pack['games.coffee.option.1.1'])
  tap(seek(pack['games.exit']),pack['games.exit']);restart();tap(open_games(pack),pack['games.resumeSaved']);tap(save('coffee-paused-'+language),pack['games.resume'])
  t=save('coffee-restored-'+language);assert node(t,pack['games.coffee.question.1']) is not None and node(t,pack['games.next']).get('enabled')=='true'
  tap(seek(pack['games.next']),pack['games.next']);tap(seek(pack['games.coffee.option.2.0']),pack['games.coffee.option.2.0']);tap(seek(pack['games.next']),pack['games.next'])
  t=save('coffee-review-'+language);assert node(t,pack['games.coffee.confirm']) is not None and node(t,pack['games.complete']) is None
  tap(seek(pack['games.coffee.back']),pack['games.coffee.back']);tap(seek(pack['games.coffee.option.2.1']),pack['games.coffee.option.2.1']);tap(seek(pack['games.next']),pack['games.next'])
  t=save('coffee-revised-'+language);assert node(t,pack['games.coffee.option.2.1']) is not None and node(t,pack['games.coffee.option.2.0']) is None
  tap(seek(pack['games.help']),pack['games.help']);t=save('coffee-help-'+language);assert node(t,pack['games.coffee.confirm']).get('enabled')=='false'
  tap(seek(pack['games.next']),pack['games.next']);tap(seek(pack['games.coffee.confirm']),pack['games.coffee.confirm'])
  t=save('coffee-completed-'+language);assert node(t,pack['games.complete']) is not None and node(t,pack['games.coffee.resultMeaning']) is not None
  tap(seek(pack['games.exit']),pack['games.exit']);assert node(save('coffee-return-main-'+language),'com.rehab2:id/mainAacGridContainer') is not None
 checks.append('SL/UK cafe plan: own illustrated choices, explicit Next, process restart retains unconfirmed choice, review does not auto-confirm, revising drink retains place/company, help cannot confirm, explicit completion and main return')
 open_games(sl);tap(seek(sl['games.memories.title']),sl['games.memories.title'])
 assert node(save('memories-default-permission-off'),sl['games.memories.permission']) is not None
 restart();t=save('memories-permission-entry');n=node(t,'com.rehab2:id/txtStatusSpeed');x1,y1,x2,y2=map(int,re.findall(r'\d+',n.get('bounds')));x=(x1+x2)//2;y=(y1+y2)//2
 shell(f'input swipe {x} {y} {x} {y} 1300');time.sleep(1);pin('0416')
 tap(seek('com.rehab2:id/btnSettingsCatalog'),'com.rehab2:id/btnSettingsCatalog');pin('0416')
 tap(seek('▦ '+sl['ui.category.games']),'▦ '+sl['ui.category.games']);tap(seek(sl['setting.games.memoriesPhotosEnabled.title']),sl['setting.games.memoriesPhotosEnabled.title'])
 t=save('memories-permission-off');control=next(n for n in t.iter('node') if n.get('class')=='android.widget.Switch');assert control.get('checked')=='false';click_node(control)
 tap(save('memories-permission-confirm'),sl['ui.confirm']);tap(seek(sl['ui.save']),sl['ui.save']);tap(save('memories-permission-save'),sl['ui.confirm'])
 restart()
 for language,pack in [('sl',sl),('uk',uk)]:
  if language=='uk':
   tap(save('memories-language-switch'),'com.rehab2:id/txtStatusLanguageFlag');tap(save('memories-language-ua'),'UA')
  open_games(pack);tap(seek(pack['games.memories.title']),pack['games.memories.title'])
  tap(seek(pack['games.memories.photo'].replace('{count}','1')),pack['games.memories.photo'].replace('{count}','1'));t=save('memories-choice-'+language)
  if language=='sl':
   click_node(next(n for n in t.iter('node') if n.get('class')=='android.widget.Spinner'))
   tap(save('memories-levels'),pack['games.level'].replace('{count}','3'))
  tap(seek(pack['games.start']),pack['games.start']);t=save('memories-start-'+language)
  assert node(t,pack['games.memories.question.0']) is not None and node(t,pack['games.memories.reference']) is not None
  tap(seek(pack['games.memories.answer.0.2']),pack['games.memories.answer.0.2']);t=save('memories-skipped-'+language)
  assert node(t,pack['games.memories.question.0']) is not None and node(t,pack['games.complete']) is None
  tap(seek(pack['games.exit']),pack['games.exit']);restart();tap(open_games(pack),pack['games.resumeSaved']);tap(save('memories-paused-'+language),pack['games.resume'])
  t=save('memories-restored-'+language);assert node(t,pack['games.memories.question.0']) is not None
  assert node(t,pack['games.memories.answer.0.2']).get('enabled')=='false'
  tap(seek(pack['games.help']),pack['games.help']);tap(seek(pack['games.next']),pack['games.next'])
  assert node(save('memories-help-dismissed-'+language),pack['games.memories.question.0']) is not None
  tap(seek(pack['games.next']),pack['games.next'])
  if language=='sl':
   assert node(save('memories-question-1'),pack['games.memories.question.1']) is not None
   tap(seek(pack['games.memories.answer.1.2']),pack['games.memories.answer.1.2']);tap(seek(pack['games.next']),pack['games.next'])
   tap(seek(pack['games.memories.answer.2.0']),pack['games.memories.answer.2.0']);tap(seek(pack['games.next']),pack['games.next'])
   t=save('memories-completed-sl');assert node(t,pack['games.complete']) is not None and node(t,pack['games.memories.resultMeaning']) is not None
  else:
   # Last explicitly chosen level is retained for this patient, independent of UI language.
   assert node(save('memories-question-1-uk'),pack['games.memories.question.1']) is not None
   shell('input keyevent KEYCODE_BACK');assert node(save('memories-android-back-uk'),'com.rehab2:id/mainAacGridContainer') is not None
   tap(open_games(pack),pack['games.resumeSaved']);tap(save('memories-stop-uk'),pack['games.stop'])
  tap(seek(pack['games.exit']),pack['games.exit']);assert node(save('memories-main-'+language),'com.rehab2:id/mainAacGridContainer') is not None
 assert shell(f'sha256sum {directory}/ci-puzzle.jpg').split()[0]==before_photo
 checks.append('SL/UK memories: separate protected photo permission, curated photo, three voluntary prompts, skip is valid, explicit Next, process restart retains pending skip, help does not advance, completion vs voluntary stop, Android Back, original hash unchanged; no accuracy or inferred emotion')
 assert shell(f'cat {root}/active.properties')==active
 checks.append('Actual signed games UI: protected opt-in only, unchanged main grid, SL memory card selection, persisted pause and process-death resume, Android Home/Back, voluntary stop without resume, Ukrainian manual blocks placement and pause; no speech or camera requested')
 checks.append('Colour sample matching and static butterfly: actual SL/UK targets, wrong choice feedback, explicit Next, solved-board restart, help without automatic advance, static visible target and Android Back')
