"""Offline compatibility test. Needs no keystore, APK, device, GitHub token, or live backend."""
from pathlib import Path
import tempfile
import sys
import hashlib
import json
import subprocess

root = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(root / "tools"))
import prepare_f1_1110 as f1

digest = hashlib.sha256(b"fake regular payload").hexdigest()
raw = f1.index(digest)
check = """
import {readFileSync} from 'node:fs';
import {createHash} from 'node:crypto';
import {strict as assert} from 'node:assert';
const hash=v=>createHash('sha256').update(v).digest('hex');
const raw=readFileSync(0,'utf8');
const repo='trsavecdusan-wq/novarehab-trial',tag='beta-11298-from-11296';
const expected=JSON.stringify([{tag_name:'v1.2.1110',draft:false,prerelease:false,
body:['VERSION_NAME=1.2.1110','VERSION_CODE=11298','ORIGIN_CODE=11296'].join(String.fromCharCode(10)),
assets:[{name:'rehab-release.apk',browser_download_url:'https://github.com/'+repo+'/releases/download/'+tag+'/rehab-release.apk',digest:'sha256:'+hash('fake regular payload')}]}]);
assert.equal(raw,expected);
"""
subprocess.run(["node", "--input-type=module", "-e", check], input=raw, check=True)
assert len(json.loads(raw)) == 1
with tempfile.TemporaryDirectory() as d:
    folder=Path(d)
    for name in ("origin.apk","reviewed.apk","reviewed-recovery.apk","rehab-release.apk","recovery-only.apk"):
        (folder/name).write_bytes(b"synthetic")
    try:
        f1.prepare(folder, folder, digest, digest)
    except ValueError as exc:
        assert str(exc) == "source"
    else:
        raise AssertionError("foreign source accepted")
    assert not list(folder.glob("*.json"))
print("PASS F1 exact index and foreign-source rejection")
