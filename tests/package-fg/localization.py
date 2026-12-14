"""Pack contract checks, not a claim that un-migrated screens are localized."""
import json,re,unittest,xml.etree.ElementTree as ET
from pathlib import Path
ROOT=Path(__file__).resolve().parents[2]
ASSETS=ROOT/'app/src/main/assets/localization'
def load(name):
    def unique(pairs):
        result={}
        for k,v in pairs:
            if k in result:raise ValueError('duplicate key '+k)
            result[k]=v
        return result
    return json.loads((ASSETS/name).read_text(encoding='utf-8'),object_pairs_hook=unique)
def kotlin_arguments(value):
    parts=[];start=0;depth=0;quoted=False;escape=False
    for i,c in enumerate(value):
        if quoted:
            if escape:escape=False
            elif c=='\\':escape=True
            elif c=='"':quoted=False
        elif c=='"':quoted=True
        elif c in '([{':depth+=1
        elif c in ')]}':depth-=1
        elif c==',' and depth==0:parts.append(value[start:i].strip());start=i+1
    parts.append(value[start:].strip());return parts

class LocalizationTest(unittest.TestCase):
    def test_module_settings_labels(self):
        for pack in self.packs.values():
            for key in ['ui.category.modules','ui.orderUp','ui.orderDown']:self.assertIn(key,pack)
            for field in ['moduleVideo','moduleGallery','moduleMirror','moduleApps','moduleMusic','moduleLearning','moduleHeight','moduleOrder']:
                for part in ['title','help']:self.assertIn(f'setting.modules.{field}.{part}',pack)
    @classmethod
    def setUpClass(cls):
        cls.languages=load('manifest.json')['languages'];cls.packs={lang:load(lang+'.json') for lang in cls.languages}
    def test_mirror_settings_catalog_labels(self):
        for pack in self.packs.values():
            self.assertIn('ui.category.mirror',pack)
            for field in ['mirrorPhoto','mirrorSound','mirrorRearSeconds','mirrorIdleSeconds']:
                for part in ['title','help']:
                    self.assertTrue(pack['setting.mirror.'+field+'.'+part].strip())

    def test_offline_settings_help_catalog(self):
        source=(ROOT/'app/src/main/java/com/rehab2/settings/SettingsHelp.kt').read_text(encoding='utf-8')
        topics=re.findall(r'Topic\("([a-z]+)",Destination\.',source)
        self.assertEqual(len(topics),len(set(topics)))
        self.assertGreaterEqual(len(topics),12)
        ui=(ROOT/'app/src/main/java/com/rehab2/SettingsCenterActivity.kt').read_text(encoding='utf-8')
        keys=set(re.findall(r't\("(settingsHelp[a-zA-Z]*)"\)',ui))
        for language,pack in self.packs.items():
            for topic in topics:
                for part in ['title','body','keywords']:self.assertTrue(pack[f'help.settings.{topic}.{part}'].strip(),(language,topic,part))
            for key in keys:self.assertTrue(pack['ui.'+key].strip(),(language,key))

    def test_supported_contract(self):
        self.assertIn('sl',self.languages);self.assertIn('uk',self.languages);self.assertEqual(len(set(self.languages)),len(self.languages))
        for lang,d in self.packs.items():
            self.assertEqual(set(d),set(self.packs['sl']),lang)
            self.assertTrue(all(isinstance(v,str) and v.strip() for v in d.values()))
    def test_patient_dates_and_event_catalog(self):
        for p in self.packs.values():
            for field in ['type','date','time','zone','description','notes','provider','archived']:
                self.assertIn('patient.eventField.'+field,p)
            for type in ['stroke','injury','operation','treatment_start','rehab_admission','treatment_end','other']:
                self.assertIn('patient.eventType.'+type,p)
            for plural in ['one','two','few','many','other']: self.assertIn('patient.years.'+plural,p)
        source=(ROOT/'app/src/main/java/com/rehab2/aac/PatientProfileSettings.kt').read_text(encoding='utf-8')
        self.assertNotIn('.put("age",',source)
        self.assertIn('PatientDates.age(birthDate,reference)',source)
    def test_overview_catalog(self):
        for pack in self.packs.values():
            for category in ['health','rehabilitation','therapy','activity','settings','correction']:
                self.assertIn('overview.category.'+category,pack)
            for name in ['TherapyActivity.kt','patient/PatientOverview.kt','settings/PatientOverviewReports.kt']:
                source=(ROOT/'app/src/main/java/com/rehab2'/name).read_text(encoding='utf-8')
                for key in re.findall(r'"((?:overview|patient|therapy|rehab)\.[a-zA-Z0-9_.]+)"',source):
                    if not key.endswith('.'):self.assertTrue(key in pack or key+'.other' in pack,(name,key))
    def test_usage_catalog(self):
        for pack in self.packs.values():
            for field in ['tracking','startedOn']:
                for part in ['title','help']:self.assertIn(f'setting.usage.{field}.{part}',pack)
            for module in ['learning','communication','game','drawing','music']:self.assertIn('usage.activity.'+module,pack)
            for name in ['LearningActivity.kt','TherapyActivity.kt','settings/PatientUsageReports.kt','patient/PatientOverview.kt']:
                for key in re.findall(r'"(usage\.[a-zA-Z0-9_.]+)"',(ROOT/'app/src/main/java/com/rehab2'/name).read_text(encoding='utf-8')):
                    if not key.endswith('.'):self.assertIn(key,pack)
    def test_games_catalog(self):
        for pack in self.packs.values():
            for name in ['gamesEnabled','memoryPairs','blocksLevel','bubblesLevel','butterflyLevel','puzzleLevel','puzzlePhotosEnabled','memoriesLevel','memoriesPhotosEnabled','automaticFall','fallIntervalMs']:
                for part in ['title','help']:self.assertIn(f'setting.games.{name}.{part}',pack)
            source=(ROOT/'app/src/main/java/com/rehab2/GamesActivity.kt').read_text(encoding='utf-8')
            for key in re.findall(r'\bt\("([a-zA-Z0-9_.]+)"',source):self.assertTrue('games.'+key in pack,key)
            for kind in ['memory','blocks']:
                for part in ['title','help','result']:self.assertIn(f'games.{kind}.{part}',pack)
            for kind in ['bubbles','butterfly']:
                for part in ['title','help','choose']:self.assertTrue(f'games.{kind}.{part}' in pack,(kind,part))
            for part in ['title','help','permission','empty','missing','selectPhoto','choosePiece','chooseSlot']:self.assertTrue(f'games.puzzle.{part}' in pack,part)
            for part in ['title','help','permission','empty','missing','selectPhoto','photo','previousPhotos','nextPhotos','reference','resultMeaning']:self.assertIn(f'games.memories.{part}',pack)
            for question in range(3):
                self.assertIn(f'games.memories.question.{question}',pack)
                for option in range(3 if question==0 else 4):self.assertIn(f'games.memories.answer.{question}.{option}',pack)
            for symbol in range(6):self.assertIn(f'games.symbol.{symbol}',pack)
            self.assertIn('ui.category.games',pack)
            for name in ['TherapyActivity.kt','settings/GameReports.kt','settings/PatientOverviewReports.kt','patient/PatientOverview.kt']:
                for key in re.findall(r'"(gameReport\.[a-zA-Z0-9_.]+)"',(ROOT/'app/src/main/java/com/rehab2'/name).read_text(encoding='utf-8')):
                    if not key.endswith('.'):self.assertTrue(key in pack,key)
            for outcome in ['ACTIVE','PAUSED','COMPLETED','DECLINED','STOPPED','INTERRUPTED_BY_CALL','INTERRUPTED']:self.assertTrue('gameReport.outcome.'+outcome in pack,outcome)
    def test_placeholder_parity(self):
        placeholders=lambda text:sorted(re.findall(r'\{([a-zA-Z][a-zA-Z0-9_]*)\}',text))
        for lang,d in self.packs.items():
            for key,value in d.items():self.assertEqual(placeholders(value),placeholders(self.packs['sl'][key]),(lang,key))
    def test_drawing_catalog(self):
        source=(ROOT/'app/src/main/java/com/rehab2/DrawingActivity.kt').read_text(encoding='utf-8')
        for pack in self.packs.values():
            for key in re.findall(r'\bt\("([a-zA-Z0-9_.]+)"',source):
                if not key.endswith('.'):self.assertTrue('drawing.'+key in pack,key)
            for name in ['drawingEnabled','drawingWidth','drawingColor','drawingMotifs']:
                for part in ['title','help']:self.assertTrue(f'setting.drawing.{name}.{part}' in pack,name)
            for group,values in {'motif':['free','line','circle','square','triangle','flower','tree','butterfly','dots','letter'],'mode':['free','trace','copy'],'tool':['pen','line','ellipse','rectangle','triangle'],'color':['blue','black','green','red']}.items():
                for value in values:self.assertTrue(f'drawing.{group}.{value}' in pack,(group,value))
            self.assertTrue('ui.category.drawing' in pack)
    def test_music_catalog(self):
        source=(ROOT/'app/src/main/java/com/rehab2/MusicActivity.kt').read_text(encoding='utf-8')
        keys=set(re.findall(r'\bt\("([a-zA-Z0-9_.]+)"',source))
        keys.update(['empty','choose','all','favorites','play','pause','again','playing','ended','loading','paused','removeFavorite','addFavorite'])
        for pack in self.packs.values():
            for key in keys:self.assertTrue('music.'+key in pack,key)
    def test_required_literal_keys(self):
        for path in (ROOT/'app/src/main/java/com/rehab2').rglob('*.kt'):
            for key in re.findall(r'"((?:android|ui|screen|setting|content|value|editor|csv|unit|mail|clinical|guide|diagnostics|call|phone|web|audio|personal\.error|radio\.backup)\.[a-zA-Z0-9_.]+)"',path.read_text(encoding='utf-8')):
                if key.endswith('.') or key in ['content.json']:continue
                # These are typed backup payload filenames, never user-facing message keys.
                if path.name in ('PatientSnapshot.kt','PatientRestoreStage.kt') and key in ('clinical.rdb','clinical.verify'):continue
                # Exact Samsung framework preference filename, not a UI translation key.
                if path.name=='PortablePreferences.kt' and key=='android.app.ActivityThread.IDS':continue
                self.assertTrue(key in self.packs['sl'],f'{path.name}: {key}')
    def test_diagnostics_dynamic_keys(self):
        source=(ROOT/'app/src/main/java/com/rehab2/calls/CallDiagnostics.kt').read_text(encoding='utf-8')
        fields=re.findall(r'"(\w+)"',re.search(r'val fields=setOf\((.*?)\)',source).group(1))
        for field in fields:self.assertIn('diagnostics.field.'+field,self.packs['sl'])
    def test_localized_screens_have_no_inline_mixed_language(self):
        for name in ['CallPhoneActivity.kt','CallIncomingActivity.kt','CallDiagnosticsActivity.kt','CallSettingsActivity.kt','CallContactsActivity.kt','SettingsGuide.kt',
                     'PatientPersonalizationActivity.kt','PersonalIconImportActivity.kt','LanaGridImportActivity.kt','SpeechRepairActivity.kt','DevelopmentReviewActivity.kt',
                     'LearningActivity.kt','LearningSettingsActivity.kt','camera/PatientModules.kt','camera/MirrorPanel.kt','camera/MirrorSettings.kt','camera/PatientGallery.kt','rehabilitation/LearningCatalog.kt',
                     'LiveCaptureActivity.kt','LiveTestActivity.kt','aac/QuestionChoicePanel.kt','AacEditorActivity.kt','aac/AacEditorAudit.kt','calls/CallUpdates.kt','patient/LanaIconOffer.kt']:
            source=(ROOT/'app/src/main/java/com/rehab2'/name).read_text(encoding='utf-8')
            self.assertNotRegex(source,r'"[^"\n]*[А-Яа-яІіЇїЄєҐґ][^"\n]*"',name)
    def test_android_format_arguments(self):
        for lang,d in self.packs.items():
            for key,value in d.items():
                if key.startswith('android.'):
                    spec=lambda s:sorted(re.findall(r'%(?:\d+\$)?[a-zA-Z%]',s))
                    self.assertEqual(spec(value),spec(self.packs['sl'][key]),(lang,key))
    def test_layout_text_uses_central_resources(self):
        # Station brands, technical abbreviations and symbolic icons are not translated.
        allowed={'ROKS\nUA','Kiss\nFM','Nashe\nUA','MP3','AAC','100% 4G'}
        ns='{http://schemas.android.com/apk/res/android}'
        for path in (ROOT/'app/src/main/res/layout').glob('*.xml'):
            for element in ET.parse(path).iter():
                for attribute in ['text','hint','contentDescription']:
                    value=element.get(ns+attribute,'')
                    if value.startswith(('@','?')) or value in allowed:continue
                    self.assertNotRegex(value,r'[a-zA-ZčšžČŠŽА-Яа-яІіЇїЄєҐґ]',str(path))
    def test_sl_pack_has_no_inline_uk_translation(self):
        for key,value in self.packs['sl'].items():
            if key=='android.language_label_uk':continue # language autonym
            self.assertNotRegex(value,r'[А-Яа-яІіЇїЄєҐґ]',key)
    def test_webview_keys_and_no_inline_translation(self):
        source=(ROOT/'app/src/main/assets/calls/call.js').read_text(encoding='utf-8')
        for key in re.findall(r"'(web\.[a-zA-Z0-9]+)'",source):self.assertIn(key,self.packs['sl'])
        self.assertNotRegex(source,r'[А-Яа-яІіЇїЄєҐґ]')
        html=(ROOT/'app/src/main/assets/calls/call.html').read_text(encoding='utf-8')
        self.assertIn('<meta charset="utf-8">',html)
    def test_required_dynamic_keys(self):
        catalog=(ROOT/'app/src/main/java/com/rehab2/settings/SettingsCatalog.kt').read_text(encoding='utf-8')
        for name,category in re.findall(r's\("(\w+)","(\w+)"',catalog):
            for suffix in ['title','help']:self.assertIn('setting.learning.'+name+'.'+suffix,self.packs['sl'])
            self.assertIn('ui.category.'+category,self.packs['sl'])
        csv=(ROOT/'app/src/main/java/com/rehab2/settings/SettingsCsv.kt').read_text(encoding='utf-8')
        for col in re.findall(r'"(\w+)"',re.search(r'val columns=listOf\((.*?)\)',csv).group(1)):self.assertIn('csv.'+col,self.packs['sl'])
        for name,prefix in [('CallPairActivity.kt','call.pair.'),('BackupSettingsActivity.kt','screen.backup.')]:
            source=(ROOT/'app/src/main/java/com/rehab2'/name).read_text(encoding='utf-8')
            for key in re.findall(r'\bt\("(\w+)"',source):self.assertIn(prefix+key,self.packs['sl'],name)
        for mode in ['ALWAYS_ON','BATTERY_SAVER','POWER_SLEEP']:self.assertIn('screen.power.mode.'+mode,self.packs['sl'])
        for index in range(3):self.assertIn('screen.settings.speed.'+str(index),self.packs['sl'])
        for index in range(7):self.assertIn('screen.settings.auditPath.'+str(index),self.packs['sl'])
    def test_radio_and_ai_enum_labels(self):
        base=ROOT/'app/src/main/java/com/rehab2'
        for path,name,prefix in [('radio/RadioPlayerController.kt','Status','screen.radio.status.'),
                                 ('aac/ai/AacSuggestion.kt','SuggestionStatus','screen.ai.status.'),
                                 ('aac/ai/AacSuggestion.kt','TemporaryCategory','screen.ai.category.'),
                                 ('aac/ai/AacDuplicateDetector.kt','DuplicateKind','screen.ai.duplicate.')]:
            source=(base/path).read_text(encoding='utf-8')
            body=re.search(r'enum class '+name+r'\s*\{([^;}]+)',source).group(1)
            for value in body.split(','):self.assertIn(prefix+value.strip(),self.packs['sl'],path)
        source=(base/'AddRadioStationActivity.kt').read_text(encoding='utf-8')
        for field in ['GENRE_PRESETS','COUNTRY_GENRE_FILTERS']:
            body=re.search(field+r' = listOf\((.*?)\)',source,re.S).group(1)
            for value in re.findall(r'"(\w+)"',body):self.assertIn('screen.radio.genre.'+value.lower(),self.packs['sl'])
    def test_guide_translation_targets(self):
        source=(ROOT/'app/src/main/java/com/rehab2/SettingsGuideTopics.kt').read_text(encoding='utf-8')
        for target in re.findall(r'Step\("[^"]+", "[^"]+", "([^"]+)"\)',source):
            if target.startswith(('screen.','call.')):self.assertIn(target,self.packs['sl'])
    def test_module_and_draft_keys(self):
        base=ROOT/'app/src/main/java/com/rehab2'
        source=(base/'camera/PatientModules.kt').read_text(encoding='utf-8')
        for key in re.findall(r'\bt\(a,"([\w.]+)"\)',source):self.assertIn('screen.modules.'+key,self.packs['sl'])
        registry=(base/'settings/ModuleConfiguration.kt').read_text(encoding='utf-8')
        for key in re.findall(r'"(\w+)"',re.search(r'val ids=listOf\((.*?)\)',registry).group(1)):
            for pack in self.packs.values():self.assertIn('screen.modules.label.'+key,pack)
        source=(base/'aac/DevelopmentDrafts.kt').read_text(encoding='utf-8')
        for key in re.findall(r'\bt\(c,"(\w+)"',source):self.assertIn('screen.draft.'+key,self.packs['sl'])
        for key in ['pending','approved','rejected','unknown']:self.assertIn('screen.draft.state.'+key,self.packs['sl'])
    def test_learning_catalog_language_data(self):
        source=(ROOT/'app/src/main/java/com/rehab2/rehabilitation/LearningCatalog.kt').read_text(encoding='utf-8')
        for kind,field in [('category','categories'),('mode','modes')]:
            values=re.findall(r'"(\w+)"',re.search(r'val '+field+r'=listOf\((.*?)\)',source).group(1))
            for value in values:self.assertIn('content.learning.'+kind+'.'+value,self.packs['sl'])
        for value in re.findall(r'concept\("(\w+)"',source):self.assertIn('content.learning.word.'+value,self.packs['sl'])
        for lang,d in self.packs.items():
            letters=d['content.learning.letters'].split('|')
            self.assertGreaterEqual(len(letters),6);self.assertEqual(len(letters),len(set(letters)))
            self.assertTrue(all(v.strip()==v and v for v in letters),lang)
        self.assertEqual(self.packs['uk']['content.learning.word.water'],'вода')
        self.assertEqual(self.packs['sl']['content.learning.word.water'],'voda')
        self.assertNotEqual(self.packs['sl']['content.learning.choose'],self.packs['uk']['content.learning.choose'])
        source=(ROOT/'app/src/main/java/com/rehab2/LearningSettingsActivity.kt').read_text(encoding='utf-8')
        reason=re.search(r'code.takeIf\{it in setOf\((.*?)\)',source).group(1)
        for key in re.findall(r'"(\w+)"',reason)+['KEEP_CURRENT']:self.assertIn('content.learning.reason.'+key,self.packs['sl'])
    def test_unicode_and_no_encoding_corruption(self):
        self.assertIn('č',json.dumps(self.packs['sl'],ensure_ascii=False));self.assertIn('ї',json.dumps(self.packs['uk'],ensure_ascii=False))
        for d in self.packs.values():
            for key,value in d.items():self.assertNotIn('\ufffd',value,key);self.assertNotIn('\x00',value,key)
    def test_monitoring_sources_and_language_independent_status(self):
        for code in ['caregiver_history','patient_confirmed','caregiver_confirmed','observed_unknown']:
            for d in self.packs.values():self.assertIn('screen.monitor.source.'+code,d)
        base=ROOT/'app/src/main/java/com/rehab2'
        for path in ['aac/QuestionChoicePanel.kt','aac/LiveCapture.kt','aac/LiveReporting.kt']:
            source=(base/path).read_text(encoding='utf-8')
            self.assertNotRegex(source,r'status\.startsWith\(',path)
            self.assertNotIn('message?.contains("nastavljena")',source,path)
    def test_distinct_language_headers(self):
        self.assertNotEqual(self.packs['sl']['csv.new_value'],self.packs['uk']['csv.new_value'])
        for lang in ['sl','uk']:
            headers=[v for k,v in self.packs[lang].items() if k.startswith('csv.')]
            self.assertEqual(len(headers),len(set(headers)))
    def test_editor_workflow_and_language_picker(self):
        for code in ['NOT_TESTED','PASS','FAIL']:
            for pack in self.packs.values():self.assertIn('editor.workflow.'+code,pack)
        source=(ROOT/'app/src/main/java/com/rehab2/AacEditorActivity.kt').read_text(encoding='utf-8')
        # All editor dialog prompts use the shared catalog, including less frequently used errors.
        self.assertNotRegex(source,r'\.set(?:Title|Message|PositiveButton|NegativeButton|NeutralButton)\("[^"\n]*[A-Za-zČŠŽčšž]')
        self.assertNotIn('resolveLabel(item, "sl")',source)
        self.assertIn('L10n.supported()',source)
    def test_communicator_builtin_content_keys(self):
        for language,pack in self.packs.items():
            for concept in ['water','juice','coffee','tea','wc','help','yes','no','home','pain','tired','food']:
                for field in ['label','speech']:self.assertIn('content.aac.word.'+concept+'.'+field,pack)
            for digit in range(10):self.assertIn('content.aac.digit.'+str(digit),pack)
            source=(ROOT/'app/src/main/java/com/rehab2/aac/AacVendingScenario.kt').read_text(encoding='utf-8')
            for product in re.findall(r'Product\("([a-z_]+)"',source):self.assertIn('content.vending.product.'+product,pack)
    def test_calendar_and_weather_keys(self):
        for language,pack in self.packs.items():
            for field,values in [('weekday',range(1,8)),('ordinal',range(1,32)),('month',range(12)),
                                 ('greeting',['morning','day','evening','night']),
                                 ('weather',['clear','cloud','fog','drizzle','rain','snow','storm'])]:
                for value in values:self.assertIn(f'content.orientation.{field}.{value}',pack)
        for name in ['StatusOrientationSpeaker','WeatherClient']:
            source=(ROOT/f'app/src/main/java/com/rehab2/aac/{name}.kt').read_text(encoding='utf-8')
            self.assertNotRegex(source,r'normalizedLanguage == "uk"|languageCode == "uk"')
            self.assertNotRegex(source,r'"[^"\n]*[А-Яа-яІіЇїЄєҐґ][^"\n]*"')
    def test_profile_and_placement_state_is_not_translated_text(self):
        source=(ROOT/'app/src/main/java/com/rehab2/AacPackSettingsActivity.kt').read_text(encoding='utf-8')
        self.assertNotRegex(source,r'isEmptyOrInvalid = warnings\.any')
        self.assertNotRegex(source,r'hasEnoughSpace = .*skippedLines\.(?:none|any)')
    def test_library_display_keeps_stored_content_language(self):
        source=(ROOT/'app/src/main/java/com/rehab2/AacPackSettingsActivity.kt').read_text(encoding='utf-8')
        self.assertIn('editAacLabelSl.setText(storedItemLabel(item, "sl"))',source)
        self.assertNotIn('editAacLabelSl.setText(itemLabel(item))',source)
        for enum,names in [('ItemTranslationStatus',['TRANSLATED','MISSING','PENDING']),
                           ('TherapistIconSourceFilter',['ALL','SOCA','CUSTOM','ARASAAC','SYSTEM']),
                           ('LibraryIconSource',['SOCA','CUSTOM','ARASAAC'])]:
            for name in names:
                for pack in self.packs.values():self.assertIn(f'screen.pack.{enum}.{name}',pack)
        body=source[source.index('private fun buildFixedTopRowStatus('):source.index('private fun saveTherapistAacItem(')]
        self.assertNotRegex(body,r'\.set(?:Title|Message|PositiveButton|NegativeButton|NeutralButton)\("[^"\n]*[A-Za-zČŠŽčšž]')
    def test_editor_does_not_require_a_slovenian_translation(self):
        source=(ROOT/'app/src/main/java/com/rehab2/AacPackSettingsActivity.kt').read_text(encoding='utf-8')
        self.assertNotIn('Vnesi slovenski tekst.',source)
        body=source[source.index('private fun saveTherapistAacItem('):source.index('private fun isInvalidIconPath(')]
        self.assertNotRegex(body,r'\.set(?:Title|Message|PositiveButton|NegativeButton|NeutralButton)\("[^"\n]*[A-Za-zČŠŽčšž]')
    def test_repair_report_does_not_use_rendered_text_as_state(self):
        source=(ROOT/'app/src/main/java/com/rehab2/AacPackSettingsActivity.kt').read_text(encoding='utf-8')
        body=source[source.index('private fun repairPatientAacBootstrap('):source.index('private fun saveAacGridSize(')]
        self.assertNotIn('"Report path:" in result.reason',body)
        self.assertNotRegex(body,r'\.set(?:Title|Message|PositiveButton|NegativeButton|NeutralButton)\("[^"\n]*[A-Za-zČŠŽčšž]')
        for field in re.findall(r'line\("(\w+)"',body):
            for pack in self.packs.values():self.assertIn('screen.repair.'+field,pack)
        for state in ['no_aac_items','bootstrap_created','pages_already_exist','unknown']:
            for pack in self.packs.values():self.assertIn('screen.repair.bootstrap.'+state,pack)
    def test_shared_document_picker_and_operational_notices(self):
        base=ROOT/'app/src/main/java/com/rehab2'
        for path in ['TherapyActivity.kt','SettingsCenterActivity.kt']:
            source=(base/path).read_text(encoding='utf-8')
            self.assertRegex(source,r'ReportLanguagePicker\(this(?:,language)?\)')
            self.assertNotIn('languages.firstOrNull{it!=code}',source)
        for path in ['aac/AacAudioPlayer.kt','aac/OpenAiAacSpeechApiClient.kt','radio/RadioSettingsBackup.kt']:
            source=(base/path).read_text(encoding='utf-8')
            self.assertNotRegex(source,r'Toast\.makeText\([^,]+,\s*"[A-Za-zČŠŽčšž]')
        for key in ['ui.reportSecondaryLanguage','ui.bilingual']:
            for pack in self.packs.values():self.assertNotIn('SL + UK',pack[key])
    def test_guided_content_uses_shared_packs(self):
        base=ROOT/'app/src/main/java/com/rehab2/aac'
        source=(base/'AacQuestionEngine.kt').read_text(encoding='utf-8')
        for key in re.findall(r'question\("(\w+)"\)',source):
            for pack in self.packs.values():self.assertIn('content.guide.'+key,pack)
        for path in ['AacGuidedPromptEngine.kt','AacQuestionEngine.kt','AacSpeechPreparation.kt']:
            source=(base/path).read_text(encoding='utf-8')
            self.assertNotRegex(source,r'"[^"\n]*[А-Яа-яІіЇїЄєҐґ][^"\n]*"')
            self.assertNotIn('questionSl = "',source)
    def test_factory_content_and_structure_preserved(self):
        import hashlib
        baseline=json.loads((ROOT/'tests/package-fg/starter-baseline.json').read_text(encoding='utf-8'))
        source=(ROOT/'app/src/main/java/com/rehab2/aac/AacStarterContentV1.kt').read_text(encoding='utf-8')
        structure={}
        for line in source.splitlines():
            m=re.fullmatch(r'\s*starter\((.*)\),?',line)
            if not m:continue
            args=kotlin_arguments(m[1]);id=json.loads(args[0])
            args=[a for a in args if not re.match(r'(hasQuestion|questionByLanguage|labelByLanguage|speechTextByLanguage)\s*=',a)]
            structure[id]=hashlib.sha256(', '.join(args).encode()).hexdigest()
        self.assertEqual(structure,baseline['structural'],'Factory IDs, children, positions, paths or non-text behavior changed')
        for identity,expected in baseline['text'].items():
            id,lang=identity.split('.');p=self.packs[lang]
            values=[p.get(f'content.starter.{id}.{field}','') for field in ('label','speech','question')]
            self.assertTrue(values[0].strip() and values[1].strip(),identity)
            if lang=='uk' and id in baseline['ukRepairs']:
                self.assertRegex(values[0],r'[А-ЯІЇЄҐ]',identity)
            else:self.assertEqual(hashlib.sha256('\u001f'.join(values).encode()).hexdigest(),expected,identity)
        self.assertNotIn('defaultUkSpeechText(',source)
    def test_profile_speech_has_full_packs_and_safe_sync(self):
        for field in ['empty','my_name','my_age.FEMALE','my_age.MALE','my_birth_date.FEMALE','my_birth_date.MALE',
                      'my_home','my_country','my_language','my_caregiver','my_therapist','call_my_caregiver','call_my_therapist']:
            for pack in self.packs.values():self.assertIn('content.profile.'+field,pack)
        for path in ['SettingsActivity.kt','PatientSetupWizardActivity.kt']:
            source=(ROOT/'app/src/main/java/com/rehab2'/path).read_text(encoding='utf-8')
            self.assertIn('AacEditorStorage.syncProfileSpeech(this, previous, profile)',source)
            self.assertNotIn('profile.speechByItemId().map',source)
    def test_monitoring_messages_are_translated_after_storage(self):
        base=ROOT/'app/src/main/java/com/rehab2'
        for name in ['LiveTestSession','LiveCapture','LiveQuestionChoices','EventVideo']:
            source=(base/'aac'/f'{name}.kt').read_text(encoding='utf-8')
            for key in re.findall(r'"(monitor\.system\.[A-Za-z_]+)"',source):
                for pack in self.packs.values():self.assertIn(key,pack)
        for kind in ['session_start','session_stop','tap','ai_transcript','ai_visible','question_recognized','question_ended','capture_audio','capture_camera','video_start','video_end','note_observed','note_confirmed','review_unknown','review_confirmed']:
            for pack in self.packs.values():self.assertIn('monitor.event.'+kind,pack)
        source=(base/'aac/LiveReporting.kt').read_text(encoding='utf-8')
        self.assertIn('MonitoringText.jsonLine(row,language)',source)
        self.assertIn('L10n.messageToJson(it)',source)
        source=(base/'aac/LiveQuestionChoices.kt').read_text(encoding='utf-8')
        self.assertNotIn('if(language=="uk")',source)
        for id in ['no','yes','not_this']:
            for pack in self.packs.values():self.assertIn('content.answer.'+id,pack)
    def test_legacy_errors_and_audio_diagnostics_use_shared_packs(self):
        import hashlib
        originals=json.loads((ROOT/'tests/package-fg/legacy-error-keys.json').read_text(encoding='utf-8'))
        for original in originals:
            key='error.legacy.'+hashlib.sha256(original.encode()).hexdigest()[:16]
            for pack in self.packs.values():self.assertIn(key,pack)
        for key in ['started','completed','cancelled','failed','inputReady','unknown','timing','playerStartMs','firstPositionMs','cacheLookupMs','mediaPosition']:
            for pack in self.packs.values():self.assertIn('audio.diagnostic.'+key,pack)
        for name in ['AllowedAppsActivity','KioskSettingsActivity','AdminSuggestionsActivity','LanaGridImportActivity','DevelopmentReviewActivity','PersonalIconImportActivity','PersonalIconDisplayActivity']:
            source=(ROOT/'app/src/main/java/com/rehab2'/f'{name}.kt').read_text(encoding='utf-8')
            self.assertNotRegex(source,r'(?:it|error|exceptionOrNull\(\)\?)\.message',name)
    def test_update_diagnostics_have_no_language_dependent_state(self):
        base=ROOT/'app/src/main/java/com/rehab2'
        client=(base/'update/GitHubUpdateClient.kt').read_text(encoding='utf-8')
        downloader=(base/'update/ApkDownloadManager.kt').read_text(encoding='utf-8')
        ui=(base/'BackupSettingsActivity.kt').read_text(encoding='utf-8')
        for key in re.findall(r'"(update\.failure\.\w+)"',client):
            for pack in self.packs.values():self.assertIn(key,pack)
        for key in re.findall(r'detail\("(\w+)"',client):
            for pack in self.packs.values():self.assertIn('update.diagnostic.'+key,pack)
        for key in re.findall(r'message\("(\w+)"',downloader):
            for pack in self.packs.values():self.assertIn('update.download.'+key,pack)
        self.assertNotIn('toUserFriendlyCheckStatus',ui)
        self.assertNotIn('toUserFriendlyDownloadStatus',ui)
        self.assertNotIn('status.contains("Prena"',ui)
        self.assertNotIn('error.message',client)
        self.assertNotIn('connection.responseMessage',client)
        for source in ['SOCA','ARASAAC','PATIENT','PATIENT_PHOTO','CUSTOM','CUSTOM_PHOTO','PLACE_PHOTO','SYSTEM']:
            for pack in self.packs.values():self.assertIn('icon.source.'+source,pack)
    def test_fallback_graph_unchanged_and_fully_localized(self):
        import hashlib
        source=(ROOT/'app/src/main/java/com/rehab2/aac/AacRuntimeDefaults.kt').read_text(encoding='utf-8')
        baseline=json.loads((ROOT/'tests/package-fg/fallback-baseline.json').read_text(encoding='utf-8'))
        structure={}
        for line in source.splitlines():
            m=re.fullmatch(r'\s*mainAacItem\((.*)\),?',line)
            if not m:continue
            args=kotlin_arguments(m[1]);id=json.loads(args[0]);has_question=any(a=='hasQuestion = true' for a in args)
            args=[a for a in args if not re.match(r'(hasQuestion|questionByLanguage)\s*=',a)]
            structure[id]=hashlib.sha256(', '.join(args).encode()).hexdigest()
            for field in ['label','speech']+(['question'] if has_question else []):
                for pack in self.packs.values():self.assertIn(f'content.fallback.{id}.{field}',pack)
        self.assertEqual(structure,baseline,'Fallback navigation or behavior changed during localization')
    def test_draft_review_uses_manifest_languages_and_original_content(self):
        for field in ['label','speech','reason','motif','meaning','placement','missing']:
            for pack in self.packs.values():self.assertIn('draft.field.'+field,pack)
        ui=(ROOT/'app/src/main/java/com/rehab2/DevelopmentReviewActivity.kt').read_text(encoding='utf-8')
        self.assertIn('DraftContent.languages(row)',ui)
        self.assertIn('DraftContent.set(row,identity.first,identity.second',ui)
        self.assertNotIn('"labelSl" to',ui)
        storage=(ROOT/'app/src/main/java/com/rehab2/aac/DevelopmentDrafts.kt').read_text(encoding='utf-8')
        self.assertIn('DraftContent.copyIncoming(row,p)',storage)
        self.assertIn('DraftContent.approvedLanguages(row)',storage)
    def test_translation_source_is_not_fixed_to_slovenian(self):
        source=(ROOT/'app/src/main/java/com/rehab2/aac/AacStoredTranslationCache.kt').read_text(encoding='utf-8')
        self.assertIn('AacTranslationSource.from(item)',source)
        self.assertNotIn('val sourceLabel = item.labelSl',source)
        self.assertNotIn('normalizedLanguage == AacLanguageResolver.DEFAULT_LANGUAGE_CODE',source)
        self.assertIn('itemsText!=snapshot.content',source)
        self.assertIn('store.currentPatientId()!=snapshot.owner',source)
        self.assertIn('document.commit(expected,output.toByteArray(Charsets.UTF_8))',source)
    def test_composition_sentences_use_central_packs(self):
        import hashlib
        fixture=json.loads((ROOT/'tests/package-fg/composition-baseline.json').read_text(encoding='utf-8'))
        for original,translation in fixture.items():
            key='content.composition.'+hashlib.sha256(original.encode()).hexdigest()[:12]
            self.assertEqual(self.packs['sl'][key],original)
            self.assertEqual(self.packs['uk'][key],translation)
        for name in ['AacNaturalSentenceBuilder','AacWcV1SentenceBuilder']:
            source=(ROOT/'app/src/main/java/com/rehab2/aac'/f'{name}.kt').read_text(encoding='utf-8')
            for key in re.findall(r'"(content\.composition\.[a-f0-9]+)"',source):
                for pack in self.packs.values():self.assertIn(key,pack)
            self.assertNotRegex(source,r'-> "[^"\n]*[čšžČŠŽ]')
    def test_complete_composition_lexicon(self):
        import hashlib
        source=(ROOT/'app/src/main/java/com/rehab2/aac/AacSentenceBuilder.kt').read_text(encoding='utf-8')
        for key in re.findall(r'"(content\.sentence\.[A-Za-z0-9_.]+)"',source):
            for pack in self.packs.values():self.assertIn(key,pack)
        for original,translation in json.loads((ROOT/'tests/package-fg/sentence-uk-reviewed.json').read_text(encoding='utf-8')).items():
            key='content.sentence.'+hashlib.sha256(original.encode()).hexdigest()[:12]
            self.assertEqual(self.packs['sl'][key],original)
            self.assertEqual(self.packs['uk'][key],translation)
        self.assertNotRegex(source,r'-> "[^"\n]*[čšžČŠŽ]')
        self.assertNotIn('return "Boli me."',source)
    def test_reserve_speech_and_clip_metadata_are_localized(self):
        for id in ['cold_water','warm_water','sparkling_water','still_water','water','tea','juice','coffee','milk','lemonade']:
            for field in ['label','tile','sentence']:
                for pack in self.packs.values():self.assertIn(f'content.drink.{id}.{field}',pack)
        for name in ['AacMeaningEngine','AacSentenceStateManager','AacAudioPlayer']:
            source=(ROOT/'app/src/main/java/com/rehab2/aac'/f'{name}.kt').read_text(encoding='utf-8')
            self.assertNotRegex(source,r'(?:->|return) "[^"\n]*[čšžČŠŽ]')
        source=(ROOT/'app/src/main/java/com/rehab2/aac/EventClips.kt').read_text(encoding='utf-8')
        self.assertIn('.put("understanding","unconfirmed")',source)
        self.assertIn('.put("questionKind",if(technicalTest)',source)
    def test_legacy_page_profiles_have_shared_catalogs(self):
        for id in ['dom','video_call','real_world','trgovina','avtomat']:
            for pack in self.packs.values():self.assertIn('content.aacProfile.'+id,pack)
        for id in ['water','juice','food','wc','help']:
            for pack in self.packs.values():self.assertIn('content.repository.'+id+'.label',pack)
        source=(ROOT/'app/src/main/java/com/rehab2/aac/AacRepository.kt').read_text(encoding='utf-8')
        self.assertIn('AacLanguageFields.read(itemJson)',source)
        self.assertNotIn('"Brez oznake"',source)
        source=(ROOT/'app/src/main/java/com/rehab2/aac/AacV2PageAdapter.kt').read_text(encoding='utf-8')
        for field in ['labelByLanguage','speechTextByLanguage','questionByLanguage','baseLanguage']:
            self.assertIn(field+' =',source)
    def test_context_labels_match_originals_and_shared_catalog(self):
        baseline=json.loads((ROOT/'tests/package-fg/anatomy-language-baseline.json').read_text(encoding='utf-8'))
        self.assertEqual(len(baseline),28)
        for context,values in baseline.items():
            for language in self.languages:
                for field in ['label','speech']:
                    self.assertEqual(self.packs[language]['content.anatomy.'+context+'.'+field],values[language+'.'+field])
        source=(ROOT/'app/src/main/java/com/rehab2/calls/CallIdentity.kt').read_text(encoding='utf-8')
        self.assertNotIn('Pacient /',source);self.assertNotIn('Kontakt /',source)
        for field in ['patient','contact']:
            for pack in self.packs.values():self.assertIn('call.identity.'+field,pack)
    def test_sample_catalog_translations_and_shape(self):
        rows=json.loads((ROOT/'app/src/main/assets/aac/sample_catalog.json').read_text(encoding='utf-8'))['items']
        self.assertEqual(len(rows),38)
        for row in rows:
            self.assertNotIn('labelSl',row);self.assertNotIn('speakTextUk',row)
            for field in ['label','speech']:
                for pack in self.packs.values():self.assertIn('content.sample.'+row['id']+'.'+field,pack)
        source=(ROOT/'app/src/main/java/com/rehab2/aac/AacSampleContentCreator.kt').read_text(encoding='utf-8')
        self.assertIn('if (itemsFile.exists())',source)
        self.assertIn('if (profileFile.exists())',source)
        self.assertIn('L10n.supported()',source)
        self.assertNotIn('speechSl = "',source)
    def test_call_language_uses_central_manifest(self):
        js=(ROOT/'app/src/main/assets/calls/call.js').read_text(encoding='utf-8')
        native=(ROOT/'app/src/main/java/com/rehab2/calls/CallMediaView.kt').read_text(encoding='utf-8')
        backend=(ROOT/'backend/calls.mjs').read_text(encoding='utf-8')
        self.assertIn('Object.keys(globalThis.REHAB_CALL_I18N.languages)',js)
        self.assertNotIn("['sl','uk'].includes",js)
        self.assertIn('value in com.rehab2.settings.L10n.supported()',native)
        self.assertIn('supportedLanguages.includes(b.language)',backend)
    def test_ai_review_does_not_require_sl_original(self):
        root=ROOT/'app/src/main/java/com/rehab2'
        model=(root/'aac/ai/AacSuggestion.kt').read_text(encoding='utf-8')
        repository=(root/'aac/ai/AacSuggestionRepository.kt').read_text(encoding='utf-8')
        ui=(root/'AdminSuggestionsActivity.kt').read_text(encoding='utf-8')
        self.assertIn('DraftContent.value',model)
        self.assertIn('value.label(value.baseLanguage).isBlank()',repository)
        self.assertNotIn('value.labelSl.isNotBlank()',repository)
        self.assertIn('val languages=s.languages()',ui)
        self.assertNotIn('"p0" to s.labelSl',ui)
        for key in ['limit','exactDuplicate','possibleDuplicate','unknownId','required']:
            for pack in self.packs.values():self.assertIn('screen.ai.error.'+key,pack)
    def test_keyword_defaults_are_localized_and_neutral(self):
        for language in self.languages:
            words=self.packs[language]['content.keyword.defaults'].split('|')
            self.assertTrue(all(word.strip()==word and word for word in words))
            self.assertEqual(len(words),len(set(words)))
            self.assertNotIn('dušan',words);self.assertNotIn('žana',words)
        source=(ROOT/'app/src/main/java/com/rehab2/aac/AacKeywordListenerSettings.kt').read_text(encoding='utf-8')
        self.assertIn('if(json.has("keywords"))',source)
        self.assertNotIn('DEFAULT_KEYWORDS',source)
    def test_no_new_direct_user_prose(self):
        # A guard for literal UI assignments/dialogs. Interpolated expressions and
        # original patient content have separate runtime tests; this is not a Kotlin parser.
        pattern=re.compile(r'(?:\b(?:text|hint|contentDescription)\s*=|\.(?:setText|setTitle|setMessage|setPositiveButton|setNegativeButton|setNeutralButton)\s*\(|Toast\.makeText\([^,]+,)\s*"((?:[^"\\]|\\.)*)"')
        for path in (ROOT/'app/src/main/java').rglob('*'):
            if path.suffix not in ['.kt','.java']:continue
            source=path.read_text(encoding='utf-8-sig')
            for line in source.splitlines():
                if line.lstrip().startswith(('//','*')):continue
                for match in pattern.finditer(line):
                    value=match[1]
                    if '$' in value or not re.search('[a-zA-ZčšžČŠŽА-Яа-яІіЇїЄєҐґ]',value):continue
                    if value=='AAC CATEGORY TRACE: waiting':
                        self.assertEqual(path.name,'AacCommunicatorActivity.kt')
                        body=source[source.index('private fun addWaterTraceDebugView'):source.index('private fun goHome')]
                        self.assertGreaterEqual(body.count('visibility = View.GONE'),2)
                        continue
                    self.assertIn(value,{'PIN'},f'Unlocalized direct UI prose: {path.name}: {value}')
        xml=(ROOT/'app/src/main/res/layout/activity_main.xml').read_text(encoding='utf-8')
        self.assertNotIn('android:text="12.05."',xml)
        self.assertNotIn('android:text="2026 20:57"',xml)
if __name__=='__main__':unittest.main()
