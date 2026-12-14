"""Run within the existing disposable signed-APK emulator harness, never on a real profile."""
def help_ui():
 assert os.environ.get('GITHUB_ACTIONS')=='true' and shell('getprop ro.kernel.qemu').strip()=='1'
 shell('am start -n com.rehab2/.MainActivity');time.sleep(2)
 before=save('s0-help-home-before')
 title='POMOČ / NUJNO'
 assert node(before,title) is not None, 'Missing separate help control'
 # Record all existing grid item descriptions; never infer that a visual test is a speech test.
 def grid_snapshot(tree):
  grid=node(tree,'com.rehab2:id/mainAacGridContainer');assert grid is not None
  rows=[tuple(n.get(k,'') for k in ('resource-id','class','content-desc','text','bounds')) for n in grid.iter('node')]
  assert len(rows)>=25,'Missing main grid children'
  return rows
 grid_before=grid_snapshot(before)
 marker='S0_HELP_ENTRY';shell('log -t Ui850 '+marker);tap(before,title)
 panel=save('s0-help-panel')
 labels=['POTREBUJEM POMOČ','POKLIČI SESTRO','NE MOREM DIHATI','BOLI ME V PRSIH','POKLIČI ZDRAVNIKA','DRUGE NUJNE POTREBE']
 for label in labels:
  assert node(panel,label) is not None, ('Missing urgent choice',label)
 log=adb('logcat','-d','-s','Ui850:I','AacAudioPlayer:D','*:S').split(marker,1)[-1]
 assert log.count('URGENT_SPEECH_REQUEST local_only=true')==1, 'Help entry did not request exactly one utterance'
 for index,label in enumerate(labels):
  marker='S0_HELP_CHOICE_'+str(index);shell('log -t Ui850 '+marker)
  tap(panel,label)
  log=adb('logcat','-d','-s','Ui850:I','AacAudioPlayer:D','*:S').split(marker,1)[-1]
  assert log.count('URGENT_SPEECH_REQUEST local_only=true')==1,(label,'unexpected utterance count')
  panel=save('s0-help-choice-'+str(index))
  assert node(panel,'NAZAJ') is not None
 tap(panel,'NAZAJ');after=save('s0-help-home-after')
 assert node(after,title) is not None
 grid_after=grid_snapshot(after)
 assert grid_before==grid_after,'Opening help changed grid nodes'
 checks.append('Separate HELP: six fixed urgent choices visible after one tap, one local-only speech request per choice, closes to unchanged grid; no acoustic claim')
