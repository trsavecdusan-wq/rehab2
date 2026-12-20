"""Offline LIC04 review input. No filenames or auto-grants in the output.
Use --private-output only inside a protected reviewer workspace. Keep it out
of Git and CI artifacts. The reviewer must resolve each entry by source and
independently attest its rights before preparing an offer.
"""
import argparse
import json
import os
from pathlib import Path
from collections import Counter
import zipfile
from verify_private_candidate import contents, require, rights_inventory, sha, review_rows


def family(name):
    if name.startswith("lib/") and name.endswith(".so"):
        return "native"
    if name.endswith(".dex"):
        return "code"
    if name.startswith("assets/"):
        return "assets"
    if name.startswith("res/") or name == "resources.arsc":
        return "resources"
    return "metadata" if name.startswith("META-INF/") else "other"


def inspect(path):
    require(path.is_file() and not path.is_symlink(), "private regular file required")
    before = sha(path)
    payload = contents(path)
    manifest = rights_inventory(payload)
    rows = review_rows(payload)
    require(len({row["id"] for row in rows}) == len(payload) and sha(path)==before, "ambiguous payload")
    return dict(artifact=before, **manifest, counts=dict(Counter(map(family,payload))),
                pending=len(rows), licensed=False, distributable=False), rows


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("apk", type=Path)
    parser.add_argument("--private-output", type=Path)
    args = parser.parse_args()
    summary, rows = inspect(args.apk)
    if args.private_output:
        # Never replace an approved or partially reviewed inventory.
        fd = os.open(args.private_output, os.O_CREAT | os.O_EXCL | os.O_WRONLY, 0o600)
        with os.fdopen(fd, "w", encoding="utf-8") as out:
            json.dump(dict(summary, inventory=rows),out,sort_keys=True)
    print(json.dumps(summary,sort_keys=True))


if __name__ == "__main__":
    try:
        main()
    except (ValueError, OSError, zipfile.BadZipFile):
        raise SystemExit("Payload review on hold")
