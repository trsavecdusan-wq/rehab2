"""Real Android PDF text checks; review all rendered pages separately."""
import json,sys,unicodedata
from pathlib import Path
from pypdf import PdfReader
root=Path(__file__).resolve().parents[2];directory=Path(sys.argv[1])
packs={lang:json.loads((root/f'app/src/main/assets/localization/{lang}.json').read_text(encoding='utf-8')) for lang in ['sl','uk']}
for language in ['sl','uk','bilingual']:
 reader=PdfReader(directory/f'fg-review-{language}.pdf')
 # Android embeds the normal printed "fi" as the U+FB01 ligature. Normalize
 # extraction, not the document or any original user text.
 text=unicodedata.normalize('NFKC',' '.join(('\n'.join(p.extract_text() for p in reader.pages)).split()))
 for lang in (['sl','uk'] if language=='bilingual' else [language]):
  for key in ['ui.reviewSummary','ui.reviewReviewed','ui.reviewChanged','ui.reviewSkipped','ui.reviewRemaining','setting.learning.enabled.title','setting.mirror.mirrorPhoto.title']:assert packs[lang][key] in text,(language,key)
 assert 'PRIVATE_' not in text and '\ufffd' not in text
 if language!='bilingual':
  assert packs['uk' if language=='sl' else 'sl']['ui.reviewSummary'] not in text
  for key,count in [('ui.reviewReviewed',0),('ui.reviewChanged',1),('ui.reviewSkipped',2),('ui.reviewRemaining',39)]:assert packs[language][key]+': '+str(count) in text,(language,key)
 assert all(int(p.mediabox.width)==595 and int(p.mediabox.height)==842 for p in reader.pages)
 print(f'VERIFIED {language}: {len(reader.pages)} review pages, partial outcomes, actual committed change, private content excluded')
