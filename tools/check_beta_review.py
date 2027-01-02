from pathlib import Path
import csv
import json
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

extensions = list(rows((root / 'docs/EXTENSION_REGISTER.md').read_text(encoding="utf-8")))
expected = set(states) | {r[0] for r in extensions}
with (root / "docs/BETA_1_PHYSICAL_88.csv").open(encoding="utf-8", newline="") as stream:
    header, *checks = csv.reader(stream, strict=True)
if (len(expected)!=88 or len(checks)!=88 or len(header)!=12
    or header[4:8]!=["SM-X306B","VOG-L29","SM-T575","Xiaomi 11T Pro"]
    or any(len(row)!=12 or row[0]!=str(i) or not all(row[1:4]) or
           row[4:]!=["NEPREVERJENO"]*5+["","","ČAKA"] for i,row in enumerate(checks,1))
    or {row[1] for row in checks}!=expected or checks[-1][1]!="S0.8"):
    raise SystemExit("Incorrect or preapproved four-device acceptance template")
print("88 distinct acceptance checks, four devices, no preapproved results")

previous = json.loads((root / 'docs/BETA_1_RESERVATION_1100.json').read_text(encoding='utf-8'))
if previous['target'] != ['com.rehab2','1.2.1100',11288] or previous['recoveryCode'] != 11289:
    raise SystemExit('Preserve the 1100 signing and recovery reservation')
slot = json.loads((root / 'docs/BETA_1_RESERVATION_1102.json').read_text(encoding='utf-8'))
gradle = (root / "app/build.gradle").read_text(encoding="utf-8")
pkg, label, code = slot["target"]
if (pkg != "com.rehab2" or code != 11290 or slot["recoveryCode"] != code+1 or
    slot["protectedPairs"] != [[11282,11283],[11284,11285],[11286,11287],[11288,11289]] or
    label != "1.2.1102" or not all(slot[k] is False for k in (
        "externalReservationVerified","approvedForSigning","approvedForInstall","approvedForPublication"))):
    raise SystemExit("Previous version reservation changed")

# Next consecutive pair. Historical records remain immutable.
previous_pair = (11292, 11293)
if previous_pair != (slot["recoveryCode"] + 1, slot["recoveryCode"] + 2):
    raise SystemExit("Previous 1104 reservation changed")
prior=json.loads((root / "docs/BETA_1_RESERVATION_1106.json").read_text(encoding="utf-8"))
previous_pair=(prior["target"][2],prior["recovery"][2])
if previous_pair != (11294,11295): raise SystemExit("Previous 1106 reservation changed")
previous_pair=(11296,11297)
if previous_pair[0]!=prior["recovery"][2]+1 or previous_pair[1]!=previous_pair[0]+1:
    raise SystemExit("Previous 1108 reservation changed")
pair1110 = (11298,11299)
if pair1110 != (previous_pair[1]+1,previous_pair[1]+2):
    raise SystemExit("Previous 1110 reservation changed")
previous_pair = (11300,11301)
if previous_pair != (pair1110[1]+1,pair1110[1]+2):
    raise SystemExit("Previous 1112 reservation changed")
label, code, companion = "1.2.1114", 11302, 11303
if (code != previous_pair[1] + 1 or code % 2 or companion != code + 1 or
    not re.search(r'^\s*versionCode\s+'+str(code)+r'\s*$',gradle,re.M) or
    not re.search(r'^\s*versionName\s+"'+re.escape(label)+r'"\s*$',gradle,re.M)):
    raise SystemExit("Check regular and recovery reservations before next candidate")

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
