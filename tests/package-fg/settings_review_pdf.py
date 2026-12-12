"""Real Android PDF text checks; review all rendered pages separately."""
import json,sys,unicodedata
from pathlib import Path
from pypdf import PdfReader
from pdf_fonts import assert_self_contained_fonts
root=Path(__file__).resolve().parents[2];directory=Path(sys.argv[1])
packs={lang:json.loads((root/f'app/src/main/assets/localization/{lang}.json').read_text(encoding='utf-8')) for lang in ['sl','uk']}
for language in ['sl','uk','bilingual']:
 reader=PdfReader(directory/f'fg-review-{language}.pdf')
 assert_self_contained_fonts(reader)
 # Android embeds the normal printed "fi" as the U+FB01 ligature. Normalize
 # extraction, not the document or any original user text.
 text=unicodedata.normalize('NFKC',' '.join(('\n'.join(p.extract_text() for p in reader.pages)).split()))
 for lang in (['sl','uk'] if language=='bilingual' else [language]):
  for key in ['ui.reviewSummary','ui.reviewReviewed','ui.reviewChanged','ui.reviewSkipped','ui.reviewRemaining','setting.learning.enabled.title','setting.mirror.mirrorPhoto.title']:assert packs[lang][key] in text,(language,key)
 assert 'PRIVATE_' not in text and '\ufffd' not in text
 if language!='bilingual':
  assert packs['uk' if language=='sl' else 'sl']['ui.reviewSummary'] not in text
  for key,count in [('ui.reviewReviewed',0),('ui.reviewChanged',1),('ui.reviewSkipped',2),('ui.reviewRemaining',44)]:assert packs[language][key]+': '+str(count) in text,(language,key)
 assert all(int(p.mediabox.width)==595 and int(p.mediabox.height)==842 for p in reader.pages)
 print(f'VERIFIED {language}: {len(reader.pages)} review pages, partial outcomes, actual committed change, private content excluded')

for language in ['sl','uk','bilingual','original']:
 reader=PdfReader(directory/f'fg-history-{language}.pdf')
 assert_self_contained_fonts(reader)
 text=unicodedata.normalize('NFKC',' '.join(('\n'.join(p.extract_text() for p in reader.pages)).split()))
 expected=['sl','uk'] if language=='bilingual' else ['sl' if language=='sl' else 'uk']
 for lang in expected:
  for key in ['ui.reportTransactionTitle','ui.unverifiedActor','ui.source.manual','setting.learning.rounds.title','setting.games.gamesEnabled.title','ui.before','ui.after']:assert packs[lang][key] in text,(language,key)
 order=['uk','sl'] if language=='bilingual' else expected
 label=lambda key:' / '.join(packs[lang][key] for lang in order)
 assert label('ui.reportRevision')+': 0 → 2' in text,(language,'Historical revision replaced with current revision')
 # Compare the complete bilingual labels/values, not a monolingual prefix.
 # The source event still describes 3 -> 5 even though rounds were restored to 3.
 assert label('ui.before')+': '+' / '.join(['3']*len(order)) in text
 assert label('ui.after')+': '+' / '.join(['5']*len(order)) in text
 assert ('PRIVATE_HISTORY_NOTE ČŠŽ Її Ґґ' in text)==(language=='original'),(language,'Reason lost or exported without opt-in')
 assert '\ufffd' not in text and 'PRIVATE_REVIEW_NOTE' not in text
 if len(expected)==1:assert packs['uk' if expected[0]=='sl' else 'sl']['ui.reportTransactionTitle'] not in text
 assert all(int(p.mediabox.width)==595 and int(p.mediabox.height)==842 for p in reader.pages)
 print(f'VERIFIED history {language}: exact historical event, no fabricated actor, original reason opt-in, Unicode and document language')

for language in ['sl','uk','bilingual','empty']:
 reader=PdfReader(directory/f'fg-period-{language}.pdf')
 assert_self_contained_fonts(reader)
 text=unicodedata.normalize('NFKC',' '.join(('\n'.join(p.extract_text() for p in reader.pages)).split()))
 order=['uk','sl'] if language=='bilingual' else ['sl' if language=='sl' else 'uk']
 label=lambda key:' / '.join(packs[lang][key] for lang in order)
 for lang in order:
  for key in ['ui.reportChangesTitle','ui.historyPeriodScope','ui.from','ui.to']:assert packs[lang][key] in text,(language,key)
 assert label('ui.recordedGroups')+': '+('0' if language=='empty' else '2') in text
 if language=='empty':
  assert packs['uk']['ui.historyNoExportableChanges'] in text
  assert packs['uk']['setting.learning.rounds.title'] not in text
 else:
  for lang in order:
   assert packs[lang]['ui.historyReturned'] in text,(language,'Return-to-original history disappeared')
   assert packs[lang]['setting.learning.rounds.title'] in text
  assert label('ui.recordedChanges')+': 2' in text
  for key in ['ui.before','ui.after']:assert label(key)+': '+' / '.join(['3']*len(order)) in text
 assert 'PRIVATE_' not in text and '\ufffd' not in text
 if len(order)==1:assert packs['uk' if order[0]=='sl' else 'sl']['ui.reportChangesTitle'] not in text
 assert all(int(p.mediabox.width)==595 and int(p.mediabox.height)==842 for p in reader.pages)
 print(f'VERIFIED period {language}: explicit window, retained restoration, counts, no original reasons, Unicode and document language')
