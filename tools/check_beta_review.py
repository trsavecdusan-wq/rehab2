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
if len(states)!=60 or Counter(row[0] for row in matrix)!=Counter(states.keys()):
    raise SystemExit('Missing or duplicate review')
for key, status, sources, evidence, remaining, external in matrix:
    paths = re.findall(r'\]\(([^)]+)\)', sources)
    if status != states[key] or not paths or not all((root / p).is_file() for p in paths):
        raise SystemExit('Invalid source or stale implementation status ' + key)
    if not all([evidence,remaining,external]):
        raise SystemExit('Incomplete review ' + key)
if not (root / "docs/BETA_1_PHYSICAL_CHECKLIST.md").is_file():
    raise SystemExit('Missing acceptance checklist')
print('BETA 1 review matches all 60 IDs and source files')

# A branch cloned at the exact same SHA must not inherit signing permissions.
workflow = (root / '.github/workflows/android.yml').read_text(encoding='utf-8')
for job in re.split(r'^  (?=[a-zA-Z0-9_-]+:\s*$)', workflow.split('\njobs:\n',1)[1], flags=re.M):
    if 'secrets.' not in job:
        continue
    condition = re.search(r'^    if: (.+)$',job,re.M)
    if not condition or not (condition[1].startswith("github.ref == 'refs/heads/main' && ") and '||' not in condition[1] or
            condition[1]=="startsWith(github.ref, 'refs/tags/v')"):
        raise SystemExit('Signing credential in untrusted job '+job.splitlines()[0])
print('No signing job for development branches')
