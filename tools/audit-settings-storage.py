"""Conservative source inventory, never a dump of stored values or string literals.

This detects new storage access that needs catalog review. It does NOT prove that
every preference is catalogued: file writes may be exports and database accesses
may be patient data. Runtime/reflection paths and calls inside interpolated strings
need manual review. The inventory never connects to a device or opens app data.
"""
import argparse
import json
import re
from collections import Counter
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SOURCE = Path("app/src/main/java")
BASELINE = ROOT / "tests/package-fg/settings-storage-baseline.json"
CALLS = {
    "preferences_open": r"\b(?:getSharedPreferences|getDefaultSharedPreferences)\s*\(",
    "preferences_typed_write": r"\.\s*(?:putBoolean|putInt|putLong|putFloat|putString|putStringSet)\s*\(",
    "file_write": r"\b(?:writeText|writeBytes|FileOutputStream|AtomicFile)\s*\(",
    "encrypted_database": r"\bRehabDatabase\s*(?:\.\s*open\s*)?\(",
    "catalog_store": r"\bSettingsStore\s*\(",
    "aac_document": r"\bAacDocumentStore\s*\.\s*store\s*\(",
    "aac_raw": r"\brawStore\s*\(",
    "aac_pair": r"\bAacHomeTransaction\s*\.\s*commit\s*\(",
    "aac_path": r"\b(?:getAacItemsFile|getProfilesDataDir)\s*\(",
    "profile_document": r"\bProfileDocument\s*\.\s*(?:read|write|save|update)\s*\(",
}


def code_only(source):
    """Mask comments, Java/Kotlin strings and chars, retaining line boundaries."""
    out = list(source)
    i = 0
    while i < len(source):
        start = i
        if source.startswith("//", i):
            i = source.find("\n", i)
            if i < 0:
                i = len(source)
        elif source.startswith("/*", i):
            i += 2
            depth = 1
            while i < len(source) and depth:
                if source.startswith("/*", i):
                    depth += 1
                    i += 2
                elif source.startswith("*/", i):
                    depth -= 1
                    i += 2
                else:
                    i += 1
        elif source.startswith('"""', i):
            end = source.find('"""', i + 3)
            i = len(source) if end < 0 else end + 3
        elif source[i] in ('"', "'"):
            quote = source[i]
            i += 1
            while i < len(source):
                if source[i] == "\\":
                    i += 2
                elif source[i] == quote:
                    i += 1
                    break
                else:
                    i += 1
            i = min(i, len(source))
        else:
            i += 1
            continue
        for at in range(start, i):
            if out[at] not in "\r\n":
                out[at] = " "
    return "".join(out)


def access_counts(source):
    code = code_only(source)
    counts = {}
    for kind, pattern in CALLS.items():
        matches = [m for m in re.finditer(pattern, code)
                   if not re.search(r"\b(?:class|fun|interface)\s+$", code[max(0, m.start()-40):m.start()])]
        if matches:
            counts[kind] = len(matches)
    return counts


def inventory(root=ROOT):
    sources = {}
    for path in sorted((root / SOURCE).rglob("*")):
        if path.suffix not in (".kt", ".java"):
            continue
        counts = access_counts(path.read_text(encoding="utf-8-sig"))
        if counts:
            sources[path.relative_to(root).as_posix()] = counts
    return {"schema": 1, "coverage": "PARTIAL_REVIEW_REQUIRED", "sources": sources}


def differences(actual, expected):
    a, b = actual["sources"], expected["sources"]
    return [path for path in sorted(a.keys() | b.keys()) if a.get(path) != b.get(path)]


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--check", action="store_true", help="Reject unreviewed storage access changes")
    parser.add_argument("--output", type=Path, help="Write metadata only; does not update the baseline")
    args = parser.parse_args()
    result = inventory()
    if args.output:
        args.output.parent.mkdir(parents=True, exist_ok=True)
        args.output.write_text(json.dumps(result, indent=2, ensure_ascii=False)+"\n", encoding="utf-8")
    totals = Counter()
    for values in result["sources"].values():
        totals.update(values)
    print("PARTIAL source inventory:", len(result["sources"]), "files;", dict(sorted(totals.items())))
    print("No values, keys, credentials or patient files inspected. Catalog completeness is NOT verified.")
    if args.check:
        changed = differences(result, json.loads(BASELINE.read_text(encoding="utf-8")))
        if changed:
            print("REVIEW_REQUIRED storage access changed in:")
            for path in changed:
                print(path, result["sources"].get(path, {}))
            return 1
        print("VERIFIED no unreviewed source-access additions/removals relative to the inventory.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
