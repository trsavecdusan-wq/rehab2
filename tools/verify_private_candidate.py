"""Read-only private signing checks for 1094. Never loads a key or permits installation."""
import argparse
import hashlib
import json
from pathlib import Path
import re
import subprocess
import zipfile

SOURCE = "ffa7a76f752192109b2231477fc17c8c41e083b8"
HISTORICAL = "b253edef6ab6de917e70961c65d4d8b3cbc4727cbab109c6e9319e521583c51b"
DEBUG = "4905a4c70fb9173078640e487072458ddd6cfbe23319af12749a029f7d3907bb"
TARGET = ("com.rehab2", "1.2.1094", 11282)


def require(ok, code):
    if not ok:
        raise ValueError(code)


def sha(path):
    with path.open("rb") as src:
        return hashlib.file_digest(src, "sha256").hexdigest()


def contents(path):
    inventory = {}
    with zipfile.ZipFile(path) as apk:
        members = apk.infolist()
        require(len({i.filename for i in members}) == len(members), "duplicate member")
        for entry in members:
            name = entry.filename
            if re.fullmatch(r"META-INF/(MANIFEST\.MF|[^/]+\.(RSA|DSA|EC|SF))", name, re.I):
                continue
            with apk.open(entry) as stream:
                inventory[name] = (entry.compress_type, hashlib.file_digest(stream, "sha256").digest())
    require("AndroidManifest.xml" in inventory and "classes.dex" in inventory, "missing app payload")
    return inventory


def run(*args):
    return subprocess.check_output(args, text=True, stderr=subprocess.PIPE)


def inspect(path, tools, expected, digest):
    require(path.is_file() and not path.is_symlink() and sha(path) == digest, "artifact digest")
    run(tools / "zipalign", "-c", "4", path)
    badging = run(tools / "aapt", "dump", "badging", path)
    names = re.findall(r"^package: name='([^']+)' versionCode='([0-9]+)' versionName='([^']+)'", badging, re.M)
    require(len(names) == 1, "ambiguous package")
    pkg, code, name = names[0]
    tree = run(tools / "aapt", "dump", "xmltree", path, "AndroidManifest.xml")
    require("E: application " in tree and "application-debuggable" not in badging, "missing or debug application")
    for line in tree.splitlines():
        if re.search(r"A: android:(debuggable|testOnly)\b", line):
            require(bool(re.search(r"\(type 0x12\)0x0+$", line.strip())), "unsafe manifest flag")
    require(not re.search(r"A: (?:android:)?(?:split|versionCodeMajor)\b", tree), "unexpected split or major code")
    sig = run(tools / "apksigner", "verify", "--verbose", "--print-certs", path)
    certs = re.findall(r"^Signer #\d+ certificate SHA-256 digest: ([0-9a-fA-F]{64})$", sig, re.M)
    require([c.lower() for c in certs] == [expected] and expected != DEBUG, "certificate mismatch")
    require(re.search(r"^Verified using v[23] scheme .*: true$", sig, re.M), "missing modern signature")
    require(sha(path) == digest, "artifact changed")
    return pkg, name, int(code)


def source_check(commit, candidate, temporary_cert, digest, tools):
    require(commit == SOURCE, "unexpected source")
    require(temporary_cert not in (HISTORICAL, DEBUG), "requires isolated staging certificate")
    require(inspect(candidate, tools, temporary_cert, digest) == TARGET, "wrong regular candidate")
    contents(candidate)
    require(sha(candidate) == digest, "staging artifact changed")


def signed_check(staged, output, final_cert, tools):
    require(not staged.samefile(output), "separate signed output required")
    signed_hash = sha(output)
    require(inspect(output, tools, final_cert, signed_hash) == TARGET, "wrong signed candidate")
    require(contents(staged) == contents(output), "changed application payload")
    require(sha(output) == signed_hash, "signed output changed")
    return signed_hash


def rollback_check(installed, restore):
    pkg, version, number = installed
    require(pkg == TARGET[0] and 0 < number < TARGET[2] and number % 2 == 0, "source not approved")
    require(restore[:2] == (pkg, version) and restore[2] > TARGET[2] and restore[2] % 2 == 1,
            "wrong recovery target")


def recovery_pair(installed, recovery, recovery_sha, tools, certificate):
    require(not installed.samefile(recovery), "duplicate APK")
    original_sha = sha(installed)
    live = inspect(installed, tools, certificate, original_sha)
    undo = inspect(recovery, tools, certificate, recovery_sha)
    rollback_check(live, undo)
    require(sha(installed) == original_sha and sha(recovery) == recovery_sha, "pair changed")
    return dict(installed=list(live), installedSha256=original_sha,
                recovery=list(undo), recoverySha256=recovery_sha, recoveryMetadata=True)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--tools", type=Path, required=True)
    parser.add_argument("--commit", required=True)
    parser.add_argument("--staged", type=Path, required=True)
    parser.add_argument("--staged-sha256", required=True)
    parser.add_argument("--staging-cert", required=True)
    parser.add_argument("--signed", type=Path)
    parser.add_argument("--expected-cert")
    parser.add_argument("--installed", type=Path)
    parser.add_argument("--recovery", type=Path)
    parser.add_argument("--recovery-sha256")
    args = parser.parse_args()
    require(bool(args.signed) == bool(args.expected_cert), "supply independent certificate for signed package")
    pair = [args.installed, args.recovery, args.recovery_sha256]
    require(not any(pair) or (all(pair) and args.signed), "incomplete recovery pair")
    source_check(args.commit, args.staged, args.staging_cert, args.staged_sha256, args.tools)
    result = dict(source=SOURCE, staged=args.staged_sha256, signed=False, recoveryMetadata=False,
                  approvedForInstall=False, restored=False)
    if args.signed:
        require(args.expected_cert == HISTORICAL, "independent certificate does not match history")
        result["signedSha256"] = signed_check(args.staged, args.signed, HISTORICAL, args.tools)
        result.update(signed=True, certificate=HISTORICAL, target=list(TARGET))
    if all(pair):
        result.update(recovery_pair(args.installed, args.recovery, args.recovery_sha256, args.tools, HISTORICAL))
        require(sha(args.signed) == result["signedSha256"], "signed candidate changed")
    require(sha(args.staged) == args.staged_sha256, "staging artifact changed")
    print(json.dumps(result, sort_keys=True))


if __name__ == "__main__":
    try:
        main()
    except (ValueError, OSError, subprocess.SubprocessError, zipfile.BadZipFile):
        raise SystemExit("Private candidate check failed. Signing and installation remain blocked.")
