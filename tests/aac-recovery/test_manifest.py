"""Pinned historical manifest plus current signed-package sources; no patient files."""
import hashlib
import json
from pathlib import Path
import re

root = Path(__file__).resolve().parents[2]
manifest = json.loads((root / "app/src/main/assets/NovaRehab/data/aac_verified_recovery.json").read_text())
review = json.loads((root / "NovaRehab/data/aac_full_icon_review_manifest.json").read_text(encoding="utf-8"))
review = {row["id"]: row for row in review["entries"]}
assert manifest["schemaVersion"] == 1 and manifest["sourceCommit"] == "72ade87ebab8214ed4ba0d4f9b792744a1e4d56d"
assert len(manifest["entries"]) == 258
for item_id, entry in manifest["entries"].items():
    assert entry["reviewedPath"] == review[item_id]["imagePath"]
    for path in [entry["legacyPath"], entry["reviewedPath"]]:
        assert re.fullmatch(r"system/[A-Za-z0-9_-]+\.(png|jpg|webp)", path), path
    target = root / "app/src/main/assets/NovaRehab/icons" / entry["reviewedPath"]
    assert hashlib.sha256(target.read_bytes()).hexdigest() == entry["reviewedSha256"] == review[item_id]["sha256"]
    assert entry["legacySha256"] in entry["compatibleLegacySha256"]
    assert all(re.fullmatch(r"[0-9a-f]{64}", h) for h in entry["compatibleLegacySha256"])
    legacy = root / "app/src/main/assets/NovaRehab/icons" / entry["legacyPath"]
    if legacy.is_file(): assert hashlib.sha256(legacy.read_bytes()).hexdigest() in entry["compatibleLegacySha256"]
assert manifest["entries"]["eye"]["reviewedSha256"] != manifest["entries"]["ear"]["reviewedSha256"]
print("PASS: 258 verified historical-to-reviewed mappings and distinct eye/ear artwork")
