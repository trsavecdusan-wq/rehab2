"""Read-only full external AAC snapshot. Output contains private data; keep under ignored build/.

This verifies every stored field, edge and external file. It does NOT claim access to private
patient bindings or prove rendered reachability; those require the app's resolver/UI checks.
"""
import argparse
import hashlib
import json
from pathlib import Path


def sha(path):
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def snapshot(root, scope):
    root = Path(root).resolve()
    raw = json.loads((root / "data/aac_items.json").read_text(encoding="utf-8-sig"))
    rows = raw if isinstance(raw, list) else raw["items"]
    assert isinstance(rows, list) and rows, "Empty/unreadable catalogue cannot be accepted as baseline"
    ids = [row["id"] for row in rows]
    assert all(isinstance(item, str) and item for item in ids)
    assert len(set(ids)) == len(ids), "Duplicate IDs must be resolved, not collapsed by snapshot"
    edges = {row["id"]: list(row.get("children", [])) for row in rows}
    for row in rows:
        for parent in row.get("visibleUnderIds", []):
            if parent in edges and row["id"] not in edges[parent]:
                edges[parent].append(row["id"])
    pages = {}
    for row in rows:
        for placement in row.get("placements", []):
            pages.setdefault(placement["pageId"], []).append(row["id"])
    for row in rows:
        edges[row["id"]] = list(dict.fromkeys(edges[row["id"]] + pages.get(row.get("targetPageId"), [])))
    files = {}
    for file in sorted(root.rglob("*")):
        if file.is_file():
            assert file.resolve().is_relative_to(root), "Snapshot must not follow files outside the selected root"
            files[file.relative_to(root).as_posix()] = sha(file)
    return {"schemaVersion": 1, "scope": scope, "catalogue": raw, "ids": ids,
            "edges": edges, "pages": pages, "files": files,
            "privateBindings": "NOT_COLLECTED", "actualRendering": "NOT_TESTED"}


def compare(before, after):
    assert before["schemaVersion"] == after["schemaVersion"] == 1
    assert before["scope"] == after["scope"], "Different device/patient scopes must not be conflated"
    a = before["catalogue"]; b = after["catalogue"]
    a = a if isinstance(a, list) else a["items"]
    b = b if isinstance(b, list) else b["items"]
    a = {r["id"]: r for r in a}; b = {r["id"]: r for r in b}
    removed = sorted(a.keys() - b.keys())
    changed = sorted(k for k in a.keys() & b.keys() if a[k] != b[k])
    missing = sorted(before["files"].keys() - after["files"].keys())
    modified = sorted(k for k in before["files"].keys() & after["files"].keys() if before["files"][k] != after["files"][k])
    return {"passed": not (removed or changed or missing or modified), "itemsBefore": len(a), "itemsAfter": len(b),
            "removedIds": removed, "changedIds": changed, "missingFiles": missing, "modifiedFiles": modified,
            "addedIds": sorted(b.keys() - a.keys()), "addedFiles": sorted(after["files"].keys() - before["files"].keys()),
            "privateBindings": "NOT_COLLECTED", "actualRendering": "NOT_TESTED"}


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    sub = parser.add_subparsers(dest="action", required=True)
    create = sub.add_parser("snapshot"); create.add_argument("root"); create.add_argument("output"); create.add_argument("--scope", required=True)
    diff = sub.add_parser("compare"); diff.add_argument("before"); diff.add_argument("after"); diff.add_argument("output")
    args = parser.parse_args()
    result = snapshot(args.root, args.scope) if args.action == "snapshot" else compare(
        json.loads(Path(args.before).read_text(encoding="utf-8")), json.loads(Path(args.after).read_text(encoding="utf-8")))
    Path(args.output).write_text(json.dumps(result, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print("Snapshot created" if args.action == "snapshot" else ("PASS: existing external AAC content unchanged" if result["passed"] else "FAILED: external AAC content changed; inspect private comparison"))
    if args.action == "compare" and not result["passed"]:
        raise SystemExit(1)
