"""Disposable signed emulator: actual protected guide, confirmed save, restart and reviewed PDF share."""
def settings_review_ui(active):
 assert os.environ.get('GITHUB_ACTIONS')=='true' and shell('getprop ro.kernel.qemu').strip()=='1'
 probe=adb('shell','am','instrument','-w','-e','settingsReviewTest','true','com.novarehab.ui850/.DumpInstrumentation')
 (out/'settings-review-native.txt').write_text(probe);assert 'settingsReviewTest=PASS:' in probe,probe
 for lang in ['sl','uk','bilingual']:adb('pull',f'/sdcard/Android/data/com.novarehab.ui850/files/fg-review-{lang}.pdf',str(out/f'fg-review-{lang}.pdf'))
 for lang in ['sl','uk','bilingual','original']:adb('pull',f'/sdcard/Android/data/com.novarehab.ui850/files/fg-history-{lang}.pdf',str(out/f'fg-history-{lang}.pdf'))
 for lang in ['sl','uk','bilingual','empty']:adb('pull',f'/sdcard/Android/data/com.novarehab.ui850/files/fg-period-{lang}.pdf',str(out/f'fg-period-{lang}.pdf'))
 sl=json.loads(Path('app/src/main/assets/localization/sl.json').read_text());uk=json.loads(Path('app/src/main/assets/localization/uk.json').read_text())
 restart();grid=node(save('review-grid-before'),'com.rehab2:id/mainAacGridContainer');positions=[(n.get('resource-id'),n.get('text')) for n in grid.iter('node')]
 def open_guide(pack):
  t=save('review-settings-entry');n=node(t,'com.rehab2:id/txtStatusSpeed');x1,y1,x2,y2=map(int,re.findall(r'\d+',n.get('bounds')));x=(x1+x2)//2;y=(y1+y2)//2
  shell(f'input swipe {x} {y} {x} {y} 1300');time.sleep(1);pin('0416')
  tap(seek('com.rehab2:id/btnSettingsCatalog'),'com.rehab2:id/btnSettingsCatalog');pin('0416');tap(seek('◉ '+pack['ui.guide']),'◉ '+pack['ui.guide'])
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
 history_scope=dict(globals());exec(Path('tests/package-fg/settings_history_ui.py').read_text(),history_scope)
 history_scope['settings_history_ui'](active)
