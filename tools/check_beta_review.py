from pathlib import Path
import re
from collections import Counter

root = Path(__file__).resolve().parents[1]
def rows(doc):
    for line in doc.splitlines():
        if line.startswith('| ') and not line.startswith('| ID '):
            yield [v.strip() for v in line.strip('|').split('|')]

register = list(rows((root / 'docs/FEATURE_REGISTER.md').read_text(encoding='utf-8')))
doc = (root / 'DEVELOPMENT_STATUS.md').read_text(encoding='utf-8')
matrix = list(rows(doc.split('<a id="beta55"></a>', 1)[1].split('<!-- end-beta55 -->', 1)[0]))
states = {r[0]:r[3] for r in register}
if len(states)!=55 or Counter(row[0] for row in matrix)!=Counter(states.keys()):
    raise SystemExit('Missing or duplicate review')
for key, status, sources, evidence, remaining, external in matrix:
    paths = re.findall(r'\]\(([^)]+)\)', sources)
    if status != states[key] or not paths or not all((root / p).is_file() for p in paths):
        raise SystemExit('Invalid source or stale implementation status ' + key)
    if not all([evidence,remaining,external]):
        raise SystemExit('Incomplete review ' + key)
if not (root / "docs/BETA_1_PHYSICAL_CHECKLIST.md").is_file():
    raise SystemExit('Missing acceptance checklist')
print('BETA 1 review matches all 55 IDs and source files')
