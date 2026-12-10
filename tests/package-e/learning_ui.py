"""Loaded by the guarded, network-blocked disposable emulator suite. Never run on a patient device."""
def learning_ui(active):
 assert os.environ.get('GITHUB_ACTIONS')=='true' and shell('getprop ro.kernel.qemu').strip()=='1'
 probe=adb('shell','am','instrument','-w','-e','learningTest','true','com.novarehab.ui850/.DumpInstrumentation')
 (out/'learning-repository.txt').write_text(probe)
 assert 'learningTest=PASS:' in probe,probe
 checks.append('Real installed learning repository in isolated UID: two synthetic patients, SL/UK progress, left/right settings, stale/terminal/idempotent records, offline restart, encrypted private gallery copies')
 def open_learning():
  t=save('learning-entry')
  if node(t,'UČENJE') is None:tap(t,'VEČ …');t=save('learning-overflow')
  tap(t,'UČENJE');time.sleep(1)
 def task():
  tap(seek('Predmeti'),'Predmeti');tap(seek('Dve enaki sliki'),'Dve enaki sliki')
  t=save('learning-voluntary');assert node(t,'ZAČNI') is not None and node(t,'NE ZDAJ') is not None
  tap(t,'ZAČNI')
 def top():
  for _ in range(10):
   t=save('learning-scroll-top')
   if node(t,'◀ NAZAJ — KOMUNIKATOR') is not None:return t
   scroll_page(t,False)
  raise AssertionError('No learning exit')
 open_learning();task()
 tap(seek('voda'),'voda')
 # An answered round survives background pause without another answer being counted.
 shell('input keyevent KEYCODE_HOME');time.sleep(1)
 shell('am start -n com.rehab2/.LearningActivity');time.sleep(2)
 t=save('learning-explicit-resume')
 if node(t,'NADALJUJ PREKINJENO UČENJE') is not None:tap(t,'NADALJUJ PREKINJENO UČENJE')
 tap(seek('NADALJUJ'),'NADALJUJ')
 tap(seek('NAPREJ'),'NAPREJ')
 for answer in ['kruh','riba']:
  tap(seek(answer),answer);tap(seek('NAPREJ'),'NAPREJ')
 assert node(save('learning-completed'),'ZAKLJUČENO') is not None
 tap(seek('IZBERI DRUGO NALOGO'),'IZBERI DRUGO NALOGO')
 task();tap(seek('POMOČ'),'POMOČ')
 top();tap(seek('voda'),'voda');tap(seek('PREMOR'),'PREMOR')
 assert node(save('learning-pause'),'NADALJUJ') is not None
 tap(seek('KONČAJ'),'KONČAJ')
 tap(seek('Predmeti'),'Predmeti');tap(seek('Dve enaki sliki'),'Dve enaki sliki');tap(seek('NE ZDAJ'),'NE ZDAJ')
 tap(top(),'◀ NAZAJ — KOMUNIKATOR')
 assert shell(f'cat {data}/no_backup/aac-patients/active.properties')==active
 checks.append('Offline learning UI: voluntary start/decline, three image answers, explicit resume after background, no repeated answered round, help, pause and stop; communicator UUID unchanged')
 # Reach results only through existing PIN-protected clinician UI.
 t=save('learning-clinician-entry');n=node(t,'com.rehab2:id/txtStatusSpeed');assert n is not None
 x1,y1,x2,y2=map(int,re.findall(r'\d+',n.get('bounds')));x=(x1+x2)//2;y=(y1+y2)//2
 shell(f'input swipe {x} {y} {x} {y} 1300');time.sleep(1);pin('0416')
 tap(seek('com.rehab2:id/btnSettingsHubPatient'),'com.rehab2:id/btnSettingsHubPatient')
 tap(seek('com.rehab2:id/btnTherapyRecords'),'com.rehab2:id/btnTherapyRecords');pin('0416')
 tap(seek('UČENJE — NASTAVITVE IN REZULTATI'),'UČENJE — NASTAVITVE IN REZULTATI')
 tap(seek('REZULTATI IN OPAŽANJA'),'REZULTATI IN OPAŽANJA')
 t=save('learning-results')
 text=ET.tostring(t,encoding='unicode')
 assert 'Izvedene aktivnosti: 1' in text and '3 / 0 / 0 / 0' in text,text
 tap(seek('DODAJ STROKOVNO OPAŽANJE'),'DODAJ STROKOVNO OPAŽANJE');enter('E_SYNTHETIC_NOTE');tap(save('learning-observation'),'android:id/button1')
 for _ in range(10):
  t=save('learning-settings-top')
  if node(t,'MENI') is not None:break
  scroll_page(t,False)
 tap(t,'MENI');tap(seek('DNEVNI PROGRAM IN INTERESI'),'DNEVNI PROGRAM IN INTERESI');tap(seek('POTRDI ZA DANES'),'POTRDI ZA DANES')
 assert 'Program potrjen' in ET.tostring(save('learning-plan-approved'),encoding='unicode') or 'Program potrjen' in ET.tostring(seek('MENI'),encoding='unicode')
 restart();open_learning();tap(seek('DNEVNI PROGRAM'),'DNEVNI PROGRAM')
 assert node(save('learning-plan-choice'),'SPREJMEM') is not None and node(save('learning-plan-defer'),'NE ZDAJ') is not None
 tap(seek('NE ZDAJ'),'NE ZDAJ');tap(top(),'◀ NAZAJ — KOMUNIKATOR')
 checks.append('Protected learning results retain 3 correct answers without duplicate; observation saved; caregiver daily-plan approval survives restart and patient can defer')
 # Communication flag changes UI labels; learning word language is a separate setting.
 tap(save('learning-flag-entry'),'com.rehab2:id/txtStatusLanguageFlag');tap(save('learning-flag-uk'),'UA')
 t=save('learning-uk-module')
 if node(t,'НАВЧАННЯ') is None:tap(t,'ЩЕ …');t=save('learning-uk-overflow')
 tap(t,'НАВЧАННЯ');tap(seek('Предмети'),'Предмети');tap(seek('Два однакові зображення'),'Два однакові зображення')
 assert node(save('learning-uk-choice'),'ПОЧАТИ') is not None
 tap(seek('НЕ ЗАРАЗ'),'НЕ ЗАРАЗ');tap(seek('◀ НАЗАД — КОМУНІКАТОР'),'◀ НАЗАД — КОМУНІКАТОР')
 tap(save('learning-flag-restore'),'com.rehab2:id/txtStatusLanguageFlag');tap(save('learning-flag-sl'),'SI')
 checks.append('Ukrainian learning UI and voluntary refusal, separate from word/results language; flag restored to Slovenian')
 restart()
