"""Synthetic Android game exports. Text/Unicode checks do not replace visual inspection."""
import csv,io,json,sys,unicodedata
from pathlib import Path
from pypdf import PdfReader
root=Path(__file__).resolve().parents[2];directory=Path(sys.argv[1])
packs={code:json.loads((root/f'app/src/main/assets/localization/{code}.json').read_text(encoding='utf-8')) for code in ['sl','uk']}
for language in ['sl','uk','bilingual']:
 reader=PdfReader(directory/f'fg-games-{language}.pdf')
 text=unicodedata.normalize('NFKC',' '.join(('\n'.join(page.extract_text() for page in reader.pages)).split()))
 codes=['sl','uk'] if language=='bilingual' else [language]
 for code in codes:
  for key in ['gameReport.title','gameReport.started','gameReport.updated','gameReport.pauses','games.memory.title','usage.activity.game']:
   assert packs[code][key] in text,(language,key)
  assert packs[code]['gameReport.outcome.PAUSED'] in text,(language,'outcome')
  if language!='bilingual':assert packs[code]['usage.total']+': 2' in text,(language,'double counted usage')
 if language!='bilingual':assert packs['sl' if language=='uk' else 'uk']['gameReport.title'] not in text
 assert '\ufffd' not in text and 'PRIVATE_GAME_SOURCE' not in text
 assert all(int(p.mediabox.width)==595 and int(p.mediabox.height)==842 for p in reader.pages)
 embedded=False
 for page in reader.pages:
  for ref in page['/Resources']['/Font'].values():
   font=ref.get_object()
   for child in font.get('/DescendantFonts',[font]):
    descriptor=child.get_object().get('/FontDescriptor')
    if descriptor and any(k in descriptor.get_object() for k in ['/FontFile','/FontFile2','/FontFile3']):embedded=True
 assert embedded,(language,'missing embedded font')
 data=list(csv.reader(io.StringIO((directory/f'fg-games-{language}.csv').read_text(encoding='utf-8-sig')),delimiter=';'))
 assert data[0][0]=='#REHAB_GAME_RESULTS';row=dict(zip(data[1],data[3]));assert len(data)==4
 assert row['duration_ms']=='12000' and row['outcome_id']=='PAUSED' and row['language']=='uk'
 assert row['activity_id']=='memory' and row['matched_pairs']=='0' and row['placed_shapes']==''
 assert 'PRIVATE_GAME_SOURCE' not in str(data)
 print(f'VERIFIED {language}: {len(reader.pages)} A4 game pages, independent document language, 12s activity vs 2s measured use, private-field exclusion and stable CSV')
