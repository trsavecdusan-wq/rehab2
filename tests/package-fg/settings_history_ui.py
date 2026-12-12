"""Synthetic signed APK: group history, exact partial restore, filters and a real PDF preview."""

def settings_history_ui(active):
 assert os.environ.get('GITHUB_ACTIONS')=='true' and shell('getprop ro.kernel.qemu').strip()=='1'
 sl=json.loads(Path('app/src/main/assets/localization/sl.json').read_text())
 def open_center():
  restart();t=save('history-settings-entry');n=node(t,'com.rehab2:id/txtStatusSpeed');x1,y1,x2,y2=map(int,re.findall(r'\d+',n.get('bounds')));x=(x1+x2)//2;y=(y1+y2)//2
  shell(f'input swipe {x} {y} {x} {y} 1300');time.sleep(1);pin('0416')
  tap(seek('com.rehab2:id/btnSettingsCatalog'),'com.rehab2:id/btnSettingsCatalog');pin('0416')
 open_center();tap(seek('⚙ '+sl['ui.all']),'⚙ '+sl['ui.all'])
 for key,value in [('level','3'),('rounds','5')]:
  title=sl[f'setting.learning.{key}.title'];tap(seek(title),title);t=save('history-edit-'+key)
  edit=next(n for n in t.iter('node') if n.get('class')=='android.widget.EditText');x1,y1,x2,y2=map(int,re.findall(r'\d+',edit.get('bounds')));shell(f'input tap {(x1+x2)//2} {(y1+y2)//2}')
  # adb input text appends; clear the existing number before replacement.
  # The failed 930 test entered 23 instead of 3; the app correctly rejected it.
  shell('input keyevent KEYCODE_MOVE_END')
  for _ in edit.get('text',''):shell('input keyevent KEYCODE_DEL')
  enter(value);hide_keyboard();t=save('history-stage-'+key)
  assert next(n for n in t.iter('node') if n.get('class')=='android.widget.EditText').get('text')==value
  tap(t,sl['ui.confirm'])
  staged=node(seek(title),title)
  assert sl['ui.pendingChange'] in staged.get('text',''),'Staged value not visibly distinguished from saved value'
  save('history-pending-'+key)
 tap(seek(sl['ui.save']),sl['ui.save']);tap(save('history-save-two'),sl['ui.confirm'])
 tap(seek('↶ '+sl['ui.history']),'↶ '+sl['ui.history'])
 # A single group has both fields; category filtering retains the whole group.
 tap(seek(sl['ui.historyCategory']+': '+sl['ui.historyAllCategories']),sl['ui.historyCategory']+': '+sl['ui.historyAllCategories'])
 tap(save('history-filter-category'),sl['ui.category.mirror']);t=save('history-filter-empty');assert node(t,sl['ui.none']) is not None
 tap(t,sl['ui.historyClearFilters']);tap(seek(sl['ui.historyPeriod']),sl['ui.historyPeriod']);tap(save('history-filter-period'),sl['ui.confirm'])
 t=save('history-two-fields');row=next(n for n in t.iter('node') if n.get('class')=='android.widget.Button' and sl['ui.source.manual']+' · 2' in n.get('text',''))
 tap(t,row.get('text'));t=save('history-detail');assert node(t,sl['ui.historyDetail']) is not None
 assert node(seek(sl['setting.learning.level.title']),sl['setting.learning.level.title']) is not None
 tap(seek(sl['ui.transactionPdf']),sl['ui.transactionPdf']);t=save('history-document-options')
 assert node(t,sl['ui.historyIncludeReason']).get('checked')=='false';tap(t,sl['ui.confirm'])
 assert node(seek(sl['ui.savePdf']),sl['ui.savePdf']) is not None;save('history-pdf-preview');shell('input keyevent KEYCODE_BACK')
 tap(seek(sl['ui.rollbackSelected']),sl['ui.rollbackSelected']);t=save('history-choose-restore')
 tap(t,sl['setting.learning.rounds.title']);tap(save('history-restore-one'),sl['ui.confirm']);t=save('history-restore-confirm')
 assert sl['setting.learning.rounds.title'] in ET.tostring(t,encoding='unicode') and sl['setting.learning.level.title'] not in ET.tostring(t,encoding='unicode')
 tap(t,sl['ui.confirm']);open_center();tap(seek('⚙ '+sl['ui.all']),'⚙ '+sl['ui.all'])
 for key,expected in [('level','3'),('rounds','3')]:
  title=sl[f'setting.learning.{key}.title'];tap(seek(title),title);t=save('history-restored-'+key)
  edit=next(n for n in t.iter('node') if n.get('class')=='android.widget.EditText');assert edit.get('text')==expected,(key,edit.get('text'));tap(t,sl['ui.cancel'])
 tap(seek(sl['ui.menu']),sl['ui.menu']);tap(seek('▤ '+sl['ui.export']),'▤ '+sl['ui.export'])
 tap(seek(sl['ui.daily']),sl['ui.daily']);tap(save('history-daily-options'),sl['ui.confirm'])
 assert node(seek(sl['ui.savePdf']),sl['ui.savePdf']) is not None;save('history-daily-preview');shell('input keyevent KEYCODE_BACK')
 restart();assert shell(f'cat {root}/active.properties')==active
 checks.append('History: existing PIN, two edits in one group, category and calendar filters, actual PDF preview with original note excluded, explicit one-field restore and process restart preserve unselected field/UUID')
