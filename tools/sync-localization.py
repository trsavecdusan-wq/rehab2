"""One authoritative catalog; deterministic backend copy for its existing Docker build context."""
import argparse,json,sys
from pathlib import Path
root=Path(__file__).resolve().parents[1]
source=root/'app/src/main/assets/localization';target=root/'backend/localization'
parser=argparse.ArgumentParser();parser.add_argument('--check',action='store_true');args=parser.parse_args()
manifest=json.loads((source/'manifest.json').read_text(encoding='utf-8'));names=['manifest.json']+[lang+'.json' for lang in manifest['languages']]
stale=[]
for name in names:
    original=(source/name).read_bytes();destination=target/name
    if args.check:
        if not destination.exists() or destination.read_bytes()!=original:stale.append(name)
    else:
        target.mkdir(parents=True,exist_ok=True);destination.write_bytes(original)
extras=[p.name for p in target.glob('*.json') if p.name not in names]
if stale or extras:
    print('Localization copy differs:',stale+extras);sys.exit(1)
print('VERIFIED shared catalogs' if args.check else 'Updated shared catalogs')
