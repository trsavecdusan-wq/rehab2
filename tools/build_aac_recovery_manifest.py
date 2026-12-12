"""Derive reviewed replacements from the immutable 812 system catalogue, never patient data."""
import hashlib
import json
from pathlib import Path
import re
import subprocess
from functools import lru_cache

ROOT = Path(__file__).resolve().parents[1]
BASE = "72ade87ebab8214ed4ba0d4f9b792744a1e4d56d"
SOURCE = "app/src/main/java/com/rehab2/aac/AacStarterContentV1.kt"
BOOTSTRAP = "app/src/main/java/com/rehab2/aac/AacContentBootstrap.kt"
ASSETS = "app/src/main/assets/NovaRehab/icons/"
# Public system packs whose byte-identical originals are still present on older profiles.
PREVIOUS_PACKS = ("70e5a99022e7310951d11b5eb7593ef815a9c892",  # 756 professional pack
                  "baf78d84afc0a840d9d3f311079b90fe3780029e")  # 772 food pack


def historical(path):
    return subprocess.check_output(["git", "show", f"{BASE}:{path}"], cwd=ROOT)


@lru_cache(maxsize=None)
def previous_versions(path):
    versions = {}
    for commit in PREVIOUS_PACKS:
        result = subprocess.run(["git", "show", f"{commit}:{ASSETS}{path}"], cwd=ROOT, capture_output=True)
        if result.returncode == 0:
            versions[commit] = hashlib.sha256(result.stdout).hexdigest()
    return versions


def generate():
    source = historical(SOURCE).decode("utf-8-sig")
    def mapping(name, text=source):
        body = re.search(r"private val " + name + r" = mapOf\((.*?)\n    \)", text, re.S)
        assert body, name
        return dict(re.findall(r'"([^"]+)" to "([^"]+)"', body[1]))
    by_id = mapping("SYSTEM_ICON_BY_STARTER_ID")
    by_group = mapping("SYSTEM_ICON_BY_MEANING_GROUP")
    by_type = mapping("SYSTEM_ICON_BY_MEANING_TYPE")
    bootstrap_source = historical(BOOTSTRAP)
    by_bootstrap = mapping("PROFESSIONAL_SYSTEM_ICON_BY_STARTER_ID", bootstrap_source.decode("utf-8-sig"))
    safe = re.search(r"private val SAFE_SYSTEM_ICON_PATHS = setOf\((.*?)\n    \)", source, re.S)
    assert safe
    safe_paths = set(re.findall(r'"([^"]+)"', safe[1]))
    review = json.loads((ROOT / "NovaRehab/data/aac_full_icon_review_manifest.json").read_text(encoding="utf-8"))
    reviewed = {row["id"]: row for row in review["entries"]}
    entries = {}
    hashes = {}
    parsed_ids = set()
    for line in source.splitlines():
        match = re.search(r'starter\("([^"]+)", "(?:\\.|[^"\\])*", (?:"(?:\\.|[^"\\])*"|PatientProfileSettings.EMPTY_FIELD_SENTENCE), "[^"]+", "([^"]+)", "([^"]+)"', line)
        if not match:
            continue
        item_id, meaning_type, group = match.groups()
        parsed_ids.add(item_id)
        if item_id not in reviewed:
            continue
        explicit = re.search(r'imagePath = "([^"]+)"', line)
        legacy = explicit[1] if explicit and "iconSource = IconSource.SYSTEM" in line and explicit[1] in safe_paths else (
            by_id.get(item_id) or by_group.get(group.lower()) or by_type.get(meaning_type.upper()) or "system/other.png")
        row = reviewed[item_id]
        target = row["imagePath"]
        legacy_paths = {legacy, by_bootstrap.get(item_id, legacy)}
        # Older catalogues predate the paths recognized by the gender resolver too.
        if legacy_paths == {target}:
            continue
        assert legacy.startswith("system/") and target.startswith("system/")
        if legacy not in hashes:
            hashes[legacy] = hashlib.sha256(historical(ASSETS + legacy)).hexdigest()
        compatible = {hashes[legacy]}
        compatible.update(previous_versions(legacy).values())
        shipped = ROOT / ASSETS / legacy
        if shipped.is_file():
            compatible.add(hashlib.sha256(shipped.read_bytes()).hexdigest())
        assert hashlib.sha256((ROOT / ASSETS / target).read_bytes()).hexdigest() == row["sha256"]
        entries[item_id] = {"legacyPath": legacy, "legacySha256": hashes[legacy], "compatibleLegacySha256": sorted(compatible),
                            "reviewedPath": target, "reviewedSha256": row["sha256"]}
        legacy_sources = {}
        for path in sorted(legacy_paths):
            if path not in hashes:
                hashes[path] = hashlib.sha256(historical(ASSETS + path)).hexdigest()
            allowed = {hashes[path]}
            versions = previous_versions(path)
            allowed.update(versions.values())
            current = ROOT / ASSETS / path
            if current.is_file(): allowed.add(hashlib.sha256(current.read_bytes()).hexdigest())
            legacy_sources[path] = {"sha256": hashes[path], "compatibleSha256": sorted(allowed), "previousVersions": versions}
        entries[item_id]["legacySources"] = legacy_sources
        if "genderVariants" in row:
            variants = row["genderVariants"]
            assert set(variants) == {"female", "male"}
            for variant in variants.values():
                assert hashlib.sha256((ROOT / ASSETS / variant["imagePath"]).read_bytes()).hexdigest() == variant["sha256"]
            entries[item_id]["genderVariants"] = variants
    assert parsed_ids == set(reviewed), (len(parsed_ids), len(reviewed))
    assert entries["eye"]["legacyPath"] == entries["ear"]["legacyPath"] == "system/pain.png"
    assert entries["eye"]["reviewedPath"] != entries["ear"]["reviewedPath"]
    return {"schemaVersion": 1, "sourceCommit": BASE, "sourcePath": SOURCE,
            "sourceSha256": hashlib.sha256(historical(SOURCE)).hexdigest(),
            "previousPackCommits": list(PREVIOUS_PACKS),
            "bootstrapSourcePath": BOOTSTRAP, "bootstrapSourceSha256": hashlib.sha256(bootstrap_source).hexdigest(),
            "entries": dict(sorted(entries.items()))}


if __name__ == "__main__":
    result = generate()
    target = ROOT / "app/src/main/assets/NovaRehab/data/aac_verified_recovery.json"
    target.write_text(json.dumps(result, indent=2) + "\n", encoding="utf-8")
    print(f"Verified historical system mappings: {len(result['entries'])}")
