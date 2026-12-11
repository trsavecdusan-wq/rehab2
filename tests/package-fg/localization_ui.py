"""Synthetic CI emulator only. Reuses existing protected UI and inspector's own database UID."""
def localization_ui(active):
 assert os.environ.get('GITHUB_ACTIONS')=='true' and shell('getprop ro.kernel.qemu').strip()=='1'
 probe=adb('shell','am','instrument','-w','-e','localizationTest','true','com.novarehab.ui850/.DumpInstrumentation')
 (out/'localization-repository.txt').write_text(probe)
 assert 'localizationTest=PASS:' in probe,probe
 for language in ['sl','uk','bilingual']:
  adb('pull',f'/sdcard/Android/data/com.novarehab.ui850/files/fg-settings-{language}.pdf',str(out/f'fg-settings-{language}.pdf'))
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
 # Reopen the native hub so its Android resources use the selected UI locale.
 shell('input keyevent KEYCODE_BACK');restart();t=save('fg-uk-main')
 n=node(t,'com.rehab2:id/txtStatusSpeed');assert n is not None
 x1,y1,x2,y2=map(int,re.findall(r'\d+',n.get('bounds')));x=(x1+x2)//2;y=(y1+y2)//2
 shell(f'input swipe {x} {y} {x} {y} 1300');time.sleep(1);pin('0416')
 t=save('fg-native-hub-uk');hubtext=ET.tostring(t,encoding='unicode')
 assert uk['screen.settings.patientDetail'] in hubtext and 'Ime, jezik in podatki skrbnika' not in hubtext
 assert node(t,uk['android.layout_activity_settings_txtsettingstitle_text']) is not None
 tap(t,'com.rehab2:id/btnSettingsCatalog');pin('0416');t=save('fg-catalog-uk-again')
 # Native language names are intentional and are not mixed-language report labels.
 picker=next(n.get('text') for n in t.iter('node') if n.get('text','').startswith('🌐 ') and 'Українська' in n.get('text',''))
 tap(t,picker);tap(save('fg-language-return'),'Slovenščina')
 tap(seek('⚙ VSE NASTAVITVE KATALOGA'),'⚙ VSE NASTAVITVE KATALOGA')
 assert node(save('fg-catalog-items'),'Poiščite nastavitev ali opis') is not None
 shell('input keyevent KEYCODE_BACK');restart()
 assert shell(f'cat {data}/no_backup/aac-patients/active.properties')==active
 checks.append('Protected catalog accessible, SL/UK context-help UI switch, return to communicator; patient UUID unchanged')
