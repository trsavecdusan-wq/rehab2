"""Synthetic CI emulator only. Reuses existing protected UI and inspector's own database UID."""
def localization_ui(active):
 assert os.environ.get('GITHUB_ACTIONS')=='true' and shell('getprop ro.kernel.qemu').strip()=='1'
 probe=adb('shell','am','instrument','-w','-e','localizationTest','true','com.novarehab.ui850/.DumpInstrumentation')
 (out/'localization-repository.txt').write_text(probe)
 assert 'localizationTest=PASS:' in probe,probe
 for language in ['sl','uk','bilingual']:
  adb('pull',f'/sdcard/Android/data/com.novarehab.ui850/files/fg-settings-{language}.pdf',str(out/f'fg-settings-{language}.pdf'))
  for extension in ['pdf','csv']:
   adb('pull',f'/sdcard/Android/data/com.novarehab.ui850/files/fg-usage-{language}.{extension}',str(out/f'fg-usage-{language}.{extension}'))
 for language in ['sl','uk']:
  for name in ['age','no-age']:
   adb('pull',f'/sdcard/Android/data/com.novarehab.ui850/files/fg-patient-{name}-{language}.pdf',str(out/f'fg-patient-{name}-{language}.pdf'))
 for language in ['sl','uk','bilingual','private']:
  adb('pull',f'/sdcard/Android/data/com.novarehab.ui850/files/fg-events-{language}.pdf',str(out/f'fg-events-{language}.pdf'))
  adb('pull',f'/sdcard/Android/data/com.novarehab.ui850/files/fg-rehabilitation-{language}.pdf',str(out/f'fg-rehabilitation-{language}.pdf'))
  adb('pull',f'/sdcard/Android/data/com.novarehab.ui850/files/fg-therapy-{language}.pdf',str(out/f'fg-therapy-{language}.pdf'))
  adb('pull',f'/sdcard/Android/data/com.novarehab.ui850/files/fg-overview-{language}.pdf',str(out/f'fg-overview-{language}.pdf'))
 checks.append('Installed catalog: encrypted atomic settings/audit, idempotency, rollback, profile isolation, cross-language CSV, SL/UK/bilingual A4 PDF, original Unicode notes; synthetic inspector UID only')
 restart();t=save('fg-settings-entry');n=node(t,'com.rehab2:id/txtStatusSpeed');assert n is not None
 x1,y1,x2,y2=map(int,re.findall(r'\d+',n.get('bounds')));x=(x1+x2)//2;y=(y1+y2)//2
 shell(f'input swipe {x} {y} {x} {y} 1300');time.sleep(1);pin('0416')
 tap(seek('com.rehab2:id/btnSettingsCatalog'),'com.rehab2:id/btnSettingsCatalog');pin('0416')
 t=save('fg-catalog-sl');assert node(t,'NASTAVITVE, POMOČ IN POROČILA') is not None
 tap(t,'🌐 Jezik vmesnika: Slovenščina');tap(save('fg-language-picker'),'Українська')
 uk=json.loads(Path('app/src/main/assets/localization/uk.json').read_text())
 t=save('fg-catalog-uk');assert node(t,uk['ui.center']) is not None
 text=ET.tostring(t,encoding='unicode');assert 'NASTAVITVE, POMOČ IN POROČILA' not in text
 # Actual manual document controls: defaults to current professional, chosen separately
 # from UI/patient; the second language is visible and selectable only when requested.
 tap(t,'▤ '+uk['ui.export']);tap(save('fg-export-uk'),uk['ui.pdfCurrent'])
 t=save('fg-document-language');assert node(t,'Українська') is not None
 tap(t,'Українська');tap(save('fg-document-primary-picker'),'Slovenščina')
 tap(save('fg-document-primary-sl'),uk['ui.bilingual'])
 t=save('fg-document-two-languages');assert node(t,uk['ui.reportSecondaryLanguage']) is not None
 assert node(t,'Slovenščina') is not None and node(t,'Українська') is not None
 tap(t,uk['ui.cancel']);tap(save('fg-export-return'),uk['ui.menu'])
 t=save('fg-document-ui-unchanged');assert node(t,uk['ui.center']) is not None
 report_range_calendar('uk',uk)
 # Reopen the native hub so its Android resources use the selected UI locale.
 shell('input keyevent KEYCODE_BACK');restart();t=save('fg-uk-main')
 n=node(t,'com.rehab2:id/txtStatusSpeed');assert n is not None
 x1,y1,x2,y2=map(int,re.findall(r'\d+',n.get('bounds')));x=(x1+x2)//2;y=(y1+y2)//2
 shell(f'input swipe {x} {y} {x} {y} 1300');time.sleep(1);pin('0416')
 t=save('fg-native-hub-uk');hubtext=ET.tostring(t,encoding='unicode')
 assert uk['screen.settings.patientDetail'] in hubtext and 'Ime, jezik in podatki skrbnika' not in hubtext
 assert node(t,uk['android.layout_activity_settings_txtsettingstitle_text']) is not None
 # Actual translated controls must still save stable enums/numbers. Disposable emulator only.
 tap(t,'com.rehab2:id/btnSettingsModeAdvanced');pin('1604')
 tap(save('fg-uk-advanced'),'com.rehab2:id/btnSettingsHubPatient')
 tap(seek('com.rehab2:id/editPatientGender'),'com.rehab2:id/editPatientGender')
 tap(save('fg-uk-gender-picker'),uk['screen.settings.genderMale'])
 tap(seek('com.rehab2:id/btnSavePatientProfile'),'com.rehab2:id/btnSavePatientProfile')
 shell('input keyevent KEYCODE_BACK')
 tap(save('fg-uk-gender-saved'),'com.rehab2:id/btnSettingsHubPatient')
 gender=node(seek('com.rehab2:id/editPatientGender'),'com.rehab2:id/editPatientGender')
 assert gender.get('text')==uk['screen.settings.genderMale'],'Translated gender changed on save'
 shell('input keyevent KEYCODE_BACK')
 save('fg-uk-speech-entry');tap(seek('com.rehab2:id/btnSettingsHubSpeech'),'com.rehab2:id/btnSettingsHubSpeech')
 tap(seek('com.rehab2:id/editSpeechApiKey'),'com.rehab2:id/editSpeechApiKey');enter('ci-only-not-a-real-key');hide_keyboard()
 tap(seek('com.rehab2:id/editSpeechApiSpeed'),'com.rehab2:id/editSpeechApiSpeed')
 slow=uk['screen.settings.speed.0'].replace('{value}','0,75')
 tap(save('fg-uk-speed-picker'),slow)
 tap(seek('com.rehab2:id/btnSaveSpeechApiSettings'),'com.rehab2:id/btnSaveSpeechApiSettings')
 speech=ET.fromstring(shell(f'cat {data}/shared_prefs/patient_voice_roles.xml'))
 assert any(n.get('name','').endswith('.speed') and n.text=='0.75' for n in speech.findall('string')),'Localized patient speed lost or stored with locale decimal separator'
 shell('input keyevent KEYCODE_BACK');t=save('fg-uk-values-saved')
 tap(t,'com.rehab2:id/btnSettingsCatalog');pin('0416');t=save('fg-catalog-uk-again')
 # Native language names are intentional and are not mixed-language report labels.
 picker=next(n.get('text') for n in t.iter('node') if n.get('text','').startswith('🌐 ') and 'Українська' in n.get('text',''))
 tap(t,picker);tap(save('fg-language-return'),'Slovenščina')
 report_range_calendar('sl',json.loads(Path('app/src/main/assets/localization/sl.json').read_text()))
 tap(seek('⚙ VSE NASTAVITVE KATALOGA'),'⚙ VSE NASTAVITVE KATALOGA')
 assert node(save('fg-catalog-items'),'Poiščite nastavitev ali opis') is not None
 shell('input keyevent KEYCODE_BACK');restart(trace_startup=True)
 # Reopen in SL after the UK save, proving the value survives language and process changes.
 t=save('fg-sl-roundtrip');n=node(t,'com.rehab2:id/txtStatusSpeed');assert n is not None
 x1,y1,x2,y2=map(int,re.findall(r'\d+',n.get('bounds')));x=(x1+x2)//2;y=(y1+y2)//2
 shell(f'input swipe {x} {y} {x} {y} 1300');time.sleep(1);pin('0416')
 tap(save('fg-sl-patient-entry'),'com.rehab2:id/btnSettingsHubPatient')
 sl=json.loads(Path('app/src/main/assets/localization/sl.json').read_text())
 gender=node(seek('com.rehab2:id/editPatientGender'),'com.rehab2:id/editPatientGender')
 assert gender.get('text')==sl['screen.settings.genderMale'],'Stored enum did not survive language switch'
 shell('input keyevent KEYCODE_BACK');save('fg-sl-speech-entry');tap(seek('com.rehab2:id/btnSettingsHubSpeech'),'com.rehab2:id/btnSettingsHubSpeech')
 speed=node(seek('com.rehab2:id/editSpeechApiSpeed'),'com.rehab2:id/editSpeechApiSpeed')
 assert speed.get('text')==sl['screen.settings.speed.0'].replace('{value}','0,75')
 restart()
 # An explicit caregiver UI preference used to defeat the patient's main flag.
 # Exercise the actual flag after settings persisted SL, without restarting MainActivity.
 profile_path='/sdcard/Android/data/com.rehab2/files/NovaRehab/data/patient_profile.json'
 profile_before=json.loads(shell('cat '+profile_path))
 def professional_preferences():
  return [(n.get('name'),n.text,n.get('value')) for n in ET.fromstring(shell(f'cat {data}/shared_prefs/rehab_ui_locale.xml')) if n.get('name')!='language']
 professionals_before=professional_preferences()
 def recipient_preferences():
  # A fresh app has no recipient preference file; absence must remain absence.
  return adb('shell','cat',f'{data}/shared_prefs/report_recipient_languages.xml',check=False)
 recipients_before=recipient_preferences()
 before_flag=save('fg-main-flag-before');pid_before=shell('pidof '+pkg).strip()
 grid_before=node(before_flag,'com.rehab2:id/mainAacGridContainer')
 grid_ids=[n.get('resource-id') for n in grid_before.iter('node') if n.get('resource-id')]
 for language,badge,pack in [('uk','UA',uk),('sl','SI',sl)]:
  tap(save('fg-main-flag-entry-'+language),'com.rehab2:id/txtStatusLanguageFlag')
  tap(save('fg-main-flag-picker-'+language),badge)
  changed=save('fg-main-flag-immediate-'+language)
  assert node(changed,'com.rehab2:id/btnVideoCalls').get('text')==pack['screen.modules.label.video']
  assert shell('pidof '+pkg).strip()==pid_before,'Flag restarted the application process'
  grid=node(changed,'com.rehab2:id/mainAacGridContainer')
  assert [n.get('resource-id') for n in grid.iter('node') if n.get('resource-id')]==grid_ids,'Flag changed grid identities/order'
  current=json.loads(shell('cat '+profile_path))
  assert current['displayLanguage']==language and current['speechLanguage']==language
  assert all(current.get(k)==v for k,v in profile_before.items() if k not in ['displayLanguage','speechLanguage']),'Flag changed unrelated patient settings'
  assert professional_preferences()==professionals_before,'Flag changed professional/document language'
  assert recipient_preferences()==recipients_before,'Flag changed recipient languages'
  n=node(changed,'com.rehab2:id/txtStatusSpeed');x1,y1,x2,y2=map(int,re.findall(r'\d+',n.get('bounds')));x=(x1+x2)//2;y=(y1+y2)//2
  shell(f'input swipe {x} {y} {x} {y} 1300');time.sleep(1)
  prompt=save('fg-main-flag-pin-'+language)
  assert node(prompt,pack['android.admin_pin_title']) is not None,'Existing main screen kept old dialog language'
  pin('0416');hub=save('fg-main-flag-hub-'+language)
  assert node(hub,pack['android.layout_activity_settings_txtsettingstitle_text']) is not None
  tap(hub,'com.rehab2:id/btnSettingsHubPatient')
  age=node(seek('com.rehab2:id/editPatientAge'),'com.rehab2:id/editPatientAge')
  assert age.get('focusable')=='false','Computed age is still editable'
  tap(seek('com.rehab2:id/editPatientBirthDate'),'com.rehab2:id/editPatientBirthDate')
  calendar=save('fg-birth-calendar-'+language)
  # Calendar mode suppresses the dialog title. Inspect the actual picker and header;
  # merely checking translated buttons would miss Android's cached English formatter.
  assert node(calendar,'android:id/datePicker') is not None, 'Native calendar did not open; inspect logcat for crash'
  clear=node(calendar,'android:id/button3')
  assert clear is not None and clear.get('text','').casefold()==pack['ui.clearDate'].casefold()
  header=node(calendar,'android:id/date_picker_header_date')
  assert header is not None and header.get('text','').strip(),'Calendar date header missing'
  date_text=header.get('text','').casefold()
  weekdays={'uk':['пн','вт','ср','чт','пт','сб','нд'],'sl':['pon','tor','sre','čet','pet','sob','ned']}
  assert any(re.search(r'(?<!\w)'+day+r'(?!\w)',date_text) for day in weekdays[language]), ('Mixed calendar header',language,date_text)
  assert not re.search(r'(?<!\w)(mon|tue|wed|thu|fri|sat|sun)(?!\w)',date_text),('English calendar header',date_text)
  assert shell('pidof '+pkg).strip()==pid_before,'Opening calendar crashed/restarted the app'
  tap(calendar,'android:id/button2')
  shell('input keyevent KEYCODE_BACK')
  shell('input keyevent KEYCODE_BACK')
 restart();reopened=save('fg-main-flag-restart')
 assert node(reopened,'com.rehab2:id/btnVideoCalls').get('text')==sl['screen.modules.label.video']
 checks.append('Main flag after explicit UI preference: immediate SL/UK modules, PIN, newly opened native settings, persistent display/speech language; process/grid identities and unrelated profile/professional/recipient preferences preserved')
 # New clinical source editor through the existing PIN. These are synthetic emulator
 # records, never created in a real patient's database by this suite.
 n=node(reopened,'com.rehab2:id/txtStatusSpeed');x1,y1,x2,y2=map(int,re.findall(r'\d+',n.get('bounds')));x=(x1+x2)//2;y=(y1+y2)//2
 shell(f'input swipe {x} {y} {x} {y} 1300');time.sleep(1);pin('0416')
 tap(seek('com.rehab2:id/btnSettingsHubPatient'),'com.rehab2:id/btnSettingsHubPatient')
 tap(seek('com.rehab2:id/btnTherapyRecords'),'com.rehab2:id/btnTherapyRecords');pin('0416')
 tap(seek(sl['patient.timeline']),sl['patient.timeline'])
 for index in range(2):
  tap(seek(sl['patient.addEvent']),sl['patient.addEvent'])
  # Saving without a source date is rejected in place, retaining the editor.
  tap(save('fg-event-empty-'+str(index)),'android:id/button1')
  assert node(save('fg-event-validation-'+str(index)),sl['patient.invalidEvent']) is not None
  tap(seek(sl['patient.eventField.date']),sl['patient.eventField.date'])
  tap(save('fg-event-calendar-'+str(index)),'android:id/button1')
  tap(seek(sl['patient.eventField.description']),sl['patient.eventField.description']);enter('FG_SYNTHETIC_EVENT_'+str(index));hide_keyboard()
  tap(save('fg-event-original-'+str(index)),'android:id/button1')
  t=save('fg-event-saved-'+str(index))
  # Date-only event must render without an invented clock value.
  card=next(n.get('text') for n in t.iter('node') if 'FG_SYNTHETIC_EVENT_'+str(index) in n.get('text',''))
  assert '00:00' not in card
 t=save('fg-event-two-same-type');assert all('FG_SYNTHETIC_EVENT_'+str(i) in ET.tostring(t,encoding='unicode') for i in range(2))
 card=next(n.get('text') for n in t.iter('node') if 'FG_SYNTHETIC_EVENT_0' in n.get('text',''));tap(t,card)
 tap(seek(sl['patient.archiveEvent']),sl['patient.archiveEvent']);tap(save('fg-event-archive'),'android:id/button1')
 t=save('fg-event-archived-hidden');assert 'FG_SYNTHETIC_EVENT_0' not in ET.tostring(t,encoding='unicode')
 tap(seek(sl['patient.showArchived']),sl['patient.showArchived'])
 t=save('fg-event-archive-visible');assert 'FG_SYNTHETIC_EVENT_0' in ET.tostring(t,encoding='unicode') and sl['patient.eventCsv.archived'] in ET.tostring(t,encoding='unicode')
 tap(seek(sl['ui.report']),sl['ui.report']);t=save('fg-event-report-dialog')
 assert node(t,sl['patient.includeEventOriginals']).get('checked')=='false','Clinical originals opt-in became default'
 tap(t,'android:id/button2')
 tap(seek(sl['patient.eventHistory']),sl['patient.eventHistory']);t=save('fg-event-audit')
 assert sl['patient.eventField.archived'] in ET.tostring(t,encoding='unicode') and sl['patient.localActor'] in ET.tostring(t,encoding='unicode')
 checks.append('Protected health timeline: missing date rejected in place, two same-type sources retained, date-only clock absent, archive explicit/reversible in filter, original prose export opt-in, local actor audit; synthetic emulator only')
 restart()
 rehabilitation_ui(active)
 therapy_courses_ui(active)
 overview_ui(active)
 usage_ui(active)
 assert shell(f'cat {data}/no_backup/aac-patients/active.properties')==active
 startup_traces=out/'localization-startup-stacks';startup_traces.mkdir(exist_ok=True)
 adb('pull','/data/anr',str(startup_traces),check=False)
 checks.append('Protected catalog and native hub SL/UK; translated gender/speed save stable MALE/0.75 across language and process restart; patient UUID unchanged. Synthetic emulator only, network blocked')

def rehabilitation_ui(active):
 assert os.environ.get('GITHUB_ACTIONS')=='true' and shell('getprop ro.kernel.qemu').strip()=='1'
 sl=json.loads(Path('app/src/main/assets/localization/sl.json').read_text())
 def open_courses():
  t=save('fg-rehab-entry');n=node(t,'com.rehab2:id/txtStatusSpeed');assert n is not None
  x1,y1,x2,y2=map(int,re.findall(r'\d+',n.get('bounds')));x=(x1+x2)//2;y=(y1+y2)//2
  shell(f'input swipe {x} {y} {x} {y} 1300');time.sleep(1);pin('0416')
  tap(seek('com.rehab2:id/btnSettingsHubPatient'),'com.rehab2:id/btnSettingsHubPatient')
  tap(seek('com.rehab2:id/btnTherapyRecords'),'com.rehab2:id/btnTherapyRecords');pin('0416')
  tap(seek(sl['rehab.courses']),sl['rehab.courses'])
 open_courses()
 tap(seek(sl['rehab.add']),sl['rehab.add']);tap(save('fg-rehab-empty'),'android:id/button1')
 assert node(save('fg-rehab-invalid'),sl['rehab.invalid']) is not None
 tap(seek(sl['rehab.start']),sl['rehab.start']);tap(save('fg-rehab-start-calendar'),'android:id/button1')
 tap(seek(sl['patient.eventField.provider']),sl['patient.eventField.provider']);enter('FG_SYNTHETIC_REHAB');hide_keyboard()
 tap(seek(sl['rehab.addPause']),sl['rehab.addPause'])
 # An open pause has a source start but no invented resume/end date.
 tap(seek(sl['rehab.pauseStart']),sl['rehab.pauseStart']);tap(save('fg-rehab-pause-calendar'),'android:id/button1')
 tap(save('fg-rehab-source'),'android:id/button1')
 t=save('fg-rehab-saved');assert 'FG_SYNTHETIC_REHAB' in ET.tostring(t,encoding='unicode')
 assert sl['rehab.ongoing'] in ET.tostring(t,encoding='unicode')
 tap(seek(sl['ui.report']),sl['ui.report']);t=save('fg-rehab-report')
 assert node(t,sl['patient.includeEventOriginals']).get('checked')=='false'
 tap(t,'android:id/button2')
 tap(seek(sl['patient.eventHistory']),sl['patient.eventHistory']);t=save('fg-rehab-history')
 assert 'FG_SYNTHETIC_REHAB' in ET.tostring(t,encoding='unicode') and sl['patient.localActor'] in ET.tostring(t,encoding='unicode')
 restart();open_courses();assert 'FG_SYNTHETIC_REHAB' in ET.tostring(save('fg-rehab-reopened'),encoding='unicode')
 assert shell(f'cat {data}/no_backup/aac-patients/active.properties')==active
 checks.append('Protected rehabilitation source editor: missing date rejected, explicit calendar start/open pause, no invented end, report originals off, audited source and process restart; patient UUID preserved')
 restart()

def report_range_calendar(language,pack):
 tap(seek('▤ '+pack['ui.export']),'▤ '+pack['ui.export'])
 tap(seek(pack['ui.comparison']),pack['ui.comparison'])
 before=shell('pidof '+pkg).strip()
 for key in ['ui.from','ui.to']:
  t=save('fg-range-entry-'+language+'-'+key)
  field=next(n for n in t.iter('node') if n.get('class')=='android.widget.EditText' and n.get('content-desc')==pack[key])
  x1,y1,x2,y2=map(int,re.findall(r'\d+',field.get('bounds')));shell(f'input tap {(x1+x2)//2} {(y1+y2)//2}');time.sleep(1)
  picker=save('fg-range-calendar-'+language+'-'+key)
  assert node(picker,'android:id/datePicker') is not None
  clear=node(picker,'android:id/button3');assert clear is not None and clear.get('text','').casefold()==pack['ui.clearDate'].casefold()
  header=node(picker,'android:id/date_picker_header_date');assert header is not None
  days={'sl':['pon','tor','sre','čet','pet','sob','ned'],'uk':['пн','вт','ср','чт','пт','сб','нд']}
  assert any(re.search(r'(?<!\w)'+day+r'(?!\w)',header.get('text','').casefold()) for day in days[language])
  assert shell('pidof '+pkg).strip()==before,'Comparison calendar crashed the application'
  tap(picker,'android:id/button1')
 tap(save('fg-range-chosen-'+language),pack['ui.confirm'])
 assert node(save('fg-range-document-'+language),pack['ui.reportNotes']) is not None,'Chosen calendar range did not reach report options'
 tap(save('fg-range-close-'+language),pack['ui.cancel'])
 # Returning from the long export menu requires an upward scroll.
 for _ in range(18):
  t=save('fg-range-return-'+language)
  if node(t,pack['ui.menu']) is not None:break
  scroll_page(t,False)
 tap(t,pack['ui.menu'])
 checks.append('Settings comparison native calendar '+language+': both dates, localized header/buttons, stable process, chosen local range reaches report options')

def overview_ui(active):
 assert os.environ.get('GITHUB_ACTIONS')=='true' and shell('getprop ro.kernel.qemu').strip()=='1'
 sl=json.loads(Path('app/src/main/assets/localization/sl.json').read_text())
 def locate(label,partial=False):
  for down in [True,False]:
   for index in range(18):
    t=save('fg-overview-scroll-'+re.sub(r'[^\w]+','_',label)+'-'+str(down)+'-'+str(index))
    if node(t,label) is not None or (partial and any(label in n.get('text','') for n in t.iter('node') if n.get('visible')!='false')):return t
    scroll_page(t,down);time.sleep(.4)
  raise AssertionError('Overview control not reachable: '+label)
 t=save('fg-overview-entry');n=node(t,'com.rehab2:id/txtStatusSpeed');assert n is not None
 x1,y1,x2,y2=map(int,re.findall(r'\d+',n.get('bounds')));x=(x1+x2)//2;y=(y1+y2)//2
 shell(f'input swipe {x} {y} {x} {y} 1300');time.sleep(1);pin('0416')
 tap(seek('com.rehab2:id/btnSettingsHubPatient'),'com.rehab2:id/btnSettingsHubPatient')
 tap(seek('com.rehab2:id/btnTherapyRecords'),'com.rehab2:id/btnTherapyRecords');pin('0416')
 tap(seek(sl['overview.title']),sl['overview.title'])
 t=save('fg-overview-dashboard');assert node(t,sl['overview.title']) is not None
 assert sl['overview.rehabilitationUnion'] in ET.tostring(locate(sl['overview.rehabilitationUnion'],True),encoding='unicode')
 tap(locate(sl['overview.allCategories']),sl['overview.allCategories'])
 tap(save('fg-overview-categories'),sl['overview.category.health'])
 t=locate(sl['overview.timeline']);assert node(t,sl['overview.timeline']) is not None
 # Originals are behind a deliberate detail action, not embedded in every timeline row.
 t=locate(sl['ui.original']);tap(t,sl['ui.original'])
 t=save('fg-overview-original');assert 'FG_SYNTHETIC_EVENT_1' in ET.tostring(t,encoding='unicode')
 tap(t,'android:id/button1')
 tap(locate(sl['overview.export']),sl['overview.export']);t=save('fg-overview-export')
 assert node(t,sl['patient.includeEventOriginals']).get('checked')=='false'
 assert node(t,sl['overview.includeAge']).get('checked')=='false'
 assert node(t,sl['overview.compareDate']) is not None
 tap(t,'android:id/button2')
 assert shell(f'cat {data}/no_backup/aac-patients/active.properties')==active
 checks.append('Protected overview: existing rehabilitation and health sources, category filter, original detail action, PDF comparison/date and sensitive opt-ins off; patient UUID unchanged')
 restart()

def usage_ui(active):
 assert os.environ.get('GITHUB_ACTIONS')=='true' and shell('getprop ro.kernel.qemu').strip()=='1'
 sl=json.loads(Path('app/src/main/assets/localization/sl.json').read_text())
 def hub():
  restart();t=save('fg-usage-hub-entry');n=node(t,'com.rehab2:id/txtStatusSpeed');assert n is not None
  x1,y1,x2,y2=map(int,re.findall(r'\d+',n.get('bounds')));x=(x1+x2)//2;y=(y1+y2)//2
  shell(f'input swipe {x} {y} {x} {y} 1300');time.sleep(1);pin('0416')
 def permission(enabled):
  hub();tap(seek('com.rehab2:id/btnSettingsCatalog'),'com.rehab2:id/btnSettingsCatalog');pin('0416')
  tap(seek('▦ '+sl['ui.category.usage']),'▦ '+sl['ui.category.usage'])
  tap(seek(sl['setting.usage.tracking.title']),sl['setting.usage.tracking.title'])
  t=save('fg-usage-permission-'+str(enabled))
  switch=next(n for n in t.iter('node') if n.get('class')=='android.widget.Switch')
  assert switch.get('checked')==str(not enabled).lower(),'Permission was not preserved/default off'
  x1,y1,x2,y2=map(int,re.findall(r'\d+',switch.get('bounds')));shell(f'input tap {(x1+x2)//2} {(y1+y2)//2}')
  tap(save('fg-usage-permission-edited'),'android:id/button1')
  tap(seek(sl['ui.save']),sl['ui.save'])
  t=save('fg-usage-permission-confirm');assert sl['setting.usage.tracking.title'] in ET.tostring(t,encoding='unicode')
  tap(t,'android:id/button1');time.sleep(1)
 def learning():
  restart();t=save('fg-usage-learning-entry')
  if node(t,'UČENJE') is None:tap(t,'VEČ …');t=save('fg-usage-overflow')
  tap(t,'UČENJE')
 def top():
  for index in range(10):
   t=save('fg-usage-learning-top-'+str(index))
   if node(t,'◀ NAZAJ — KOMUNIKATOR') is not None:return t
   scroll_page(t,False)
  raise AssertionError('No exit from usage test')
 def total():
  hub();tap(seek('com.rehab2:id/btnSettingsHubPatient'),'com.rehab2:id/btnSettingsHubPatient')
  tap(seek('com.rehab2:id/btnTherapyRecords'),'com.rehab2:id/btnTherapyRecords');pin('0416')
  tap(seek(sl['overview.title']),sl['overview.title'])
  for index in range(14):
   t=save('fg-usage-summary-'+str(index))
   values=[n.get('text','') for n in t.iter('node') if n.get('visible')!='false' and n.get('text','').startswith(sl['usage.total']+':')]
   if values:return values[0]
   scroll_page(t)
  raise AssertionError('Measured interval missing from patient overview')
 learning();assert node(save('fg-usage-default-disabled'),sl['usage.visibleNotice']) is None
 permission(True);learning()
 assert node(save('fg-usage-visible-permission'),sl['usage.visibleNotice']) is not None
 tap(seek('Predmeti'),'Predmeti');tap(seek('Dve enaki sliki'),'Dve enaki sliki')
 tap(seek('ZAČNI'),'ZAČNI');time.sleep(2)
 tap(seek('PREMOR'),'PREMOR');t=save('fg-usage-paused');assert node(t,'NADALJUJ') is not None
 time.sleep(3);tap(t,'KONČAJ');tap(top(),'◀ NAZAJ — KOMUNIKATOR')
 first=total();assert int(re.search(r':\s*([\d\s\u00a0\u202f]+)',first).group(1).replace(' ','').replace('\u00a0','').replace('\u202f',''))>0
 time.sleep(3);second=total();assert second==first,'Usage grew in menus/background or across process restart'
 permission(False);learning()
 assert node(save('fg-usage-revoked-notice'),sl['usage.visibleNotice']) is None
 tap(seek('Predmeti'),'Predmeti');tap(seek('Dve enaki sliki'),'Dve enaki sliki');tap(seek('ZAČNI'),'ZAČNI')
 time.sleep(2);tap(seek('KONČAJ'),'KONČAJ');tap(top(),'◀ NAZAJ — KOMUNIKATOR')
 assert total()==first,'Revoked permission still collected intervals'
 assert shell(f'cat {data}/no_backup/aac-patients/active.properties')==active
 checks.append('Usage through protected real UI: default off, explicit enable with visible notice, voluntary task/pause/stop, persisted positive interval, no growth in menus/process restart, revoke prevents later task intervals; synthetic emulator only')
 restart()

def therapy_courses_ui(active):
 assert os.environ.get('GITHUB_ACTIONS')=='true' and shell('getprop ro.kernel.qemu').strip()=='1'
 sl=json.loads(Path('app/src/main/assets/localization/sl.json').read_text())
 t=save('fg-therapy-entry');n=node(t,'com.rehab2:id/txtStatusSpeed');assert n is not None
 x1,y1,x2,y2=map(int,re.findall(r'\d+',n.get('bounds')));x=(x1+x2)//2;y=(y1+y2)//2
 shell(f'input swipe {x} {y} {x} {y} 1300');time.sleep(1);pin('0416')
 tap(seek('com.rehab2:id/btnSettingsHubPatient'),'com.rehab2:id/btnSettingsHubPatient')
 tap(seek('com.rehab2:id/btnTherapyRecords'),'com.rehab2:id/btnTherapyRecords');pin('0416')
 for index in range(2):
  tap(seek(sl['therapy.add']),sl['therapy.add']);tap(save('fg-therapy-empty-'+str(index)),'android:id/button1')
  assert node(save('fg-therapy-invalid-'+str(index)),sl['therapy.invalid']) is not None
  if index:
   tap(seek(sl['therapy.type.other']),sl['therapy.type.other']);tap(save('fg-therapy-type'),sl['therapy.type.physical'])
  tap(seek(sl['therapy.start']),sl['therapy.start']);tap(save('fg-therapy-date-'+str(index)),'android:id/button1')
  tap(seek(sl['therapy.provider']),sl['therapy.provider']);enter('FG_SYNTHETIC_CLINICIAN_'+str(index));hide_keyboard()
  tap(save('fg-therapy-source-'+str(index)),'android:id/button1')
  t=save('fg-therapy-saved-'+str(index));assert 'FG_SYNTHETIC_CLINICIAN_'+str(index) in ET.tostring(t,encoding='unicode')
  # Existing timer now has an audited source. No second concurrent visit is synthesized.
  tap(seek(sl['screen.therapy.9a6dc6717c2c']),sl['screen.therapy.9a6dc6717c2c'])
  t=save('fg-therapy-started-'+str(index));assert node(t,sl['screen.therapy.0dd26f880865']) is not None
  tap(t,sl['screen.therapy.0dd26f880865']);tap(save('fg-therapy-stop-'+str(index)),'android:id/button1')
  t=save('fg-therapy-stopped-'+str(index));assert node(t,sl['screen.therapy.9a6dc6717c2c']) is not None
  tap(seek(sl['ui.report']),sl['ui.report']);t=save('fg-therapy-report-'+str(index))
  assert node(t,sl['patient.includeEventOriginals']).get('checked')=='false'
  tap(t,'android:id/button2')
  tap(seek(sl['screen.therapy.04614f1af043']),sl['screen.therapy.04614f1af043'])
  if index==0:tap(seek(sl['screen.therapy.50a459bc1dd0']),sl['screen.therapy.50a459bc1dd0'])
 t=save('fg-therapy-parallel');assert all('FG_SYNTHETIC_CLINICIAN_'+str(i) in ET.tostring(t,encoding='unicode') for i in range(2))
 assert shell(f'cat {data}/no_backup/aac-patients/active.properties')==active
 checks.append('Protected therapy UI: required source date, parallel courses with distinct types/providers, actual start/stop visits, originals off in export, existing patient UUID; synthetic emulator only')
 restart()
