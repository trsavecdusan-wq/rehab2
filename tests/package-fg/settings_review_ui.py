"""Disposable signed emulator: actual protected guide, confirmed save, restart and reviewed PDF share."""
def settings_review_ui(active):
 assert os.environ.get('GITHUB_ACTIONS')=='true' and shell('getprop ro.kernel.qemu').strip()=='1'
 probe=adb('shell','am','instrument','-w','-e','settingsReviewTest','true','com.novarehab.ui850/.DumpInstrumentation')
 (out/'settings-review-native.txt').write_text(probe);assert 'settingsReviewTest=PASS:' in probe,probe
 selected=adb('shell','am','instrument','-w','-e','selectedTemplateTest','true','com.novarehab.ui850/.DumpInstrumentation')
 (out/'selected-template-native.txt').write_text(selected);assert 'selectedTemplateTest=PASS installed APK:' in selected,selected
 for lang in ['sl','uk','bilingual']:adb('pull',f'/sdcard/Android/data/com.novarehab.ui850/files/fg-review-{lang}.pdf',str(out/f'fg-review-{lang}.pdf'))
 for lang in ['sl','uk','bilingual','original']:adb('pull',f'/sdcard/Android/data/com.novarehab.ui850/files/fg-history-{lang}.pdf',str(out/f'fg-history-{lang}.pdf'))
 for lang in ['sl','uk','bilingual','empty']:adb('pull',f'/sdcard/Android/data/com.novarehab.ui850/files/fg-period-{lang}.pdf',str(out/f'fg-period-{lang}.pdf'))
 sl=json.loads(Path('app/src/main/assets/localization/sl.json').read_text());uk=json.loads(Path('app/src/main/assets/localization/uk.json').read_text())
 restart();grid=node(save('review-grid-before'),'com.rehab2:id/mainAacGridContainer');positions=[(n.get('resource-id'),n.get('text')) for n in grid.iter('node')]
 checked_appearance=set()
 def check_hub_navigation(code,compact=False):
  label=('compact-' if compact else '')+'hub-'+code
  t=save(label);exit_id='com.rehab2:id/btnExitSettingsToMain';back_id='com.rehab2:id/btnBackSettings'
  exit_node=node(t,exit_id);assert exit_node is not None
  assert node(t,back_id) is None,'Hub must not offer a redundant Back'
  hub_bounds=exit_node.get('bounds')
  for section in ['Patient','Speech','Communicator']:
   target='com.rehab2:id/btnSettingsHub'+section;tap(seek(target),target)
   t=save(label+'-'+section.lower());back=node(t,back_id);exit_node=node(t,exit_id)
   assert back is not None and exit_node is not None
   bounds=back.get('bounds');exit_bounds=exit_node.get('bounds')
   x1,y1,x2,y2=map(int,re.findall(r'\d+',bounds));assert y2-y1 >= (128 if compact else 64)
   # Scroll inside the section, leaving both navigation actions fixed and usable.
   scroll=node(t,'com.rehab2:id/settingsScrollView');sx1,sy1,sx2,sy2=map(int,re.findall(r'\d+',scroll.get('bounds')))
   pack=sl if code=='sl' else uk
   assert back.get('text')==pack['ui.back'] and exit_node.get('text')==pack['ui.mainScreen']
   assert back.get('content-desc')==pack['screen.settings.back']
   if compact:
    # 956 was clickable but wrapped full destination names into many broken lines.
    # Enlarged text must leave a usable area for the actual settings below.
    for action in (back,exit_node):
     ax1,ay1,ax2,ay2=map(int,re.findall(r'\d+',action.get('bounds')))
     assert 128<=ay2-ay1<=224,('Navigation too tall at 360dp/font1.3',action.get('text'),action.get('bounds'))
    assert sy2-sy1>=600,('Too little space for settings',scroll.get('bounds'))
   for _ in range(2):shell(f'input swipe {(sx1+sx2)//2} {sy2-30} {(sx1+sx2)//2} {sy1+30} 250')
   t=save(label+'-'+section.lower()+'-scrolled')
   assert node(t,back_id).get('bounds')==bounds and node(t,exit_id).get('bounds')==exit_bounds
   tap(t,back_id);t=save(label+'-'+section.lower()+'-returned')
   assert node(t,back_id) is None and node(t,exit_id).get('bounds')==hub_bounds
  checks.append(label+': existing patient/speech/communicator routes; fixed Back and communicator exit after scrolling, no settings changed')
 def open_guide(pack):
  t=save('review-settings-entry');n=node(t,'com.rehab2:id/txtStatusSpeed');x1,y1,x2,y2=map(int,re.findall(r'\d+',n.get('bounds')));x=(x1+x2)//2;y=(y1+y2)//2
  shell(f'input swipe {x} {y} {x} {y} 1300');time.sleep(1);pin('0416')
  code='sl' if pack is sl else 'uk'
  if code not in checked_appearance:check_hub_navigation(code)
  tap(seek('com.rehab2:id/btnSettingsCatalog'),'com.rehab2:id/btnSettingsCatalog');pin('0416')
  code='sl' if pack is sl else 'uk'
  if code not in checked_appearance:
   checked_appearance.add(code)
   t=save('appearance-home-'+code);back=node(t,pack['ui.back']);assert back is not None
   bounds=back.get('bounds');x1,y1,x2,y2=map(int,re.findall(r'\d+',bounds))
   density=int(re.findall(r'\d+',shell('wm density'))[-1])/160
   assert y2-y1>=64*density-1,('Small back target',bounds,density)
   tap(seek('? '+pack['ui.settingsHelp']),'? '+pack['ui.settingsHelp'])
   t=save('help-home-'+code);assert node(t,pack['ui.settingsHelpInfo']) is not None
   tap(t,pack['ui.settingsHelpQuestion']);enter('learning.enabled');hide_keyboard()
   tap(seek(pack['ui.settingsHelpFind']),pack['ui.settingsHelpFind'])
   title=pack['setting.learning.enabled.title'];tap(seek(title),title)
   t=save('help-real-setting-'+code);assert pack['ui.default'] in ET.tostring(t,encoding='unicode')
   tap(t,pack['ui.cancel']);tap(seek(pack['ui.menu']),pack['ui.menu'])
   tap(seek('? '+pack['ui.settingsHelp']),'? '+pack['ui.settingsHelp'])
   tap(seek(pack['ui.settingsHelpSpeak']),pack['ui.settingsHelpSpeak'])
   t=save('help-speech-notice-'+code);assert pack['ui.settingsHelpSpeechNotice'] in ET.tostring(t,encoding='unicode')
   tap(t,pack['ui.cancel']) # Do not contact a speech provider or record audio in CI.
   tap(seek(pack['ui.settingsHelpQuestion']),pack['ui.settingsHelpQuestion']);enter('unknown_xxzz7788');hide_keyboard()
   tap(seek(pack['ui.settingsHelpFind']),pack['ui.settingsHelpFind'])
   assert node(seek(pack['ui.settingsHelpUnknown']),pack['ui.settingsHelpUnknown']) is not None
   save('help-unknown-'+code);tap(seek(pack['ui.menu']),pack['ui.menu'])
   tap(seek('? '+pack['ui.settingsHelp']),'? '+pack['ui.settingsHelp'])
   title=pack['help.settings.languages.title'];tap(seek(title),title)
   t=save('help-language-topic-'+code);assert node(t,pack['help.settings.languages.body']) is not None
   tap(seek(pack['ui.settingsHelpOpen']),pack['ui.settingsHelpOpen'])
   assert node(seek(pack['setting.learning.instructionLanguage.title']),pack['setting.learning.instructionLanguage.title']) is not None
   tap(seek(pack['ui.menu']),pack['ui.menu'])
   checks.append('Offline help '+code+': real catalog editor, cancelled speech notice, honest unknown query, actual language destination; no writes or microphone use')
   label='▦ '+pack['ui.category.learning'];t=seek(label);assert node(t,pack['ui.back']).get('bounds')==bounds
   save('appearance-categories-'+code);tap(t,label)
   t=save('appearance-catalog-'+code);tap(t,pack['ui.search']);enter('no_such_setting_938');hide_keyboard()
   t=save('appearance-no-results-'+code);assert node(t,pack['ui.noSearchResults']) is not None
   tap(t,pack['ui.search']);shell('input keyevent KEYCODE_MOVE_END')
   for _ in 'no_such_setting_938':shell('input keyevent KEYCODE_DEL')
   enter('learning.enabled');hide_keyboard();t=save('appearance-search-'+code)
   title=pack['setting.learning.enabled.title'];card=node(t,title);assert card is not None
   assert sum(n.get('class')=='android.widget.Button' and n.get('content-desc')==title for n in t.iter('node'))==1
   tap(t,title);t=save('appearance-help-'+code);assert pack['ui.default'] in ET.tostring(t,encoding='unicode')
   tap(t,pack['ui.cancel']);t=save('appearance-search-return-'+code)
   # Returning from the editor must preserve the filter, not expose the whole category.
   search=node(t,pack['ui.search']);assert search is not None and search.get('text')=='learning.enabled'
   assert sum(n.get('class')=='android.widget.Button' and n.get('content-desc')==title for n in t.iter('node'))==1
   tap(seek(pack['ui.menu']),pack['ui.menu'])
   t=seek('◉ '+pack['ui.guide']);assert node(t,pack['ui.back']).get('bounds')==bounds
   save('appearance-footer-navigation-'+code)
   tap(seek('▤ '+pack['ui.export']),'▤ '+pack['ui.export'])
   tap(seek(pack['ui.templateExport']),pack['ui.templateExport']);t=save('template-selection-empty-'+code)
   assert node(t,pack['ui.confirm']).get('enabled')=='false'
   assert not any(n.get('checked')=='true' for n in t.iter('node') if n.get('class')=='android.widget.CheckBox')
   tap(t,pack['ui.cancel']);tap(seek(pack['ui.templateExport']),pack['ui.templateExport'])
   title=pack['setting.learning.enabled.title'];tap(seek(title),title)
   t=save('template-selection-one-'+code);assert node(t,pack['ui.confirm']).get('enabled')=='true'
   tap(t,pack['ui.confirm']);t=save('template-language-'+code)
   tap(t,pack['ui.languageName']);seek('REHAB-template.csv');t=save('template-save-chooser-'+code)
   assert 'REHAB-template.csv' in ET.tostring(t,encoding='unicode')
   assert any('documentsui' in n.get('package','') for n in t.iter('node'))
   hide_keyboard();shell('input keyevent KEYCODE_BACK') # Cancel SAF; no template file sent or saved.
   tap(seek(pack['ui.menu']),pack['ui.menu'])
   checks.append('Selected template '+code+': empty selection disabled, explicit field, language, real save chooser and cancellation without changing settings')
  tap(seek('◉ '+pack['ui.guide']),'◉ '+pack['ui.guide'])
 open_guide(sl);t=save('review-step-one');assert sl['setting.learning.enabled.title'] in ET.tostring(t,encoding='unicode')
 assert sl['ui.default'] in ET.tostring(t,encoding='unicode');tap(seek(sl['ui.new']),sl['ui.new'])
 t=save('review-edit');control=next(n for n in t.iter('node') if n.get('class')=='android.widget.Switch');assert control.get('checked')=='true'
 x1,y1,x2,y2=map(int,re.findall(r'\d+',control.get('bounds')));shell(f'input tap {(x1+x2)//2} {(y1+y2)//2}')
 tap(save('review-edit-stage'),sl['ui.confirm']);tap(seek(sl['ui.next']),sl['ui.next']);tap(save('review-confirm'),sl['ui.confirm'])
 t=save('review-step-two');assert sl['setting.learning.instructionLanguage.title'] in ET.tostring(t,encoding='unicode')
 tap(seek(sl['ui.skip']),sl['ui.skip']);t=save('review-step-three');assert sl['setting.learning.wordLanguage.title'] in ET.tostring(t,encoding='unicode')
 tap(seek(sl['ui.pause']),sl['ui.pause']);restart();open_guide(sl)
 t=save('review-resumed');assert sl['setting.learning.wordLanguage.title'] in ET.tostring(t,encoding='unicode')
 tap(seek(sl['ui.finish']),sl['ui.finish']);t=save('review-partial-summary')
 assert node(seek(sl['ui.reviewReviewed']+': 1'),sl['ui.reviewReviewed']+': 1') is not None
 assert node(seek(sl['ui.reviewPdf']),sl['ui.reviewPdf']) is not None
 tap(seek(sl['ui.reviewPdf']),sl['ui.reviewPdf']);tap(save('review-pdf-language'),sl['ui.confirm'])
 t=save('review-pdf-preview');assert node(t,sl['ui.savePdf']) is not None
 tap(t,sl['ui.sharePdf']);t=save('review-share-notice');assert sl['ui.sharePdfHelp'] in ET.tostring(t,encoding='unicode')
 tap(t,sl['ui.confirm']);t=save('review-share-chooser')
 # Actual Android chooser, not a toast/error claiming success. No recipient is selected.
 assert any(n.get('package') in ['android','com.android.intentresolver'] for n in t.iter('node'))
 shell('input keyevent KEYCODE_BACK');shell('input keyevent KEYCODE_BACK');restart()
 tap(save('review-language'),'com.rehab2:id/txtStatusLanguageFlag');tap(save('review-language-uk'),'UA');open_guide(uk)
 assert node(save('review-summary-uk'),uk['ui.reviewSummary']) is not None
 tap(seek(uk['ui.reviewResume']),uk['ui.reviewResume']);t=save('review-resume-uk');assert uk['setting.learning.wordLanguage.title'] in ET.tostring(t,encoding='unicode')
 tap(seek(uk['ui.pause']),uk['ui.pause']);restart()
 tap(save('review-language-back'),'com.rehab2:id/txtStatusLanguageFlag');tap(save('review-language-sl'),'SI')
 after=node(save('review-grid-after'),'com.rehab2:id/mainAacGridContainer');assert positions==[(n.get('resource-id'),n.get('text')) for n in after.iter('node')]
 assert shell(f'cat {root}/active.properties')==active
 checks.append('Guide: PIN, explicit value confirmation, independent skip, process-death resume, partial summary, document-language picker, real PDF preview/share chooser without sending; SL/UK and unchanged UUID/grid')
 checks.append('Settings appearance SL/UK: fixed Back at top after scrolling, 64 dp target, category entry, real filtered search, empty search explanation and cancellable help')
 history_scope=dict(globals());exec(Path('tests/package-fg/settings_history_ui.py').read_text(),history_scope)
 history_scope['settings_history_ui'](active)
 # Small portrait viewport and enlarged system text, only on the disposable emulator.
 # No patient preference is changed; restore the emulator display in all outcomes.
 original_font=shell('settings get system font_scale').strip()
 try:
  shell('wm size 720x1280');shell('wm density 320');shell('settings put system font_scale 1.3')
  for code,pack in [('sl',sl),('uk',uk)]:
   restart()
   if code=='uk':
    tap(save('compact-language'),'com.rehab2:id/txtStatusLanguageFlag');tap(save('compact-language-uk'),'UA')
   t=save('compact-entry-'+code);n=node(t,'com.rehab2:id/txtStatusSpeed');assert n is not None
   x1,y1,x2,y2=map(int,re.findall(r'\d+',n.get('bounds')));x=(x1+x2)//2;y=(y1+y2)//2
   shell(f'input swipe {x} {y} {x} {y} 1300');time.sleep(1);pin('0416')
   check_hub_navigation(code,compact=True)
   tap(seek('com.rehab2:id/btnSettingsCatalog'),'com.rehab2:id/btnSettingsCatalog');pin('0416')
   t=save('compact-center-'+code);back=node(t,pack['ui.back']);assert back is not None
   bounds=back.get('bounds');x1,y1,x2,y2=map(int,re.findall(r'\d+',bounds))
   assert x1>=0 and x2<=720 and y2-y1>=128 and y2<900,('Compact back target',bounds)
   label='▦ '+pack['ui.category.learning'];t=seek(label)
   assert node(t,pack['ui.back']).get('bounds')==bounds
   save('compact-category-'+code);tap(t,label)
   title=pack['setting.learning.enabled.title'];t=seek(title)
   save('compact-setting-'+code);tap(t,title)
   t=seek(pack['ui.cancel']);assert node(t,pack['ui.confirm']) is not None
   save('compact-editor-'+code);tap(t,pack['ui.cancel'])
   tap(seek(pack['ui.menu']),pack['ui.menu']);t=save('compact-center-return-'+code)
   assert node(t,pack['ui.back']).get('bounds')==bounds
   tap(t,pack['ui.back'])
   resumed=re.findall(r'^.*(?:mResumedActivity|topResumedActivity).*$',shell('dumpsys activity activities'),re.M)
   assert resumed and all('SettingsCenterActivity' not in line for line in resumed),resumed
  checks.append('Compact settings SL/UK: 360 dp portrait and font scale 1.3; fixed 64 dp Back, category navigation, reachable editor confirmation/cancel and exit')
 finally:
  shell('wm size reset');shell('wm density reset')
  shell('settings delete system font_scale' if original_font=='null' else 'settings put system font_scale '+original_font)
 restart();tap(save('compact-restore-language'),'com.rehab2:id/txtStatusLanguageFlag');tap(save('compact-restore-sl'),'SI')
 assert shell(f'cat {root}/active.properties')==active
