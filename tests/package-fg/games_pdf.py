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
  for key in ['gameReport.title','gameReport.started','gameReport.updated','gameReport.pauses','games.memory.title','games.bubbles.title','games.butterfly.title','gameReport.targetHits','gameReport.nonTargetChoices','games.puzzle.title','gameReport.puzzlePlaced','gameReport.puzzleOther','games.sorting.title','gameReport.sortedCards','gameReport.otherBaskets','games.garden.title','gameReport.gardenSteps','gameReport.gardenOther','games.coffee.title','gameReport.planSelections','gameReport.planRevisions','games.memories.title','gameReport.photoResponses','gameReport.photoSkipped','usage.activity.game']:
   assert packs[code][key] in text,(language,key)
  assert packs[code]['gameReport.outcome.PAUSED'] in text,(language,'outcome')
  if language!='bilingual':assert packs[code]['usage.total']+': 2' in text,(language,'double counted usage')
 if language!='bilingual':assert packs['sl' if language=='uk' else 'uk']['gameReport.title'] not in text
 if language=='sl':assert packs['uk']['ui.languageName'] not in text,'Language label is not localized'
 page_lines=[[unicodedata.normalize('NFKC',line.strip()) for line in page.extract_text().splitlines()] for page in reader.pages]
 for kind in ['memory','bubbles','butterfly','puzzle','sorting','garden','coffee','memories']:
  heading=packs[codes[0]]['games.'+kind+'.title']
  metric=packs[codes[0]]['gameReport.started']
  assert any(metric in ' '.join(lines[index+1:]) and packs[codes[0]]['gameReport.pauses'] in ' '.join(lines[index+1:]) for lines in page_lines for index,line in enumerate(lines) if line.startswith(heading)),(language,kind,'detail split or orphaned')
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
 assert data[0][:2]==['#REHAB_GAME_RESULTS','7'] and len(data)==11
 rows={row['activity_id']:row for row in (dict(zip(data[1],values)) for values in data[3:])}
 assert set(rows)=={'memory','bubbles','butterfly','puzzle','sorting','garden','coffee','memories'}
 for kind,row in rows.items():
  assert row['duration_ms']=='12000' and row['outcome_id']=='PAUSED' and row['language']=='uk' and row['placed_shapes']==''
  if kind=='memory':assert row['matched_pairs']=='0' and row['target_hits']=='' and row['non_target_choices']==''
  elif kind=='puzzle':assert row['matched_pairs']=='' and row['target_hits']=='' and row['placed_photo_tiles']=='1' and row['other_tile_placements']=='1'
  elif kind=='sorting':assert row['matched_pairs']=='' and row['target_hits']=='' and row['sorted_cards']=='1' and row['other_basket_choices']=='1'
  elif kind=='garden':assert row['matched_pairs']=='' and row['target_hits']=='' and row['garden_care_steps']=='1' and row['garden_other_actions']=='1'
  elif kind=='coffee':assert row['matched_pairs']=='' and row['mismatched_pairs']=='' and row['target_hits']=='' and row['plan_selections']=='2' and row['plan_revisions']=='1'
  elif kind=='memories':assert row['matched_pairs']=='' and row['mismatched_pairs']=='' and row['target_hits']=='' and row['photo_responses']=='1' and row['photo_skipped']=='1'
  else:assert row['matched_pairs']=='' and row['mismatched_pairs']=='' and row['target_hits']=='1' and row['non_target_choices']=='1'
  if kind!='memories':assert row['photo_responses']=='' and row['photo_skipped']==''
  if kind!='coffee':assert row['plan_selections']=='' and row['plan_revisions']==''
  if kind!='garden':assert row['garden_care_steps']=='' and row['garden_other_actions']==''
  if kind!='sorting':assert row['sorted_cards']=='' and row['other_basket_choices']==''
  if kind!='puzzle':assert row['placed_photo_tiles']=='' and row['other_tile_placements']==''
 assert 'PRIVATE_GAME_SOURCE' not in str(data)
 print(f'VERIFIED {language}: {len(reader.pages)} A4 game pages, independent document language, 12s activity vs 2s measured use, private-field exclusion and stable CSV')

reader=PdfReader(directory/'fg-pagination.pdf')
pages=[' '.join(page.extract_text().split()) for page in reader.pages];text=' '.join(pages)
# pypdf 6.1.1 inserts spaces BETWEEN glyphs in the bold synthetic markers
# ("G R O U P _ S T A R T"). Keep the per-page assertion; normalize only the
# marker search, never concatenate pages to prove that a group stayed together.
markers=[''.join(page.split()) for page in pages]
for prefix,count in [('FILLER',30),('FIELD',12),('LONG',80)]:
 for index in range(count):assert text.count(f'{prefix}{index:02d}')==1,(prefix,index,'lost or duplicated')
assert any('GROUP_START' in p and all(f'FIELD{i:02d}' in p for i in range(12)) for p in markers),'Bounded group split'
assert any('SECTION_START' in p and 'GROUP_START' in p and 'FIELD11' in p for p in markers),'Section heading separated from bounded record'
assert any('OVERSIZE_START' in p and 'LONG00' in p for p in markers),'Orphan heading'
assert 'FINAL_ЇҐČŠŽ' in text and 2<len(pages)<10,'Oversize group lost or pagination unbounded'
print(f'VERIFIED {len(pages)} pagination pages: bounded group, oversized group, heading, Unicode, no dropped or repeated lines')
