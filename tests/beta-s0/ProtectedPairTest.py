"""Hosted tests only, with the temporary signing fixtures from SigningRehearsal."""
from copy import deepcopy
from pathlib import Path
import subprocess
import tempfile

import protected_signing as gate
from verify_private_candidate import require, sha


def state(pin):
    users=[dict(type="User",reviewer=dict(id=19))]
    rule=dict(type="required_reviewers",prevent_self_review=True,reviewers=users)
    env=dict(name=gate.ENVIRONMENT,can_admins_bypass=False,protection_rules=[rule],
             deployment_branch_policy=dict(custom_branch_policies=True,protected_branches=False))
    branches=dict(total_count=1,branch_policies=[dict(type="branch",name=gate.BRANCH)])
    return dict(environment=env,policies=branches,repo=gate.REPO,ref="refs/heads/"+gate.BRANCH,
                trigger="workflow_dispatch",attempt=1,hosted=True,refProtected=True,approvedReview=pin,
                reviewedCommit="1"*40,executionCommit="1"*40,actor=17,reviewer=19,run=123,approvedRun=123,
                approvedAt=9,expiresAt=30,live=True,legacyAccessReviewed=True,secureRunner=True,
                permissionsReadOnly=True,privateDestination=True,noProductionConfig=True,exclusiveKeyAccess=True)


def exercise(bundle, pin, tools, key):
    valid = state(pin)
    gate.check_permit(valid,pin,11)
    denied=0
    for field,value in [
        ("environment.name",""),("environment.can_admins_bypass",True),
        ("environment.deployment_branch_policy.custom_branch_policies",False),
        ("environment.protection_rules.0.prevent_self_review",False),
        ("environment.protection_rules.0.reviewers",[]),
        ("policies.total_count",2),("policies.branch_policies.0.name","codex/*"),
        ("policies.branch_policies.0.type","tag"),("trigger","push"),("actor",19),("reviewer",45),
        ("attempt",2),("live",False),("privateDestination",False),("executionCommit","2"*40),
        ("approvedReview","0"*64),("expiresAt",11),("approvedRun",456),("ref","refs/heads/main"),
        ("refProtected",False),("permissionsReadOnly",False),("noProductionConfig",False),
        ("legacyAccessReviewed",False),("exclusiveKeyAccess",False),("secureRunner",False),("hosted",False)]:
        obj=target=deepcopy(valid)
        *keys,last=field.split(".")
        for part in keys:
            target=target[int(part) if part.isdigit() else part]
        target[last]=value
        try:
            gate.check_permit(obj,pin,11)
        except ValueError:
            denied+=1
        else:
            raise AssertionError("incorrect permit "+field)

    class Authority:
        used=False
        def current(self):
            return state(pin)
        def consume(self,run,nonce):
            if self.used or (run,nonce)!=(123,pin):
                return False
            self.used=True
            return True

    class Disposable:
        calls=0
        def public_certificate_der(self):
            return (bundle/"signer.der").read_bytes()
        def sign(self,src,dst,digest,cert):
            require(digest==sha(src) and cert==gate.review.policy.HISTORICAL,"input changed")
            self.calls+=1
            subprocess.run([tools/"apksigner","sign","--ks",key,"--ks-pass","env:SYNTHETIC_PASS",
                            "--v4-signing-enabled","false","--out",dst,src],check=True,
                           stdout=subprocess.DEVNULL,stderr=subprocess.DEVNULL)

    def attempt(root,auth,signer):
        return gate.sign_pair(bundle,Path(root),tools,pin,auth,signer,lambda:11)
    with tempfile.TemporaryDirectory() as root:
        auth,signer=Authority(),Disposable()
        result=attempt(root,auth,signer)
        require(result["signedPairChecked"] and not result["approvedForInstall"] and
                not result["publicUpload"] and signer.calls==2,"no install permission")
        require({p.name for p in (Path(root)/"pair").iterdir()}==set(gate.OUTPUTS),"pair isolation")
    for mode in ("revoked","replay","wrong-cert","second-failed"):
        with tempfile.TemporaryDirectory() as root:
            a = auth if mode=="replay" else Authority()
            s=Disposable()
            if mode=="revoked":
                a.current=lambda:dict(state(pin), live=s.calls==0)
            if mode=="wrong-cert":
                s.public_certificate_der=lambda:b"unrelated"
            if mode=="second-failed":
                original=s.sign
                def fail_second(*args):
                    require(s.calls==0,"synthetic second failure")
                    original(*args)
                s.sign=fail_second
            try:
                attempt(root,a,s)
            except ValueError:
                require(s.calls==(1 if mode in ("revoked","second-failed") else 0),"unexpected signing")
                require(not list(Path(root).iterdir()),"partial output")
            else:
                raise AssertionError(mode)
    print("Protected pair: independent gates rejected",denied,"invalid scopes; dual APK check, revocation, replay, mismatch and interruption passed")
