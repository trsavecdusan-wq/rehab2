"""Read-only private signing checks. 1094 remains the default. Never loads a key or permits installation."""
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


def review_rows(payload):
    # No archive paths, labels or image contents leave the private reviewer.
    rows = []
    for name, (_, checksum) in payload.items():
        key = hashlib.sha256(b"NovaRehab/entry/v1\0" + name.encode("utf-8")).hexdigest()
        rows.append(dict(id=key, sha256=checksum.hex(), modified=None, personal=None))
    return sorted(rows, key=lambda row: row["id"])


def rights_inventory(payload):
    rows = [(r["id"], r["sha256"]) for r in review_rows(payload)]
    return dict(payloadCount=len(rows), payloadDigest=hashlib.sha256(
        "".join(a+":"+b+"\n" for a,b in sorted(rows)).encode("ascii")).hexdigest())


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


NEXT = ("com.rehab2", "1.2.1098", 11286)


SOURCE_1100 = "1f3d84f73c22f4e82ffe8f071a0dadab63ce4ab3"
RESERVED = ("com.rehab2", "1.2.1100", 11288)


def release_spec(version, reviewed_source=None):
    if version == "1100":
        # A development reservation cannot authorize a build. On a protected
        # station pass the independently reviewed full commit, never a branch.
        path = Path(__file__).resolve().parents[1] / "docs/BETA_1_RESERVATION_1100.json"
        reservation = json.loads(path.read_text(encoding="utf-8"))
        require(reservation["target"] == list(RESERVED) and
                reservation["recoveryCode"] == RESERVED[2]+1 and
                reviewed_source == SOURCE_1100 and
                reviewed_source not in (reservation["sourceBase"], SOURCE, release_spec("1098")[0], "0"*40),
                "independent reviewed source required")
        return reviewed_source, RESERVED
    require(reviewed_source is None, "cannot override pinned candidate")
    if version == "1094":
        return SOURCE, TARGET
    require(version == "1098", "unknown candidate")
    # Pinned after the verified build, outside the mutable private evidence directory.
    path = Path(__file__).resolve().parents[1] / "docs/BETA_1_PRIVATE_INPUTS_1098.json"
    require(path.is_file() and not path.is_symlink(), "unverified source")
    spec = json.loads(path.read_text(encoding="utf-8"))
    require(spec["target"] == list(NEXT) and spec["recoveryCode"] == NEXT[2]+1 and
            spec["historicalCertificateSha256"] == HISTORICAL and
            re.fullmatch("[a-f0-9]{40}", spec["source"]) and spec["source"] != SOURCE,
            "invalid candidate pin")
    return spec["source"], NEXT


def source_check(commit, candidate, temporary_cert, digest, tools, spec=(SOURCE, TARGET)):
    require(commit == spec[0], "unexpected source")
    require(temporary_cert not in (HISTORICAL, DEBUG), "requires isolated staging certificate")
    require(inspect(candidate, tools, temporary_cert, digest) == spec[1], "wrong regular candidate")
    contents(candidate)
    require(sha(candidate) == digest, "staging artifact changed")


def signed_check(staged, output, final_cert, tools, target=TARGET):
    require(not staged.samefile(output), "separate signed output required")
    signed_hash = sha(output)
    require(inspect(output, tools, final_cert, signed_hash) == target, "wrong signed candidate")
    require(contents(staged) == contents(output), "changed application payload")
    require(sha(output) == signed_hash, "signed output changed")
    return signed_hash


def rollback_check(installed, restore, target=TARGET):
    pkg, version, number = installed
    require(pkg == target[0] and 0 < number < target[2] and number % 2 == 0, "source not approved")
    require(restore[:2] == (pkg, version) and restore[2] > target[2] and restore[2] % 2 == 1,
            "wrong recovery target")


    if target in (NEXT, RESERVED):
        require(restore[2] == target[2]+1 and re.fullmatch(r"1\.2\.[0-9]+",version)
                and number == 10188 + int(version.split(".")[-1]), "unreviewed origin or recovery")


PROFILE = "assets/dexopt/baseline.prof"


def profile_fingerprint(apk_path):
    """AndroidX ProfileTranscoder 010 (P). Keep every byte except verified DEX CRC fields."""
    import struct
    import zlib
    limit = 8*1024*1024
    with zipfile.ZipFile(apk_path) as apk:
        require(apk.getinfo(PROFILE).file_size <= limit, "profile size")
        raw = apk.read(PROFILE)
        require(len(raw)>17 and raw[:8]==b"pro\x00010\x00", "unsupported ART format")
        count, expected, packed = struct.unpack_from("<BII",raw,8)
        require(count>0 and 0<expected<=limit and len(raw)==17+packed, "profile envelope")
        inflater=zlib.decompressobj()
        try:
            body=bytearray(inflater.decompress(raw[17:],expected+1))
        except zlib.error as exc:
            raise ValueError("profile compression") from exc
        require(inflater.eof and len(body)==expected and not inflater.unused_data and not inflater.unconsumed_tail,
                "profile trailing data")
        seen=set()
        checksums=[]
        pos=0
        for _ in range(count):
            require(pos+16<=expected,"profile header")
            length,_,_,crc,_=struct.unpack_from("<HHIII",body,pos)
            end=pos+16+length
            require(0<length<=512 and end<=expected,"profile key size")
            key=bytes(body[pos+16:end]).decode("ascii")
            dex=key.split("!")[-1] if "!" in key else "classes.dex" if key.endswith(".apk") else key
            require(re.fullmatch(r"(?:[a-zA-Z0-9._-]+\.apk!)?classes(?:[2-9]|[1-9][0-9]+)?\.dex|[a-zA-Z0-9._-]+\.apk",key)
                    and dex not in seen and dex in apk.namelist(), "profile dex key")
            require(crc==apk.getinfo(dex).CRC, "profile dex mismatch")
            checksums.append(crc)
            seen.add(dex)
            body[pos+8:pos+12]=bytes(4)
            pos=end
        require(pos<expected,"empty profile")
        return (hashlib.sha256(raw).digest(),hashlib.sha256(raw[:13]+body).digest(),checksums)


def recovery_difference(source, restore, *, pair=None):
    """No new executable, removals, changed media, native libraries or resources.
    Only the manifest, existing DEX and their proven ART checksum fields may change.
    A reviewer must independently confirm every changed digest and its cause.
    """
    require(source.keys() == restore.keys(), "unexpected recovery inventory")
    changes = []
    for name in sorted(source):
        method, first = source[name]
        other_method, second = restore[name]
        require(method == other_method, "compression change")
        if first != second:
            if name == PROFILE and pair is not None:
                before, after = map(profile_fingerprint,pair)
                require(before[0]==first and after[0]==second and before[1]==after[1] and before[2]!=after[2] and
                        any(k.endswith(".dex") and source[k]!=restore[k] for k in source),
                        "changed ART profile content")
            else:
                require(name == "AndroidManifest.xml" or
                    re.fullmatch(r"classes(?:[2-9]|[1-9][0-9]+)?\.dex", name),
                    "unreviewed resource change")
            changes.append([name, first.hex(), second.hex()])
    require(changes and changes[0][0] == "AndroidManifest.xml", "missing recovery version change")
    return hashlib.sha256(json.dumps(changes,separators=(",",":")).encode("ascii")).hexdigest()


def recovery_pair(installed, recovery, recovery_sha, tools, certificate, target=TARGET, *, mapping_868=None):
    require(not installed.samefile(recovery), "duplicate APK")
    original_sha = sha(installed)
    live = inspect(installed, tools, certificate, original_sha)
    undo = inspect(recovery, tools, certificate, recovery_sha)
    rollback_check(live, undo, target)
    extra = {}
    if mapping_868 is not None:
        from recovery_858_review import pinned_mapping
        require(target==RESERVED and certificate==HISTORICAL and live==("com.rehab2","1.2.868",11056)
                and undo==("com.rehab2","1.2.868",11289), "mapping is exclusive to 868 recovery")
        extra["recoveryDifference"]=pinned_mapping((installed,recovery),mapping_868)
    elif target == RESERVED:
        extra["recoveryDifference"] = recovery_difference(contents(installed), contents(recovery), pair=(installed,recovery))
    require(sha(installed) == original_sha and sha(recovery) == recovery_sha, "pair changed")
    return dict(installed=list(live), installedSha256=original_sha,
                recovery=list(undo), recoverySha256=recovery_sha, recoveryMetadata=True, **extra)


def signed_metadata(signed, checked_hash, tools, target):
    """Call only after signed_check. Bind the SDK and content receipt to the checked file."""
    payload = contents(signed)
    sdk = re.findall(r"^sdkVersion:'([0-9]+)'$",run(tools / "aapt","dump","badging",signed),re.M)
    require(len(sdk)==1 and sha(signed)==checked_hash, "signed SDK or payload changed")
    return dict(signed=True, certificate=HISTORICAL, target=list(target), minSdk=int(sdk[0]),
                **rights_inventory(payload))


def inspect_recovery(installed, recovery, recovery_sha, tools, certificate, target, inventory=None):
    """Apply the same reviewed 868 ART mapping at standalone intake as in the paired signer."""
    if inventory is not None:
        from recovery_858_review import MAPPED_868
        from restore_858 import ORIGIN_868
        require(target==RESERVED and certificate==HISTORICAL and inventory==MAPPED_868 and
                sha(installed)==ORIGIN_868,"inventory belongs to a different recovery")
    return recovery_pair(installed,recovery,recovery_sha,tools,certificate,target,mapping_868=inventory)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--candidate", choices=["1094", "1098", "1100"], default="1094")
    parser.add_argument("--reviewed-source")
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
    parser.add_argument("--reviewed-868-code-inventory",help="exact owner-reviewed 868 manifest/DEX/ART digest")
    args = parser.parse_args()
    spec = release_spec(args.candidate, args.reviewed_source)
    require(bool(args.signed) == bool(args.expected_cert), "supply independent certificate for signed package")
    pair = [args.installed, args.recovery, args.recovery_sha256]
    require(not any(pair) or (all(pair) and args.signed), "incomplete recovery pair")
    require(args.reviewed_868_code_inventory is None or (all(pair) and spec==(SOURCE_1100,RESERVED)),
            "reviewed 868 recovery requires a complete 1100 pair")
    source_check(args.commit, args.staged, args.staging_cert, args.staged_sha256, args.tools, spec)
    result = dict(source=spec[0], staged=args.staged_sha256, signed=False, recoveryMetadata=False,
                  approvedForInstall=False, restored=False)
    if args.signed:
        require(args.expected_cert == HISTORICAL, "independent certificate does not match history")
        result["signedSha256"] = signed_check(args.staged, args.signed, HISTORICAL, args.tools, spec[1])
        result.update(signed_metadata(args.signed,result["signedSha256"],args.tools,spec[1]))
    if all(pair):
        result.update(inspect_recovery(args.installed,args.recovery,args.recovery_sha256,args.tools,
                                       HISTORICAL,spec[1],args.reviewed_868_code_inventory))
        require(sha(args.signed) == result["signedSha256"], "signed candidate changed")
    require(sha(args.staged) == args.staged_sha256, "staging artifact changed")
    print(json.dumps(result, sort_keys=True))


if __name__ == "__main__":
    try:
        main()
    except (ValueError, OSError, subprocess.SubprocessError, zipfile.BadZipFile):
        raise SystemExit("Private candidate check failed. Signing and installation remain blocked.")
