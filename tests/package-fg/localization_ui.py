"""Synthetic CI emulator only. Reuses existing protected UI and inspector's own database UID."""
def localization_ui(active):
 assert os.environ.get('GITHUB_ACTIONS')=='true' and shell('getprop ro.kernel.qemu').strip()=='1'
 probe=adb('shell','am','instrument','-w','-e','localizationTest','true','com.novarehab.ui850/.DumpInstrumentation')
 (out/'localization-repository.txt').write_text(probe)
 assert 'localizationTest=PASS:' in probe,probe
 for language in ['sl','uk','bilingual']:
  adb('pull',f'/sdcard/Android/data/com.novarehab.ui850/files/fg-settings-{language}.pdf',str(out/f'fg-settings-{language}.pdf'))
 for language in ['sl','uk']:
  for name in ['age','no-age']:
   adb('pull',f'/sdcard/Android/data/com.novarehab.ui850/files/fg-patient-{name}-{language}.pdf',str(out/f'fg-patient-{name}-{language}.pdf'))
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
 speech=json.loads(shell(f'cat {data}/files/NovaRehab2/aac/config/speech_api.json'))
 assert speech['speed']==0.75,'Localized speed lost or stored as text'
 shell('input keyevent KEYCODE_BACK');t=save('fg-uk-values-saved')
 tap(t,'com.rehab2:id/btnSettingsCatalog');pin('0416');t=save('fg-catalog-uk-again')
 # Native language names are intentional and are not mixed-language report labels.
 picker=next(n.get('text') for n in t.iter('node') if n.get('text','').startswith('🌐 ') and 'Українська' in n.get('text',''))
 tap(t,picker);tap(save('fg-language-return'),'Slovenščina')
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
  assert node(calendar,pack['ui.chooseDate']) is not None and node(calendar,pack['ui.clearDate']) is not None, 'Localized calendar did not open; inspect logcat for crash'
  assert shell('pidof '+pkg).strip()==pid_before,'Opening calendar crashed/restarted the app'
  tap(calendar,'android:id/button2')
  shell('input keyevent KEYCODE_BACK')
  shell('input keyevent KEYCODE_BACK')
 restart();reopened=save('fg-main-flag-restart')
 assert node(reopened,'com.rehab2:id/btnVideoCalls').get('text')==sl['screen.modules.label.video']
 checks.append('Main flag after explicit UI preference: immediate SL/UK modules, PIN, newly opened native settings, persistent display/speech language; process/grid identities and unrelated profile/professional/recipient preferences preserved')
 assert shell(f'cat {data}/no_backup/aac-patients/active.properties')==active
 startup_traces=out/'localization-startup-stacks';startup_traces.mkdir(exist_ok=True)
 adb('pull','/data/anr',str(startup_traces),check=False)
 checks.append('Protected catalog and native hub SL/UK; translated gender/speed save stable MALE/0.75 across language and process restart; patient UUID unchanged. Synthetic emulator only, network blocked')
