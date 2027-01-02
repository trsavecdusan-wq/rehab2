"""Only static, packaged language data. No profiles, network or speech generation."""
from pathlib import Path
import collections, json, os, re

assets = Path('app/src/main/assets')
sl, uk = [json.loads((assets / 'localization' / (lang + '.json')).read_text()) for lang in ('sl','uk')]
grid = json.loads((assets / 'lana-grid-v4.json').read_text())
assert len(set(grid['home'])) == len(grid['home']) == 25
groups = [n for n in grid['nodes'] if n['children'] and n['id'] not in ('no','dont_understand')]
checks = {'content.guide.chooseDrink':'Kaj želiš piti?', 'content.guide.chooseFood':'Kaj bi jedla?',
          'content.guide.goWhere':'Kam želiš iti?', 'content.guide.painPart':'Kje te boli?',
          'content.starter.need.question':'Kaj potrebuješ?', 'help.urgent.urgent_help.speech':'Potrebujem pomoč.'}
for key, text in checks.items():
    assert sl[key] == text and re.search('[А-Яа-яІіЇїЄє]', uk[key]), key
assert uk['help.urgent.urgent_help.speech']=='Мені потрібна допомога.'
assert sl.keys()==uk.keys()
counts = collections.Counter()
def slots(text):
    return sorted(re.findall(r'\{[^{}]+\}',text))

with Path('build/speech-review.tsv').open('w') as f:
    f.write('key\ttype\tSL_UK_arguments\tlistening\n')
    for key in sorted(sl):
        if not (key.startswith(('content.','help.urgent.'))): continue
        kind = 'template' if slots(sl[key]) else 'static'
        assert slots(sl[key])==slots(uk[key]) and sl[key].strip() and uk[key].strip(),key
        counts[kind]+=1
        f.write(f'{key}\t{kind}\tPASS\tNOT RUN\n')
with open(os.environ['GITHUB_STEP_SUMMARY'],'a') as report:
    print('### SL / UK · #15',file=report)
    print('25 V4 home entries,',len(groups),'non-terminal V4 definitions,',counts['static'],'static keys,',
          counts['template'],'templates. Structural parity only. Acoustic and private content checks NOT RUN.',file=report)
    print('V4 group IDs',', '.join(n['id'] for n in groups),file=report)
