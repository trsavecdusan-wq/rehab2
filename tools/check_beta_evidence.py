"""Offline consistency checks only. Never contacts a device, signs, restores or approves."""
import argparse
import hashlib
import json
import math
import re
import statistics
import time
from restore_858 import ORIGIN as ARCHIVE_858, origin_for
from pathlib import Path
from verify_private_candidate import SOURCE, HISTORICAL, TARGET, require, rollback_check, sha, release_spec, NEXT, RESERVED, SOURCE_1100

MODELS = ("SM-X306B", "VOG-L29", "SM-T575")
FLEET = MODELS + ("Xiaomi 11T Pro",)
DIGEST = re.compile("[0-9a-f]{64}")
ARCHIVE = re.compile(r"[a-f0-9]{8}-[a-f0-9]{4}-4[a-f0-9]{3}-[89ab][a-f0-9]{3}-[a-f0-9]{12}\.rhb")


def unique(pairs):
    obj = dict(pairs)
    require(len(obj) == len(pairs), "duplicate fields")
    return obj


def read(path, expected=None):
    require(not path.is_symlink() and path.is_file() and 0 < path.stat().st_size <= 1024*1024, "input")
    data = path.read_bytes()
    if expected is not None:
        require(hashlib.sha256(data).hexdigest() == digest(expected), "unreviewed data")
    return json.loads(data.decode("utf-8-sig"), object_pairs_hook=unique)


def digest(value):
    require(isinstance(value, str) and DIGEST.fullmatch(value), "digest")
    return value


def positive(x):
    require(type(x) in (float, int) and math.isfinite(x) and x > 0, "positive measurement")
    return x


MODEL_SCOPE = {"device", "artifact", "model", "language", "channel", "system"}


def model_policy(policy, now):
    # Validate even the unmeasured cells of the prior independent review.
    keys = MODEL_SCOPE
    require(set(policy) == keys | {"start", "end", "runs", "maxP95ms", "maxMiB", "minSeconds",
                                   "maxExtraMWhPerHour"}, "policy")
    for limit in ("maxP95ms","maxMiB","minSeconds","maxExtraMWhPerHour"):
        positive(policy[limit])
    require(type(policy["runs"]) is int and 20 <= policy["runs"] <= 10000 and
            positive(policy["start"]) <= positive(now) < positive(policy["end"]), "measurement policy")
    for k in ("artifact", "model", "system"):
        digest(policy[k])
    require(policy["device"] in FLEET and policy["language"] in ("sl", "uk")
            and policy["channel"] in ("call", "ambient"), "unsupported scope")


def model_report(policy, sample, now):
    model_policy(policy, now)
    require(set(sample) == MODEL_SCOPE | {"measuredAt", "latencyMs", "peakMiB", "baselineMWh",
                                         "assistedMWh", "seconds"}, "measurements")
    require(all(policy[k] == sample[k] for k in MODEL_SCOPE), "different scope")
    require(policy["start"] <= positive(sample["measuredAt"]) <= now, "time")
    values = sample["latencyMs"]
    require(isinstance(values, list) and policy["runs"] <= len(values) <= 10000, "sample size")
    ordered = sorted(positive(v) for v in values)
    p95 = ordered[math.ceil(0.95 * len(values))-1]
    duration = positive(sample["seconds"])
    require(duration >= positive(policy["minSeconds"]), "short measurement")
    # Two equal-length runs of the same workload, with and without the model.
    delta = (positive(sample["assistedMWh"]) - positive(sample["baselineMWh"])) * 3600 / duration
    require(math.isfinite(delta), "battery")
    peak = positive(sample["peakMiB"])
    limits = {"latency": (p95, min(80, positive(policy["maxP95ms"]))),
              "memory": (peak, positive(policy["maxMiB"])),
              "energy": (delta, positive(policy["maxExtraMWhPerHour"]))}
    failed = [k for k, (value, limit) in limits.items() if value > limit]
    return dict(count=len(values), medianMs=statistics.median(ordered), p95Ms=p95, peakMiB=peak,
                extraMWhPerHour=delta, failed=failed, measurementsWithinLimits=not failed,
                optionalTierEnabled=False, remoteAuthorized=False)


def model_matrix(policies, samples, now):
    """Report each device/language/channel independently. No grant is issued."""
    require(isinstance(policies,list) and isinstance(samples,list), "model evidence")
    def index(rows):
        result={}
        for row in rows:
            require(type(row) is dict, "row")
            key=(row["device"],row["language"],row["channel"])
            require(key not in result, "duplicate scope")
            result[key]=row
        return result
    policies,samples=index(policies),index(samples)
    scope={(m,l,c) for m in FLEET for l in ("sl","uk") for c in ("ambient","call")}
    require(set(policies)==scope and set(samples)<=scope and
            len({digest(row["artifact"]) for row in policies.values()})==1, "wrong measurement set")
    for device in FLEET:
        # A partial report must not mask a stale system image in an unmeasured scope.
        require(len({digest(row["system"]) for key,row in policies.items() if key[0]==device})==1,
                "different device systems")
    reports={}
    for key in sorted(scope):
        name="/".join(key)
        if key not in samples:
            model_policy(policies[key], now)
            reports[name]={"measurementsWithinLimits":False,"status":"NOT_TESTED"}
        else:
            reports[name]=model_report(policies[key],samples[key],now)
    return dict(results=reports, measurementsWithinLimits=all(r["measurementsWithinLimits"] for r in reports.values()),
                optionalTierEnabled=False, remoteAuthorized=False)


def handoff(folder, expected, now, spec=(SOURCE, TARGET), *, usb_pair=None):
    require(folder.is_dir() and not folder.is_symlink(), "private directory")
    if usb_pair is not None:
        require(spec==(SOURCE_1100, RESERVED) and folder.name==FLEET[-1], "unsupported USB origin")
    proof = read(folder/"rehearsal.json", digest(expected["review"]))
    result = read(folder/"package.json", digest(proof["packageReceipt"]))
    require(result["signed"] is True and result["recoveryMetadata"] is True
            and result["approvedForInstall"] is False and result["restored"] is False
            and result["source"] == spec[0] and result["certificate"] == HISTORICAL
            and result["target"] == list(spec[1]), "signing metadata")
    live, recovery = result["installed"], result["recovery"]
    for row in (live, recovery, result["target"]):
        require(isinstance(row, list) and len(row) == 3 and type(row[2]) is int
                and re.fullmatch(r"1\.2\.[0-9]+", row[1]), "package version")
    rollback_check(tuple(live), tuple(recovery), spec[1])
    if spec[1] == RESERVED:
        require(digest(expected["recoveryDifference"]) == result["recoveryDifference"] and
                proof["recoveryDifference"] == result["recoveryDifference"], "unreviewed recovery code")
    if spec[1] in (NEXT, RESERVED):
        require(proof["stationVerified"] is True and proof["authorizedSession"] is True and
                proof["recoveryPayloadVerified"] is True and proof["settingsCompared"] is True and
                proof["offDeviceCopy"] is True and proof["sourceRechecked"] is True and
                proof["storageSufficient"] is True and proof["privateChannel"] is True, "incomplete handoff")
        if folder.name == FLEET[-1]:
            if usb_pair is None:
                require(proof["noUsb"] is True and proof["remoteConfirmation"] is True and
                        expected.get("transport","remote")=="remote", "remote device")
            else:
                from usb_858 import verify_probes
                require(expected["transport"]=="usb" and expected["originVersion"]=="868" and
                        proof["noUsb"] is False and proof["noLocalWorkstation"] is False and
                        proof["physicalUsbConfirmed"] is True and proof["remoteConfirmation"] is False,
                        "USB review required")
                before,after=usb_pair
                verify_probes(before,after,version="868")
                require(len({expected["reader"],expected["candidate"],before.details["apk"]})==3,
                        "backup binding")
                require(type(result["minSdk"]) is int and before.details["api"]>=result["minSdk"],
                        "unsupported device SDK")
    require(len({digest(result[k]) for k in ("staged","signedSha256","installedSha256","recoverySha256")}) == 4,
            "reused artifact")
    backup = read(folder/"result.json", digest(proof["backupReceipt"]))
    require(backup["status"] == "VERIFIED_ENCRYPTED_BACKUP" and backup["candidateHash"] ==
            result["signedSha256"] == digest(expected["candidate"]) and
            backup["readerHash"] == digest(expected["reader"]) and
            backup["sourceVersionCode"] == str(live[2]), "wrong backup pair")
    for name in ("bytes", "files"):
        require(re.fullmatch("[1-9][0-9]{0,17}", backup[name]), "counter")
    require(ARCHIVE.fullmatch(backup["file"]), "archive path")
    archive = folder/backup["file"]
    require(archive.is_file() and not archive.is_symlink() and archive.stat().st_size > 0
            and sha(archive) == digest(backup["sha256"]), "archive changed")
    # Independent operator record binds the restore drill to this exact backup and pair.
    require(positive(proof["verifiedAt"]) <= now < positive(proof["expiresAt"]), "stale evidence")
    require(proof["device"] == folder.name and proof["backup"] == backup["sha256"]
            and proof["candidate"] == result["signedSha256"] and proof["original"] == result["installedSha256"]
            and proof["recovery"] == result["recoverySha256"] and proof["packageReceipt"] == sha(folder/"package.json")
            and proof["backupReceipt"] == sha(folder/"result.json"), "rehearsal for another device or backup")
    for k in ("keyAvailable", "restoredSeparately", "externalVerified", "interruptionSafe",
              "outOfSpaceSafe", "contentCompared", "identityChecked"):
        require(proof[k] is True, "missing rehearsal evidence")
    return backup["sha256"]


# Historical public release, not evidence of what is currently on any phone.


def remote_858(root, expected, now):
    return remote_intake(root,expected,now,"858")


def remote_intake(root, expected, now, version):
    """Single-device intake. The trusted private reviewer supplies independent pins.
    No fleet clearance, network, signing or installation even on success.
    """
    folder = root/FLEET[-1]
    require(not root.is_symlink() and folder.is_dir() and not folder.is_symlink(), "private directory")
    spec = release_spec("1100", SOURCE_1100)
    handoff(folder, expected, now, spec)
    proof = read(folder/"rehearsal.json", digest(expected["review"]))
    package = read(folder/"package.json", digest(proof["packageReceipt"]))
    return _remote_receipt(proof, package, expected, version)


def usb_868(root, expected, now, before, after):
    """Private host only. Two live probe snapshots, never a switch on a remote receipt."""
    folder=root/FLEET[-1]
    require(not root.is_symlink(), "private directory")
    spec=release_spec("1100", SOURCE_1100)
    handoff(folder, expected, now, spec, usb_pair=(before,after))
    proof=read(folder/"rehearsal.json",digest(expected["review"]))
    package=read(folder/"package.json",digest(proof["packageReceipt"]))
    _device_receipt(proof,package,expected,"868")
    # Never return a transferable HTTPS delivery ticket or any hardware identifier.
    return dict(consistent=True,transport="usb",originCode=11056,approvedForInstall=False,
                physicallyVerified=False,fleetApproved=False)


def _remote_receipt(proof, package, expected, version):
    require(proof["noUsb"] is True and proof["noLocalWorkstation"] is True and
            expected.get("transport","remote")=="remote", "remote-only evidence required")
    return _device_receipt(proof, package, expected, version)


def _device_receipt(proof, package, expected, version):
    _, archive, live, undo = origin_for(version)
    require(package["installed"] == list(live) and
            package["installedSha256"] == archive and
            package["recoverySha256"] == digest(expected["recovery"]) and
            package["recovery"] == list(undo), "wrong recovery pair")
    require(proof["installationBinding"] == digest(expected["installationBinding"]) and
            proof["installationBinding"] not in (archive, HISTORICAL, proof["candidate"]) and
            proof["observedApk"] == archive and proof["observedSigner"] == HISTORICAL and
            proof["observedCode"] == live[2] and type(proof["observedCode"]) is int,
            "missing independent installation evidence")
    # The recipient is an opaque, independently verified account binding. It must
    # not be inferred from the model name or from a browser session alone.
    require(proof["subject"] == digest(expected["subject"]) and
            len({proof["subject"], proof["installationBinding"], proof["candidate"],
                 proof["recovery"], proof["original"], HISTORICAL}) == 6, "recipient scope")
    require(type(package["minSdk"]) is int and package["minSdk"]>=21 and
            type(package["payloadCount"]) is int and package["payloadCount"]>0 and
            digest(package["payloadDigest"]), "missing inspected payload metadata")
    for flag in ("protectedRemoteRunner", "codeReservationChecked", "privateSigningApproved",
                 "contentRightsVerified", "noIdentityReplacement",
                 "liveBindingAfterUpgrade", "liveBindingAfterRecovery", "legacyDataComparedAfterRecovery"):
        require(proof[flag] is True, "incomplete remote evidence")
    require(positive(proof["liveCheckedAt"]) <= proof["verifiedAt"] and
            proof["expiresAt"] - proof["liveCheckedAt"] <= 900, "refresh remote inspection")
    return dict(consistent=True, approvedForInstall=False, physicallyVerified=False,
                deviceReview=expected["review"], fleetApproved=False, originSha256=archive, originCode=live[2],
                subject=proof["subject"], installationBinding=proof["installationBinding"],
                payloadCount=package["payloadCount"], payloadDigest=package["payloadDigest"],
                minSdk=package["minSdk"], recoveryDifference=package["recoveryDifference"],
                candidate=proof["candidate"],
                recovery=proof["recovery"], checkedAt=math.ceil(proof["verifiedAt"]*1000),
                expiresAt=math.floor(proof["expiresAt"]*1000))


def check_set(root, approved, now, spec=(SOURCE, TARGET), *, xiaomi_usb=None):
    models = FLEET if spec[1] in (NEXT, RESERVED) else MODELS
    require(set(approved) == set(models), "target set")
    states, used, origins, undo = {}, {}, {}, {}
    if spec[1] == RESERVED:
        require(spec[0] == SOURCE_1100 and not root.is_symlink(), "wrong private source")
        # Only approved opaque identities. Never infer profile membership from the model.
        installs = [digest(approved[m]["installationBinding"]) for m in models]
        people = [digest(approved[m]["subject"]) for m in models]
        require(len(set(installs)) == 4 and set(installs).isdisjoint(people)
                and people[0] == people[2] and people[1] == people[3] and people[0] != people[1],
                "expected two distinct approved roles and four unique installations")
    candidate = {digest(item["candidate"]) for item in approved.values()}
    require(len(candidate) == 1, "different beta candidates")
    for model in models:
        try:
            pair = xiaomi_usb if model==FLEET[-1] else None
            fingerprint = handoff(root/model, approved[model], now, spec, usb_pair=pair)
            if spec[1] in (NEXT, RESERVED):
                proof = read(root/model/"rehearsal.json",digest(approved[model]["review"]))
                package = read(root/model/"package.json",digest(proof["packageReceipt"]))
                if spec[1] == RESERVED:
                    expected = approved[model]
                    require(all(proof[k] == expected[k] for k in ("subject","installationBinding")),
                            "incorrect device or profile")
                    if model == FLEET[-1]:
                        if pair is None:
                            _remote_receipt(proof, package, expected, expected.get("originVersion","858"))
                        else:
                            _device_receipt(proof, package, expected, "868")
                for seen, key, value in ((origins,package["installedSha256"],package["installed"]),
                                         (undo,package["recoverySha256"],package["installedSha256"])):
                    group = seen.setdefault(key,[])
                    group.append((value,model))
                    if any(previous != value for previous,_ in group):
                        for _,affected in group:
                            states[affected] = "AMBIGUOUS_PAIR"
            if fingerprint in used:
                states[model] = states[used[fingerprint]] = "DUPLICATE_BACKUP"
            else:
                used[fingerprint] = model
                states.setdefault(model,"CONSISTENT")
        except (ValueError, KeyError, TypeError, OSError, OverflowError, RecursionError):
            states[model] = "MISSING_OR_INCONSISTENT"
    return dict(devices=states, consistent=all(s == "CONSISTENT" for s in states.values()),
                approvedForInstall=False, physicallyVerified=False)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--candidate", choices=["1094","1098","1100"], default="1094")
    parser.add_argument("--reviewed-source")
    parser.add_argument("mode", choices=["model", "matrix", "devices", "remote-858", "remote-868"])
    parser.add_argument("review", type=Path)
    parser.add_argument("input", type=Path)
    args = parser.parse_args()
    try:
        approved = read(args.review)
        if args.mode in ("model","matrix"):
            evaluate = model_report if args.mode=="model" else model_matrix
            result = evaluate(approved, read(args.input), int(time.time()))
            ok = result["measurementsWithinLimits"]
        elif args.mode in ("remote-858","remote-868"):
            require(args.candidate=="1100" and args.reviewed_source==SOURCE_1100, "source")
            result = remote_intake(args.input, approved, int(time.time()), args.mode.split("-")[1])
            ok = result["consistent"]
        else:
            result = check_set(args.input, approved, int(time.time()), release_spec(args.candidate, args.reviewed_source))
            ok = result["consistent"]
        print(json.dumps(result, allow_nan=False))
        return 0 if ok else 1
    except (ValueError, KeyError, TypeError, OSError, OverflowError, RecursionError):
        print('{"result":"INVALID_EVIDENCE","optionalTierEnabled":false,"approvedForInstall":false}')
        return 2


if __name__ == "__main__":
    raise SystemExit(main())
