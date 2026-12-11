"""Synthetic Android metadata exports; original handwriting must not be included."""
import csv,io,json,sys,unicodedata
from pathlib import Path
from pypdf import PdfReader
root=Path(__file__).resolve().parents[2];directory=Path(sys.argv[1])
packs={code:json.loads((root/f'app/src/main/assets/localization/{code}.json').read_text(encoding='utf-8')) for code in ['sl','uk']}
for language in ['sl','uk','bilingual']:
 reader=PdfReader(directory/f'fg-drawing-{language}.pdf')
 text=unicodedata.normalize('NFKC',' '.join(('\n'.join(page.extract_text() for page in reader.pages)).split()))
 for code in (['sl','uk'] if language=='bilingual' else [language]):
  for key in ['drawingReport.title','drawingReport.strokes','drawingReport.undo','drawing.mode.copy','drawing.motif.letter','drawing.meaning']:
   assert packs[code][key] in text,(language,key)
 assert '\ufffd' not in text and 'PRIVATE_DRAWING_SOURCE' not in text
 assert all(int(page.mediabox.width)==595 and int(page.mediabox.height)==842 for page in reader.pages)
 embedded=False
 for page in reader.pages:
  for ref in page['/Resources']['/Font'].values():
   font=ref.get_object()
   for child in font.get('/DescendantFonts',[font]):
    descriptor=child.get_object().get('/FontDescriptor')
    if descriptor and any(key in descriptor.get_object() for key in ['/FontFile','/FontFile2','/FontFile3']):embedded=True
 assert embedded,language
 rows=list(csv.reader(io.StringIO((directory/f'fg-drawing-{language}.csv').read_text(encoding='utf-8-sig')),delimiter=';'))
 assert rows[0][0]=='#REHAB_DRAWING_RESULTS' and len(rows)==4
 result=dict(zip(rows[1],rows[3]));assert result['mode_id']=='copy' and result['motif_id']=='letter' and result['duration_ms']=='12000'
 assert result['strokes']=='1' and result['undo']=='1' and result['redo']=='0' and result['outcome_id']=='PAUSED'
 assert not {'character','points','drawing','notes','token'}&set(rows[1])
 print(f'VERIFIED {language}: {len(reader.pages)} A4 drawing metadata pages, Unicode, independent language and stable private-stroke-free CSV')
