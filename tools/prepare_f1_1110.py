"""Offline F1 metadata after protected signing. Never publishes, signs, or contacts a server."""
import argparse
import hashlib
import json
from pathlib import Path
import sys

sys.path.insert(0, str(Path(__file__).resolve().parent))
import verify_private_candidate as policy

BASE = ("com.rehab2", "1.2.1108", 11296)
NEXT = ("com.rehab2", "1.2.1110", 11298)
BACK = ("com.rehab2", "1.2.1108", 11299)
ORIGIN = "b68879e2cc626cb3839cd951f6b5a636d636005f71f2ccf73f74dde5c8a610bb"
TAG = "beta-11298-from-11296"


def encode(value):
    return json.dumps(value, separators=(",", ":"), ensure_ascii=True).encode("ascii")


def index(digest):
    asset = "rehab-release.apk"
    return encode([dict(tag_name="v1.2.1110", draft=False, prerelease=False,
        body="VERSION_NAME=1.2.1110\nVERSION_CODE=11298\nORIGIN_CODE=11296",
        assets=[dict(name=asset, browser_download_url=
            f"https://github.com/trsavecdusan-wq/novarehab-trial/releases/download/{TAG}/{asset}",
            digest="sha256:" + digest)])])


def prepare(path, tools, approved, approved_back):
    files = {name: path / name for name in (
        "origin.apk", "reviewed.apk", "reviewed-recovery.apk", "rehab-release.apk", "recovery-only.apk")}
    policy.require(all(f.is_file() and not f.is_symlink() for f in files.values()), "missing input")
    policy.require(policy.sha(files["origin.apk"]) == ORIGIN, "source")
    digests = []
    for reviewed, final, target, required in [
        ("reviewed.apk", "rehab-release.apk", NEXT, approved),
        ("reviewed-recovery.apk", "recovery-only.apk", BACK, approved_back)
    ]:
        policy.require(policy.sha(files[reviewed]) == required, "unapproved input")
        digests.append(policy.signed_check(files[reviewed], files[final], policy.HISTORICAL, tools, target))
    info = policy.recovery_pair(files["origin.apk"], files["recovery-only.apk"], digests[1],
                                tools, policy.HISTORICAL, NEXT)
    policy.require(info["installed"] == list(BASE) and info["installedSha256"] == ORIGIN and
                   info["recovery"] == list(BACK), "incorrect return path")
    proof = encode(dict(**info, target=list(NEXT), signed=True,
                        signedSha256=digests[0], certificate=policy.HISTORICAL))
    policy.require(len(set([ORIGIN, *digests])) == 3 and len(proof) <= 16384, "receipt")
    for name, data in [("package.json", proof), ("private-ota.json", index(digests[0]))]:
        with (path / name).open("xb") as file:
            file.write(data)
    return hashlib.sha256(proof).hexdigest()


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("folder", type=Path)
    parser.add_argument("build_tools", type=Path)
    parser.add_argument("approved_target_sha256")
    parser.add_argument("approved_recovery_sha256")
    args = parser.parse_args()
    print(prepare(args.folder, args.build_tools, args.approved_target_sha256, args.approved_recovery_sha256))
