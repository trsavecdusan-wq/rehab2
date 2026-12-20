"""Read-only paired APK preflight for an independently protected signer.
Runs outside the public pipeline. No credentials, uploads or installation.
Pass only public certificate DER, immutable artifacts and independently pinned
approval metadata. The host enforces authorization, sign-off and revocation.
"""
import argparse
import json
from pathlib import Path
import re
import subprocess
import time
import zipfile
import verify_private_candidate as policy

from restore_858 import origin_for
SOURCE = policy.SOURCE_1100
check = policy.require


def unique(items):
    data = dict(items)
    check(len(data)==len(items), "duplicate fields")
    return data


def reviewed_origin(review):
    # Both fields are bound by the externally supplied digest, never inferred
    # from a caller's device name, dispatch parameter or APK file name.
    if review["scope"]=="private-858-1100":
        selected = origin_for("858")
    else:
        check(review["scope"]=="private-868-1100", "unknown origin")
        selected = origin_for("868")
    check(review["recoverySource"]==selected[0], "source and recovery do not match")
    return selected


def verify(inputs, approval_pin, tools, now, final=False):
    check(not inputs.is_symlink() and inputs.is_dir(), "input directory")
    record = inputs/"review.json"
    check(record.is_file() and not record.is_symlink() and record.stat().st_size<=16384, "review file")
    raw = record.read_bytes()
    import hashlib
    check(hashlib.sha256(raw).hexdigest()==approval_pin, "external pin")
    review = json.loads(raw, object_pairs_hook=unique)
    _, original, live, restore = reviewed_origin(review)
    check(review["source"]==SOURCE and review["signer"]==policy.HISTORICAL, "scope")
    check(all(type(review[k]) is int for k in ("from","until")) and
          0<review["from"]<=now<review["until"]<=review["from"]+3600, "approval window")
    for flag in ("environmentProtected","reviewedWorkflow","noPublicUpload","codesChecked",
                 "contentCleared","scopedClientConfig","originConfirmed","signingAuthorized"):
        check(review[flag] is True, "missing approval")
    cert = inputs/"signer.der"
    check(cert.is_file() and not cert.is_symlink() and policy.sha(cert)==policy.HISTORICAL, "public certificate")
    staging = review["stageCertificate"]
    check(isinstance(staging,str) and re.fullmatch(r"[a-f0-9]{64}",staging) and
          staging not in (policy.HISTORICAL,policy.DEBUG), "staging certificate")
    prior = inputs/"original.apk"
    regular, rollback = inputs/"reviewed.apk",inputs/"reviewed-recovery.apk"
    check(policy.inspect(prior,tools,policy.HISTORICAL,original)==live, "historical package")
    policy.source_check(SOURCE,regular,staging,review["regular"],tools,(SOURCE,policy.RESERVED))
    check(policy.inspect(rollback,tools,staging,review["recovery"])==restore, "recovery staging")
    mapping=review.get("reviewed868CodeInventory")
    if mapping is None:
        difference = policy.recovery_difference(policy.contents(prior),policy.contents(rollback),pair=(prior,rollback))
    else:
        from recovery_858_review import pinned_mapping
        check(review["scope"]=="private-868-1100" and review["recoveryDifference"]==mapping,
              "unbound 868 code inventory")
        difference = pinned_mapping((prior,rollback),mapping)
    check(difference==review["recoveryDifference"],"unreviewed recovery change")
    result = dict(pairChecked=True,source=SOURCE,approvedForInstall=False,publicUpload=False,
                  signedPairChecked=False)
    if final:
        signed, undo = inputs/"signed.apk",inputs/"signed-recovery.apk"
        result["regular"] = policy.signed_check(regular,signed,policy.HISTORICAL,tools,policy.RESERVED)
        result["recovery"] = policy.signed_check(rollback,undo,policy.HISTORICAL,tools,restore)
        pair = policy.recovery_pair(prior,undo,result["recovery"],tools,policy.HISTORICAL,policy.RESERVED,mapping_868=mapping)
        check(pair["recoveryDifference"]==difference,"different recovery")
        # The private host can pass this exact package.json to the backup and
        # handoff verifier. The review does not grant restoration or install.
        result["packageReceipt"]=dict(source=SOURCE,staged=review["regular"],signedSha256=result["regular"],
            approvedForInstall=False,restored=False,**pair,
            **policy.signed_metadata(signed,result["regular"],tools,policy.RESERVED))
        check(policy.sha(undo)==result["recovery"],"recovery changed before receipt")
        result["signedPairChecked"]=True
    check([policy.sha(p) for p in (prior,regular,rollback)]==[original,review["regular"],review["recovery"]],
          "staging changed")
    return result


if __name__=="__main__":
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("inputs",type=Path)
    parser.add_argument("--tools",type=Path,required=True)
    parser.add_argument("--approval-pin",required=True)
    parser.add_argument("--final",action="store_true")
    args=parser.parse_args()
    try:
        print(json.dumps(verify(args.inputs,args.approval_pin,args.tools,int(time.time()),args.final)))
    except (ValueError,TypeError,KeyError,OSError,subprocess.SubprocessError,zipfile.BadZipFile):
        raise SystemExit("HOLD: signing pair not verified")
