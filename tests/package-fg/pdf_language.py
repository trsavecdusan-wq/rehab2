"""Validate text and embedded Unicode fonts in PDFs exported by the installed APK.

Run after localization_ui.py; requires pypdf. Visual page inspection remains separate.
Only synthetic test artifacts are read.
"""
import json,sys,unicodedata
from pathlib import Path
from pypdf import PdfReader

root=Path(__file__).resolve().parents[2]
directory=Path(sys.argv[1])
packs={lang:json.loads((root/f'app/src/main/assets/localization/{lang}.json').read_text(encoding='utf-8')) for lang in ['sl','uk']}
def compact(value):
    # pypdf 6.1.1 inserts spaces into some embedded bold text. Keep page boundaries.
    return ''.join(unicodedata.normalize('NFKC',value).split())

for language in ['sl','uk','bilingual']:
    reader=PdfReader(directory/f'fg-settings-{language}.pdf')
    text=' '.join(('\n'.join(page.extract_text() for page in reader.pages)).split())
    assert '\ufffd' not in text
    assert all(int(page.mediabox.width)==595 and int(page.mediabox.height)==842 for page in reader.pages)
    expected=['sl','uk'] if language=='bilingual' else [language]
    for lang in expected:
        for key in ['ui.reportCurrentTitle','setting.learning.enabled.title','setting.learning.enabled.help','ui.reportPage']:
            assert packs[lang][key] in text,(language,key)
    if language!='bilingual':
        other='uk' if language=='sl' else 'sl'
        for key in ['ui.reportCurrentTitle','setting.learning.enabled.title','setting.learning.enabled.help']:
            assert packs[other][key] not in text,(language,'mixed label',key)
        assert 'ČŠŽ čšž; Її Єє Ґґ — ORIGINAL {do_not_translate}' in text,(language,'original note changed')
    else:assert 'Izvirnik / Оригінал: ČŠŽ Її Ґґ' in text
    embedded=False
    for page in reader.pages:
        for ref in page['/Resources']['/Font'].values():
            font=ref.get_object()
            descendants=font.get('/DescendantFonts',[font])
            for descendant in descendants:
                descriptor=descendant.get_object().get('/FontDescriptor')
                if descriptor and any(k in descriptor.get_object() for k in ['/FontFile','/FontFile2','/FontFile3']):embedded=True
    assert embedded,(language,'font not embedded')
    pages=[compact(page.extract_text()) for page in reader.pages]
    for lang in expected:
        titles=[compact(v) for k,v in packs[lang].items() if k.startswith('setting.') and k.endswith('.title')]
        for title in titles:
            matches=[p[p.index(title)+len(title):] for p in pages if title in p]
            if not matches:continue
            assert len(matches)==1,(language,title,'duplicate setting')
            remainder=matches[0]
            end=min([remainder.index(t) for t in titles if t in remainder]+[len(remainder)])
            section=remainder[:end]
            assert compact(packs[lang]['ui.current']) in section,(language,title,'current value separated from setting')
            assert compact(packs[lang]['ui.default']) in section,(language,title,'default separated from setting')
    print(f'VERIFIED {language}: {len(reader.pages)} A4 pages, document language, original Unicode and embedded fonts')

for language in ['sl','uk']:
    for included in [True,False]:
        file=directory/f"fg-patient-{'age' if included else 'no-age'}-{language}.pdf"
        reader=PdfReader(file)
        text=' '.join(('\n'.join(page.extract_text() for page in reader.pages)).split())
        assert packs[language]['patient.referenceDate'] in text,(language,'missing historical reference')
        assert '2019' in text and '1990' not in text,(language,'reference wrong or birth date disclosed')
        assert (packs[language]['patient.ageAtReference'] in text)==included
        if included:assert ('28 let' if language=='sl' else '28 років') in text,(language,'age is not historical')
        other='uk' if language=='sl' else 'sl'
        assert packs[other]['patient.referenceDate'] not in text,(language,'mixed document language')
        assert '\ufffd' not in text
        print(f'VERIFIED {file.name}: explicit historical reference, optional calculated age, no birth date')

for language in ['sl','uk','bilingual','private']:
    reader=PdfReader(directory/f'fg-events-{language}.pdf')
    text=' '.join(('\n'.join(page.extract_text() for page in reader.pages)).split())
    expected=['sl','uk'] if language=='bilingual' else ['uk' if language=='private' else language]
    for code in expected:
        for key in ['patient.timeline','patient.referenceDate','patient.eventType.operation','patient.eventCsv.archived']:
            assert packs[code][key] in text,(language,key)
    if len(expected)==1:
        other='uk' if expected[0]=='sl' else 'sl'
        assert packs[other]['patient.timeline'] not in text,(language,'mixed event document')
    assert ('Original {value}' in text)==(language!='private'),(language,'private original exposure or loss')
    assert ('ČŠŽ Її Ґґ' in text)==(language!='private'),(language,'Unicode original exposure or loss')
    assert '2020' in text and '\ufffd' not in text
    assert all(int(page.mediabox.width)==595 and int(page.mediabox.height)==842 for page in reader.pages)
    print(f'VERIFIED events {language}: {len(reader.pages)} A4 pages, historical reference, archive flag and original opt-in')

for language in ['sl','uk','bilingual','private']:
    reader=PdfReader(directory/f'fg-rehabilitation-{language}.pdf')
    text=' '.join(('\n'.join(page.extract_text() for page in reader.pages)).split())
    expected=['sl','uk'] if language=='bilingual' else ['uk' if language=='private' else language]
    for code in expected:
        for key in ['rehab.courses','patient.referenceDate','rehab.active','rehab.paused','rehab.help']:
            assert packs[code][key] in text,(language,key)
    if len(expected)==1:
        code=expected[0];other='uk' if code=='sl' else 'sl'
        assert packs[other]['rehab.courses'] not in text
        for key,number in [('rehab.duration',5),('rehab.active',2),('rehab.paused',3)]:
            assert packs[code][key]+': '+str(number) in text,(language,'wrong historical duration',key)
    assert ('REHAB_ORIGINAL ČŠŽ Її Ґґ {value}' in text)==(language!='private')
    assert '\ufffd' not in text
    assert all(int(page.mediabox.width)==595 and int(page.mediabox.height)==842 for page in reader.pages)
    print(f'VERIFIED rehabilitation {language}: {len(reader.pages)} A4 pages, historical 5/2/3 days, optional original')
for language in ['sl','uk','bilingual','private']:
    reader=PdfReader(directory/f'fg-therapy-{language}.pdf')
    text=' '.join(('\n'.join(page.extract_text() for page in reader.pages)).split())
    expected=['sl','uk'] if language=='bilingual' else ['uk' if language=='private' else language]
    for code in expected:
        for key in ['therapy.courses','patient.referenceDate','therapy.type.speech','therapy.completedVisits','therapy.unknownDurations','therapy.knownActual']:
            assert packs[code][key] in text,(language,key)
    if len(expected)==1:
        other='uk' if expected[0]=='sl' else 'sl'
        assert packs[other]['therapy.courses'] not in text,(language,'mixed therapy document')
    for original in ['THERAPY_GOALS ČŠŽ Її Ґґ {value}','THERAPY_NOTES','SYNTHETIC_CLINICIAN','VISIT_ORIGINAL']:
        assert (original in text)==(language!='private'),(language,'therapy original exposure or loss')
    if language!='private':
        visit_page=next(compact(p.extract_text()) for p in reader.pages if compact('VISIT_ORIGINAL') in compact(p.extract_text()))
        assert '12:00' in visit_page and '12:01' in visit_page,(language,'visit note separated from its visit')
        for code in expected:
            assert compact(packs[code]['therapy.visitHistory']) in visit_page,(language,'visit history heading separated from first visit')
    assert '2020' in text and '2027' in text and 'UTC' in text and '\ufffd' not in text
    assert all(int(page.mediabox.width)==595 and int(page.mediabox.height)==842 for page in reader.pages)
    print(f'VERIFIED therapy {language}: {len(reader.pages)} A4 pages, historical visits, future plan, original opt-in and Unicode')

for language in ['sl','uk','bilingual','private']:
    reader=PdfReader(directory/f'fg-overview-{language}.pdf')
    text=' '.join(('\n'.join(page.extract_text() for page in reader.pages)).split())
    expected=['sl','uk'] if language=='bilingual' else ['uk' if language=='private' else language]
    for code in expected:
        for key in ['overview.title','overview.timeline','overview.comparison','overview.rehabilitationUnion','patient.referenceDate','overview.usageUnknown']:
            assert packs[code][key] in text,(language,key)
        assert compact(packs[code]['rehab.resumed']) in compact(text)
        assert compact(packs[code]['rehab.pauseEnd']) not in compact(text),(language,'form instructions leaked into timeline')
        if language!='private':
            assert packs[code]['patient.ageAtReference'] in text
            assert ('29 let' if code=='sl' else '29 років') in text and ('30 let' if code=='sl' else '30 років') in text
    if len(expected)==1:
        other='uk' if expected[0]=='sl' else 'sl'
        assert packs[other]['overview.title'] not in text
    assert ('OVERVIEW_ORIGINAL ČŠŽ Її Ґґ {value}' in text)==(language!='private')
    assert ('PRIVATE_OVERVIEW_NOTE' in text)==(language!='private')
    assert all(secret not in text for secret in ['SECRET_DO_NOT_EXPORT','OTHER_PATIENT_SECRET','1990'])
    if language=='private':assert packs['uk']['patient.ageAtReference'] not in text
    assert '2020' in text and 'UTC' in text and '\ufffd' not in text
    assert all(int(page.mediabox.width)==595 and int(page.mediabox.height)==842 for page in reader.pages)
    print(f'VERIFIED overview {language}: {len(reader.pages)} A4 pages, historical comparison, source originals, patient and secret isolation')

for language in ['sl','uk','bilingual']:
    reader=PdfReader(directory/f'fg-usage-{language}.pdf')
    # Android's embedded font may extract the rendered fi ligature as U+FB01.
    # Compare its Unicode compatibility form; do not change document/source content.
    text=unicodedata.normalize('NFKC',' '.join(('\n'.join(page.extract_text() for page in reader.pages)).split()))
    expected=['sl','uk'] if language=='bilingual' else [language]
    for code in expected:
        for key in ['usage.startedOn','usage.firstActivation','usage.total','usage.activeDays','usage.average','usage.activity.learning']:
            assert packs[code][key] in text,(language,key)
        assert packs[code]['ui.unknown'] in text,(language,'Fabricated first activation')
        if len(expected)==1:
            assert packs[code]['usage.firstActivation']+': '+packs[code]['ui.unknown'] in text,(language,'Fabricated first activation')
            assert packs[code]['usage.total']+': 60' in text and packs[code]['usage.total']+': 10' in text,(language,'Historical usage comparison changed')
    if len(expected)==1:
        other='uk' if language=='sl' else 'sl'
        assert packs[other]['usage.total'] not in text,(language,'Mixed usage labels')
    assert '\ufffd' not in text and 'KEEP_PRIVATE' not in text and 'legacy_private_extension' not in text
    assert all(int(page.mediabox.width)==595 and int(page.mediabox.height)==842 for page in reader.pages)
    import csv,io
    rows=list(csv.reader(io.StringIO((directory/f'fg-usage-{language}.csv').read_text(encoding='utf-8-sig')),delimiter=';'))
    assert rows[0][0]=='#REHAB_PATIENT_USAGE'
    columns=rows[1];values=[dict(zip(columns,row)) for row in rows[3:]]
    assert next(row for row in values if row['row_kind']=='summary')['duration_ms']=='60000'
    assert sum(int(row['duration_ms']) for row in values if row['row_kind']=='day')==60000
    assert next(row for row in values if row['row_kind']=='activity')['activity']=='learning'
    print(f'VERIFIED usage {language}: {len(reader.pages)} A4 pages, 60s/10s historical comparison, unknown activation, private-field exclusion and language-independent CSV values')
