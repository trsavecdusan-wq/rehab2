"""Run within the existing disposable signed-APK emulator harness, never on a real profile."""
def help_ui():
 assert os.environ.get('GITHUB_ACTIONS')=='true' and shell('getprop ro.kernel.qemu').strip()=='1'
 packs={lang:json.loads(Path('app/src/main/assets/localization/'+lang+'.json').read_text()) for lang in ('sl','uk')}
 ids=['urgent_help','call_nurse','cannot_breathe','chest_pain','call_doctor','emergency']
 original_font=shell('settings get system font_scale').strip()
 # Record all existing grid item descriptions; never infer that a visual test is a speech test.
 def grid_snapshot(tree):
  grid=node(tree,'com.rehab2:id/mainAacGridContainer');assert grid is not None
  rows=[tuple(n.get(k,'') for k in ('resource-id','class','content-desc','text','bounds')) for n in grid.iter('node')]
  assert len(rows)>=25,'Missing main grid children'
  return rows
 def one_request(marker):
  log=adb('logcat','-d','-s','Ui850:I','AacAudioPlayer:D','*:S').split(marker,1)[-1]
  assert log.count('URGENT_SPEECH_REQUEST local_only=true')==1,('Unexpected utterance request count',marker)
 try:
  for scale in ('1.0','2.0'):
   shell('settings put system font_scale '+scale);restart()
   for language in ('sl','uk'):
    pack=packs[language];tag=scale+'-'+language
    if language=='uk':
     tap(save('s0-help-language-'+tag),'com.rehab2:id/txtStatusLanguageFlag');tap(save('s0-help-picker-'+tag),'UA')
    title=pack['help.urgent.title'];back=pack['help.urgent.back']
    before=save('s0-help-home-before-'+tag)
    assert node(before,title) is not None, 'Missing localized separate help control'
    grid_before=grid_snapshot(before)
    marker='S0_HELP_ENTRY_'+tag;shell('log -t Ui850 '+marker);tap(before,title)
    panel=save('s0-help-panel-'+tag)
    for item in ids:
     assert node(panel,pack['help.urgent.'+item+'.label']) is not None, ('Missing urgent choice',item,tag)
    one_request(marker)
    for index,item in enumerate(ids):
     label=pack['help.urgent.'+item+'.label']
     marker='S0_HELP_CHOICE_'+tag+'_'+str(index);shell('log -t Ui850 '+marker)
     tap(panel,label);one_request(marker)
     panel=save('s0-help-choice-'+tag+'-'+str(index))
     assert node(panel,back) is not None
    tap(panel,back);after=save('s0-help-home-after-'+tag)
    assert node(after,title) is not None
    assert grid_before==grid_snapshot(after),'Opening help changed grid nodes'
    tap(after,'com.rehab2:id/btnMirror');mirror=save('s0-help-mirror-'+tag)
    permission='com.android.permissioncontroller:id/permission_allow_foreground_only_button'
    if node(mirror,permission) is not None:
     tap(mirror,permission);mirror=save('s0-help-mirror-permitted-'+tag)
    assert node(mirror,title) is not None
    marker='S0_HELP_MIRROR_'+tag;shell('log -t Ui850 '+marker);tap(mirror,title)
    one_request(marker);tap(save('s0-help-mirror-panel-'+tag),back)
    restart()
    if language=='uk':
     tap(save('s0-help-language-restore-'+tag),'com.rehab2:id/txtStatusLanguageFlag');tap(save('s0-help-picker-restore-'+tag),'SI')
 finally:
  shell('settings put system font_scale '+(original_font if re.fullmatch(r'[0-9.]+',original_font) else '1.0'));restart()
 checks.append('HELP SL/UK at font 1.0/2.0: six fixed urgent choices in two taps, exactly one local-only speech request per choice, unchanged grid after exit, help accessible over mirror; no acoustic claim')
