"""Private 858/868 -> 1100 signing boundary. Never invoked by an active release workflow.

The trusted host supplies live policy and one-use authorization, not the APK
producer. It also owns signer access and the private, exclusive staging volume.
Neither the keystore nor credentials belong in the input directory.
"""
from pathlib import Path
import hashlib
import json
import re
import shutil
import subprocess
import os
import tempfile
import time

import remote_signing_review as review
from verify_private_candidate import require, sha

REPO = "trsavecdusan-wq/rehab2"
ENVIRONMENT = "novarehab-private-signing"
BRANCH = "codex/private-signing"
INPUTS = ("original.apk", "reviewed.apk", "reviewed-recovery.apk", "review.json", "signer.der")
OUTPUTS = ("signed.apk", "signed-recovery.apk")


def environment_check(environment, policies):
    """Only non-sensitive metadata. Missing administrative control is not proof."""
    return _reviewers(environment, policies, prevent_self_review=True)


def _reviewers(environment, policies, *, prevent_self_review):
    require(environment["name"] == ENVIRONMENT and
            environment["can_admins_bypass"] is False, "environment protection")
    branch = environment["deployment_branch_policy"]
    require(branch["custom_branch_policies"] is True and branch["protected_branches"] is False,
            "custom branch policy required")
    rules = policies["branch_policies"]
    require(type(policies["total_count"]) is int and policies["total_count"] == 1 and len(rules) == 1 and rules[0]["name"] == BRANCH
            and rules[0]["type"] == "branch", "one exact branch only")
    controls = [r for r in environment["protection_rules"] if r["type"]=="required_reviewers"]
    require(len(controls)==1 and controls[0]["prevent_self_review"] is prevent_self_review, "review protection")
    users = controls[0]["reviewers"]
    require(1<=len(users)<=6 and (prevent_self_review or len(users)==1) and all(item["type"]=="User" and
            type(item["reviewer"]["id"]) is int and item["reviewer"]["id"]>0 for item in users),
            "explicit reviewers required")
    return {item["reviewer"]["id"] for item in users}


def check_permit(state, pin, now):
    """Trusted host must attest these fields from policy, run, review and protected pins.
    No untrusted JSON, dispatch inputs, branch contents or workflow variables.
    """
    reviewers = environment_check(state["environment"], state["policies"])
    require(state["reviewer"] in reviewers and state["reviewer"]!=state["actor"],
            "independent run review required")
    return _execution(state, pin, now)


def _execution(state, pin, now):
    require(state["repo"]==REPO and state["ref"]=="refs/heads/"+BRANCH and
            state["trigger"]=="workflow_dispatch" and type(state["attempt"]) is int and state["attempt"]==1 and
            state["hosted"] is True and state["refProtected"] is True, "wrong execution scope")
    require(re.fullmatch("[a-f0-9]{64}",pin) and state["approvedReview"]==pin and
            re.fullmatch("[a-f0-9]{40}",state["reviewedCommit"]) and
            state["reviewedCommit"]==state["executionCommit"] and
            state["reviewedCommit"]!="0"*40, "approval does not bind this workflow")
    require(all(type(state[k]) is int and state[k]>0 for k in ("actor","reviewer","run","approvedRun"))
            and state["approvedRun"]==state["run"], "run review required")
    require(all(type(state[k]) is int for k in ("approvedAt","expiresAt")) and
            0<state["approvedAt"]<=now<state["expiresAt"]<=state["approvedAt"]+3600, "expired")
    for flag in ("live","legacyAccessReviewed","secureRunner","permissionsReadOnly",
                 "privateDestination","noProductionConfig","exclusiveKeyAccess"):
        require(state[flag] is True, "protected host required")
    return state["run"],state["executionCommit"],state["reviewer"],state["actor"],state["approvedAt"],state["expiresAt"]


class AndroidPairSigner:
    """Adapter for the protected Linux host only. No dispatch entry point.

    The host mounts the already restored key outside the review and output
    directories. The owner transaction checks the live approval and consumes
    it before this adapter first runs. Secrets never enter the argument list.
    """
    def __init__(self, tools, store, alias, passwords, review_pin):
        require(re.fullmatch("[0-9a-f]{64}",review_pin), "missing owner pin")
        self._pin=review_pin
        self._tools, self._store = Path(tools), Path(store)
        self._alias, self._passwords = alias, passwords

    def _invoke(self, args, *, public=False):
        key=self._store
        require(key.is_absolute() and not key.is_symlink() and key.is_file() and
                key.stat().st_nlink==1 and key.stat().st_uid==os.getuid() and
                not key.stat().st_mode & 0o077 and self._tools.is_absolute() and
                self._alias and not self._alias.startswith("-"), "protected signer storage required")
        # No inherited Java agents, runner tokens or repository secrets.
        env={"PATH":"/usr/bin:/bin", "LANG":"C.UTF-8"}
        store_pass, key_pass = self._passwords()
        require(all(type(s) is str and s for s in (store_pass,key_pass)), "missing host credential")
        env["NR_STORE_PASS"]=store_pass
        if not public:
            env["NR_ENTRY_PASS"]=key_pass
        try:
            proc=subprocess.run(args,env=env,stdin=subprocess.DEVNULL,stderr=subprocess.DEVNULL,
                                stdout=subprocess.PIPE if public else subprocess.DEVNULL,timeout=90)
        except (OSError,ValueError,subprocess.SubprocessError):
            raise ValueError("protected Android tool unavailable") from None
        require(proc.returncode==0, "protected Android tool rejected request")
        return proc.stdout

    def public_certificate_der(self):
        # DER certificate only. The private key never leaves the store.
        return self._invoke(["keytool","-exportcert","-keystore",self._store,
                             "-alias",self._alias,"-storepass:env","NR_STORE_PASS"],public=True)

    def sign(self, src, dst, digest, fingerprint):
        require((src.name,dst.name) in zip(INPUTS[1:3],OUTPUTS) and src.parent==dst.parent and
                src.parent.resolve()!=self._store.parent.resolve() and
                not dst.exists() and not dst.is_symlink() and src.is_file() and not src.is_symlink()
                and sha(src)==digest and fingerprint==review.policy.HISTORICAL, "unreviewed signing input")
        record=src.parent/"review.json"
        require(not record.is_symlink() and record.is_file() and record.stat().st_size<=16384,
                "missing signed-off review")
        data=record.read_bytes()
        require(hashlib.sha256(data).hexdigest()==self._pin,"different signed-off review")
        expected=json.loads(data,object_pairs_hook=review.unique)
        field="regular" if dst.name==OUTPUTS[0] else "recovery"
        require(expected["signer"]==fingerprint and expected[field]==digest and
                expected["signingAuthorized"] is True, "pair not authorized")
        self._invoke([self._tools/"apksigner","sign","--ks",self._store,"--ks-key-alias",self._alias,
                      "--ks-pass","env:NR_STORE_PASS","--key-pass","env:NR_ENTRY_PASS",
                      "--v4-signing-enabled","false","--out",dst,src])
        require(dst.is_file() and not dst.is_symlink() and sha(src)==digest,"signed output unavailable")


def sign_pair(inputs: Path, private_root: Path, tools: Path, pin, authority, signer, clock=time.time):
    """Fail closed. No upload or deployment. The host must attest current state,
    atomically consume (run, pin) once, and provide a non-exporting signer.
    The privileged operation receives only reviewed APKs and their bound hashes.
    """
    def current():
        return check_permit(authority.current(), pin, int(clock()))

    return _publish_pair(inputs, private_root, tools, pin, authority, signer, clock, current)


def _publish_pair(inputs, private_root, tools, pin, authority, signer, clock, current, *, scope=None, owner_inputs=None):
    """Common transaction. Only the two host entry points supply the live permit check."""
    identity = current()
    require(not inputs.is_symlink() and inputs.is_dir() and not private_root.is_symlink()
            and private_root.is_dir() and (private_root.stat().st_mode & 0o077)==0,
            "private empty destination required")
    require(not any(private_root.iterdir()), "destination occupied")
    destination = private_root/"pair"
    with tempfile.TemporaryDirectory(dir=private_root) as tmp:
        work = Path(tmp)
        # Only the historical two-reviewer path reads a prepared receipt.
        # F1 takes only the three APKs from Gradle. Public DER and the exact
        # canonical owner record come from the isolated reviewer.
        if scope=="private-868-1100":
            require(type(owner_inputs) is tuple and len(owner_inputs)==2, "missing owner handoff")
            raw, cert=owner_inputs
            require(hashlib.sha256(raw).hexdigest()==pin and
                    hashlib.sha256(cert).hexdigest()==review.policy.HISTORICAL, "wrong host inputs")
            (work/"review.json").write_bytes(raw)
            (work/"signer.der").write_bytes(cert)
        else:
            require(scope is None and owner_inputs is None, "invalid signing scope")
        for name in (INPUTS[:3] if owner_inputs is not None else INPUTS):
            item = inputs/name
            require(not item.is_symlink() and item.is_file(), "unexpected input")
            shutil.copyfile(item, work/name)
        review.verify(work,pin,tools,int(clock()))
        # Pin the exact bytes that passed review; the host signer checks the digest again.
        reviewed = json.loads((work/"review.json").read_bytes(), object_pairs_hook=review.unique)
        require(scope is None or reviewed["scope"] == scope, "wrong origin for permit")
        require(current()==identity and authority.consume(identity[0], pin) is True,"review already used")
        for name, output, field in zip(INPUTS[1:3], OUTPUTS, ("regular","recovery")):
            require(current()==identity and reviewed["from"]<=int(clock())<reviewed["until"],
                    "review no longer valid")
            require(hashlib.sha256(signer.public_certificate_der()).hexdigest()==review.policy.HISTORICAL,
                    "signer is not the historical signing identity")
            require(sha(work/name)==reviewed[field] and current()==identity,"changed payload or permit")
            signer.sign(work/name,work/output,reviewed[field],review.policy.HISTORICAL)
        require(current()==identity, "permit withdrawn during signing")
        result = review.verify(work,pin,tools,int(clock()),final=True)
        pair = work/"verified"
        pair.mkdir(mode=0o700)
        for name, key in zip(OUTPUTS,("regular","recovery")):
            item=work/name
            require(item.is_file() and not item.is_symlink() and item.stat().st_nlink==1 and
                    sha(item)==result[key],"output changed")
            item.rename(pair/name)
        if owner_inputs is not None:
            # Commit the backup inspector's exact package.json with both APKs.
            # No device, subject or recovery authorization appears in this file.
            receipt=result["packageReceipt"]
            require(receipt["signedSha256"]==result["regular"] and
                    receipt["recoverySha256"]==result["recovery"] and
                    receipt["approvedForInstall"] is False and receipt["restored"] is False,
                    "invalid handoff receipt")
            data=json.dumps(receipt,sort_keys=True,separators=(",",":"),allow_nan=False).encode("ascii")
            path=pair/"package.json"
            with path.open("xb") as stream:
                os.fchmod(stream.fileno(),0o600)
                stream.write(data)
                stream.flush()
                os.fsync(stream.fileno())
            result["packageReceiptSha256"]=hashlib.sha256(data).hexdigest()
            require(sha(path)==result["packageReceiptSha256"],"incomplete handoff receipt")
        require(current()==identity and int(clock())<reviewed["until"] and not destination.exists(),
                "handoff blocked")
        pair.rename(destination)
        return result
