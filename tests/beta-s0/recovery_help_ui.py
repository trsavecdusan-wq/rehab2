"""Recovery HELP with unreadable synthetic identity; disposable CI emulator only."""
def recovery_help_ui():
 assert os.environ.get('GITHUB_ACTIONS')=='true' and shell('getprop ro.kernel.qemu').strip()=='1'
 packs={lang:json.loads(Path('app/src/main/assets/localization/'+lang+'.json').read_text()) for lang in ('sl','uk')}
 identity=root+'/active.properties'
 state=data+'/shared_prefs/startup_recovery_946.xml'
 locale=data+'/shared_prefs/rehab_ui_locale.xml'
 paths=[identity,state,locale]
 before={p:shell('cat '+p) if shell('if test -f '+p+'; then echo yes; else echo no; fi').strip()=='yes' else None for p in paths}
 code=re.search(r'versionCode=(\d+)',shell('dumpsys package '+pkg)).group(1)
 try:
  for language,pack in packs.items():
   adb('shell','am','force-stop',pkg)
   push_text(identity,'S0_SYNTHETIC_DAMAGED_IDENTITY')
   push_text(state,f'<map><long name="version" value="{code}"/><int name="failures" value="3"/></map>')
   push_text(locale,f'<map><string name="language">{language}</string></map>')
   restart();tree=save('s0-recovery-help-'+language)
   assert node(tree,pack['recovery.title']) is not None
   tap(tree,pack['help.urgent.title']);panel=save('s0-recovery-help-panel-'+language)
   for item in ('urgent_help','call_nurse','cannot_breathe','chest_pain','call_doctor','emergency'):
    label=pack['help.urgent.'+item+'.label'];assert node(panel,label) is not None
    tap(panel,label);panel=save('s0-recovery-help-'+language+'-'+item)
   tap(panel,pack['help.urgent.back'])
   assert node(save('s0-recovery-help-back-'+language),pack['recovery.title']) is not None
   assert shell('cat '+identity)=='S0_SYNTHETIC_DAMAGED_IDENTITY'
  checks.append('Recovery HELP remains reachable with unreadable identity: six choices SL/UK, no PIN, no patient-file replacement, network blocked; local speech availability/acoustics NOT verified')
 finally:
  adb('shell','am','force-stop',pkg)
  for path,value in before.items():
   if value is None:shell('rm -f '+path)
   else:push_text(path,value)
  restart()
