"""No account, GitHub token, APK or keystore needed."""
from copy import deepcopy
import json
from pathlib import Path
import sys
import unittest

ROOT=Path(__file__).resolve().parents[2]
sys.path.insert(0,str(ROOT/"tools"))
from ProtectedPairTest import state
import owner_signing as solo
import protected_signing as dual


class OwnerReviewTest(unittest.TestCase):
    def setUp(self):
        self.pin="a"*64
        self.trust=solo.Enrollment(19,22,32,44,"1"*40,55)
        self.live=d=state(self.pin)
        d["actor"]=19
        d["environment"]["id"]=32
        d["environment"]["protection_rules"][0]["prevent_self_review"]=False
        d.update(stationVerified=True, accountVerified=True, branchHeadVerified=True,
                 oneTimeUseAvailable=True, ownerPolicyApproved=True, credentialsIsolated=True,
                 otaContinuityVerified=True, branchHead="1"*40, approvalHistoryRun=123, runStartedAt=7)
        rules=json.loads((ROOT/"docs/distribution/frozen-signing.json").read_text())
        d["ruleset"]=dict(rules,id=55,source_type="Repository",source=dual.REPO)
        user=dict(type="User",id=19)
        d["workflowRun"]=dict(id=123,workflow_id=44,repository=dict(id=22,full_name=dual.REPO,
            owner=user.copy()),head_repository=dict(id=22),event="workflow_dispatch",head_branch=dual.BRANCH,
            path=solo.WORKFLOW,head_sha="1"*40,status="in_progress",conclusion=None,run_attempt=1,
            actor=user.copy(),triggering_actor=user.copy())
        d["approvals"]=[dict(user=user,state="approved",comment=solo.confirmation(123,self.pin),
                             environments=[dict(name=dual.ENVIRONMENT,id=32)])]

    def test_compiled_pair_is_locked_before_owner_request(self):
        import tempfile
        from unittest.mock import patch
        from zipfile import ZipFile
        import verify_private_candidate as policy
        import restore_858 as stage
        with tempfile.TemporaryDirectory() as tmp:
            root=Path(tmp)
            first,second=root/"reviewed.apk",root/"reviewed-recovery.apk"
            def write(path,body):
                with ZipFile(path,"w") as archive:
                    archive.writestr("AndroidManifest.xml",b"fixture")
                    archive.writestr("classes.dex",body)
                    archive.writestr("resources.arsc",b"fixture")
            write(first,b"regular")
            write(second,b"undo")
            def record():
                return dict(scope="private-868-1100",source=policy.SOURCE_1100,
                    recoverySource=stage.BASE_868,regular=policy.sha(first),recovery=policy.sha(second))
            pair=record()
            # A synthetically self-consistent review never meets real build pins.
            with self.assertRaises(ValueError): stage.checked_inventories_868(root,pair)
            rows=[policy.rights_inventory(policy.contents(p)) for p in (first,second)]
            pins=tuple((row["payloadCount"],row["payloadDigest"]) for row in rows)
            with patch.object(stage,"REVIEWED_PAYLOADS_868",pins):
                self.assertEqual(stage.checked_inventories_868(root,pair),rows[0])
                with self.assertRaises(ValueError):
                    stage.checked_inventories_868(root,dict(pair,recoverySource=stage.BASE))
                write(second,b"unreviewed")
                for bad in (pair,record()):
                    with self.assertRaises(ValueError): stage.checked_inventories_868(root,bad)
                write(second,b"undo")
                write(first,b"unreviewed")
                with self.assertRaises(ValueError): stage.checked_inventories_868(root,record())

    def test_owner_policy_is_separate_and_inert(self):
        result=solo.preflight(self.trust,self.live,self.pin,11)
        self.assertEqual(result,dict(manualReviewMatched=True,approvedForSigning=False,
                                     approvedForInstall=False,publicUpload=False))
        with self.assertRaises(ValueError):
            dual.check_permit(self.live,self.pin,11)
        with self.assertRaises(ValueError):
            solo.preflight(self.trust,self.live,self.pin,30)
        with self.assertRaises(ValueError):
            solo.preflight(self.trust,self.live,"b"*64,11)

    def test_owner_run_consumed_once_across_workers_and_restart(self):
        from concurrent.futures import ThreadPoolExecutor
        import tempfile
        self.live["signingAuthorized"]=True
        with tempfile.TemporaryDirectory() as work:
            folder=Path(work).resolve()
            def worker(_):
                return solo.OwnerRunAuthority(self.trust,lambda: self.live,folder,lambda:11)
            with self.assertRaises(ValueError):
                worker(0).consume(124,self.pin)
            folder.chmod(0o750)
            with self.assertRaises(ValueError):
                worker(0).consume(123,self.pin)
            folder.chmod(0o700)
            self.assertFalse(any(folder.iterdir()))
            with ThreadPoolExecutor(max_workers=4) as threads:
                self.assertEqual(sum(threads.map(lambda n:worker(n).consume(123,self.pin),range(8))),1)
            self.assertFalse(worker(0).consume(123,self.pin))
            marker,=folder.iterdir()
            self.assertEqual(marker.read_text().strip(),self.pin)
            marker.write_bytes(b"")  # interrupted write is still consumed
            self.assertFalse(worker(0).consume(123,self.pin))
            self.pin="b"*64
            self.live["approvedReview"]=self.pin
            self.live["approvals"][0]["comment"]=solo.confirmation(123,self.pin)
            self.assertFalse(worker(0).consume(123,self.pin))

    def test_reject_substitutions(self):
        changes=[
            ("environment.id",33),("environment.can_admins_bypass",True),
            ("environment.protection_rules.0.prevent_self_review",True),
            ("environment.protection_rules.0.reviewers",[dict(type="User",reviewer=dict(id=19))]*2),
            ("policies.branch_policies.0.name","codex/*"),
            ("ruleset.bypass_actors",[{}]),("ruleset.enforcement","evaluate"),
            ("ruleset.conditions.ref_name.include",["refs/heads/main"]),
            ("ruleset.rules",[{"type":"deletion"},{"type":"non_fast_forward"}]),
            ("ruleset.source","fork/repo"),("ruleset.id",56),("runStartedAt",10),
            ("workflowRun.actor.id",20),("workflowRun.triggering_actor.id",20),
            ("workflowRun.repository.owner.type","Bot"),("workflowRun.repository.id",23),
            ("workflowRun.head_repository.id",23),("workflowRun.event","push"),
            ("workflowRun.head_sha","2"*40),("workflowRun.head_branch","main"),
            ("workflowRun.path",".github/workflows/android.yml"),("workflowRun.run_attempt",2),
            ("workflowRun.status","completed"),("workflowRun.workflow_id",45),
            ("approvals",[]),("approvals",self.live["approvals"]*2),
            ("approvals.0.user.id",20),("approvals.0.state","rejected"),
            ("approvals.0.comment",""),("approvals.0.comment",solo.confirmation(124,self.pin)),
            ("approvals.0.comment",solo.confirmation(123,"f"*64)),("approvals.0.environments.0.id",33),
            ("approvalHistoryRun",122),("branchHead","2"*40),("reviewer",20),("actor",20)]
        changes.extend((k,False) for k,v in self.live.items() if v is True)
        for field,value in changes:
            item=target=deepcopy(self.live)
            *keys,last=field.split(".")
            for part in keys:
                target=target[int(part) if part.isdigit() else part]
            target[last]=value
            with self.subTest(field=field), self.assertRaises(ValueError):
                solo.preflight(self.trust,item,self.pin,11)
        print("Owner review: refused",len(changes),"invalid combinations, no authorization")


def exercise_pair(bundle, pin, tools):
    from unittest.mock import Mock
    fixture = OwnerReviewTest()
    fixture.setUp()
    owner = fixture.live
    owner["approvedReview"] = pin
    owner["approvals"][0]["comment"] = solo.confirmation(owner["run"], pin)
    authority = Mock()
    authority.current.return_value = owner
    result = solo.verify_reviewed_pair(fixture.trust, authority, bundle, tools, pin, lambda:11)
    fixture.assertTrue(result["stagedPairChecked"])
    fixture.assertFalse(result["approvedForSigning"] or result["approvedForInstall"])
    for other in (dict(owner, live=False),dict(owner, approvals=[])):
        authority.current.side_effect = [owner, other]
        with fixture.assertRaises(ValueError):
            solo.verify_reviewed_pair(fixture.trust, authority, bundle, tools, pin, lambda:11)
    authority.consume.assert_not_called()
    print("Owner review: exact staged pair, revocation and withdrawn approval checked without key access")


def exercise_owner_signing(bundle,pin,tools,key):
    """Reuse the throwaway PKCS12 and APK pair from the isolated CI rehearsal."""
    import os
    import secrets
    import time
    from unittest.mock import patch
    import restore_858 as origins
    import subprocess
    import tempfile
    from unittest.mock import Mock
    import signing_restoration as gate
    from verify_private_candidate import require, sha

    fixture = OwnerReviewTest()
    fixture.setUp()
    owner = fixture.live
    now=int(time.time())
    owner.update(runStartedAt=now-4,approvedAt=now-2,expiresAt=now+300)
    owner.update(approvedReview=pin, signingAuthorized=True, separateEncryptedCopy=True,
                 recoveryAccessVerified=True, originalSourceDisconnected=True,
                 restoredInIsolation=True, challengeCurrent=True)
    # Build exactly the record bound to the reviewed synthetic pair, not
    # a receipt provided by the Gradle process or by a workflow input.
    record=json.loads((bundle/"review.json").read_bytes())
    profile=gate.policy.rights_inventory(gate.policy.contents(bundle/"reviewed.apk"))
    checks={k:record[k] for k in ("environmentProtected","reviewedWorkflow","noPublicUpload",
            "codesChecked","contentCleared","scopedClientConfig","originConfirmed")}
    checks.update(profile)
    from restore_858 import origin_for
    _,original,live,undo=origin_for("868")
    stage=dict(executionRevision=fixture.trust.revision,original=original,installed=list(live),
        target=list(gate.policy.RESERVED),recovery=list(undo),approvedForSigning=False,
        approvedForInstall=False,publicUpload=False,build=record,**profile)
    args=(fixture.trust,123,now-4,now+300,stage)
    request=solo.owner_request_868(*args,checks)
    fixture.assertFalse(request["approvedForSigning"] or request["approvedForInstall"])
    fixture.assertNotEqual(request["reviewSha256"],pin)
    with fixture.assertRaises(ValueError):
        solo.owner_request_868(*args,dict(checks,originConfirmed=False))
    with fixture.assertRaises(ValueError):
        solo.owner_request_868(*args,dict(checks,payloadDigest="0"*64))
    pin=request["reviewSha256"]
    owner["approvedReview"]=pin
    owner["approvals"][0]["comment"]=request["comment"]
    access=Mock()
    def read():
        return solo.approved_record_868(fixture.trust,access,stage,checks,time.time)
    for wrong in (dict(owner,signingAuthorized=False),dict(owner,approvals=[]),
                  dict(owner,expiresAt=29),dict(owner,run=124)):
        access.current.return_value=wrong
        with fixture.assertRaises(ValueError):
            read()
    access.current.return_value=owner
    stage["build"]=dict(record,regular="e"*64)
    with fixture.assertRaises(ValueError):
        read()
    stage["build"]=record
    raw=read()
    access.consume.assert_not_called()
    import shutil
    fresh=bundle.parent/"owner-input"
    fresh.mkdir(mode=0o700)
    for name in dual.INPUTS:
        if name!="review.json":
            shutil.copyfile(bundle/name,fresh/name)
    (fresh/"review.json").write_bytes(raw)
    fixture.assertEqual(sha(fresh/"review.json"),pin)
    shutil.copyfile(bundle/"signed.apk",fresh/"signed.apk")
    bundle=fresh
    drill=gate.Drill(secrets.token_bytes(32),pin,123,now-1,now+299)
    cert=(bundle/"signer.der").read_bytes()
    require(key.name=="reviewed.p12" and key.parent==bundle.parent and
            not any(k.startswith(("ANDROID_KEY","NOVAREHAB_FIREBASE")) for k in os.environ),
            "synthetic signing only")
    original=(ROOT/"tools"/"RestoredKeyProof.java").read_text()
    originalPin=original.split('String SIGNER="')[1].split('"')[0]
    require(originalPin!=gate.policy.HISTORICAL and gate.policy.SOURCE_1100 in original,"fixture only")
    java=bundle.parent/"RestoredKeyProof.java"
    java.write_text(original.replace(originalPin,gate.policy.HISTORICAL))
    runner=bundle.parent/"FixtureProof.java"
    runner.write_text("""
import java.nio.file.*;
class FixtureProof {
    public static void main(String[] args) throws Exception {
        char[] a=System.getenv("SYNTHETIC_PASS").toCharArray(), b=a.clone();
        byte[] sig=RestoredKeyProof.prove(Path.of("restored.p12").toRealPath(),
            a,b,System.in.readAllBytes(),args[0]);
        for(char[] chars:new char[][]{a,b}) for(char c:chars) if(c!=0) throw new AssertionError();
        System.out.write(sig);
    }
}
""")
    # Only the disposable lab certificate is substituted. Prove a different
    # file, with the original fixture path absent during proof generation.
    subprocess.run(["javac","--release","17",java,runner],cwd=bundle.parent,check=True)
    restored=bundle.parent/"restored.p12"
    shutil.copyfile(key,restored)
    restored.chmod(0o600)
    def prove(message):
        disconnected=bundle.parent/"disconnected-test-store"
        key.rename(disconnected)
        try:
            return subprocess.check_output(["java","-cp",".","FixtureProof",request["comment"]],
                cwd=bundle.parent,input=message,stderr=subprocess.DEVNULL,timeout=20,
                env={"PATH":os.environ["PATH"],"SYNTHETIC_PASS":os.environ["SYNTHETIC_PASS"]})
        finally:
            disconnected.rename(key)
    signature=prove(drill.message())
    for bad in (b"unrelated",drill.message()[:-1],drill.message()+b"x",drill.message()+b"\n",drill.message().replace(b"11289",b"11291"),
                gate.Drill(drill.nonce,pin,122,now-1,now+299).message(),
                gate.Drill(drill.nonce,pin,123,now-60,now-10).message()):
        with fixture.assertRaises(subprocess.CalledProcessError):
            prove(bad)
    key.chmod(0o600)
    def passwords():
        return (os.environ["SYNTHETIC_PASS"],)*2
    android=dual.AndroidPairSigner(tools,key,"fixture",passwords,pin)
    fixture.assertEqual(android.public_certificate_der(),cert)
    # The bundle contains a reference signed.apk for the later comparison.
    # Check overwrite refusal separately from rejection of a wrong input hash.
    staged=bundle/"reviewed.apk"
    output=bundle/"signed.apk"
    previous=sha(output)
    with fixture.assertRaises(ValueError):
        android.sign(staged,output,sha(staged),gate.policy.HISTORICAL)
    fixture.assertEqual(sha(output),previous)
    with tempfile.TemporaryDirectory() as isolated:
        import shutil
        original=Path(isolated)/staged.name
        shutil.copyfile(staged,original)
        with fixture.assertRaises(ValueError):
            android.sign(original,Path(isolated)/output.name,"0"*64,gate.policy.HISTORICAL)
        shutil.copyfile(bundle/"review.json",original.parent/"review.json")
        swapped=dual.AndroidPairSigner(tools,key,"fixture",passwords,"c"*64)
        with fixture.assertRaises(ValueError):
            swapped.sign(original,Path(isolated)/output.name,sha(original),gate.policy.HISTORICAL)
        fixture.assertFalse((Path(isolated)/output.name).exists())
    # The protected service consumes the actual three-file stage_868 output.
    source=bundle.parent/"gradle-only"
    source.mkdir(mode=0o700)
    for name in dual.INPUTS[:3]:
        shutil.copyfile(bundle/name,source/name)
    for mode in ("no-permission","wrong-proof","wrong-stage","replay","revoked","complete"):
        authority=Mock()
        authority.current.return_value=dict(owner,signingAuthorized=mode!="no-permission")
        audit=bundle.parent/("audit-"+mode)
        audit.mkdir(mode=0o700)
        ledger=solo.OwnerRunAuthority(fixture.trust,authority.current,audit.resolve(),time.time)
        authority.consume.side_effect=ledger.consume
        if mode=="replay":
            fixture.assertTrue(ledger.consume(123,pin))
        signer=Mock()
        signer.public_certificate_der.side_effect=android.public_certificate_der
        def sign(src,dst,digest,fingerprint):
            android.sign(src,dst,digest,fingerprint)
            if mode=="revoked":
                authority.current.return_value["signingAuthorized"]=False
        signer.sign.side_effect=sign
        with tempfile.TemporaryDirectory() as output:
            root=Path(output)
            def attempt():
                return gate.sign_owner_868(fixture.trust,authority,source,root,tools,drill,
                    cert,b"invalid" if mode=="wrong-proof" else signature,signer,time.time,
                    stage=stage,checks=dict(checks,originConfirmed=mode!="wrong-stage"))
            if mode=="complete":
                def complete():
                    return gate.restore_and_sign_868(fixture.trust,authority,source,root,tools,cert,
                        prove,signer,time.time,stage=stage,checks=checks)
                with fixture.assertRaises(ValueError):
                    complete()
                rows=[gate.policy.rights_inventory(gate.policy.contents(source/f)) for f in dual.INPUTS[1:3]]
                pins=tuple((row["payloadCount"],row["payloadDigest"]) for row in rows)
                with patch.object(gate,"OWNER_WORKFLOW",(19,22,44,55,"1"*40)), \
                     patch.object(origins,"REVIEWED_PAYLOADS_868",pins):
                    authority.current.return_value["originalSourceDisconnected"]=False
                    with fixture.assertRaises(ValueError):
                        complete()
                    authority.consume.assert_not_called()
                    authority.current.return_value["originalSourceDisconnected"]=True
                    result=complete()
                print("PASS isolated copy challenge, original unavailable, approval scope and pair signing")
                receipt=result["packageReceipt"]
                fixture.assertTrue(result["signedPairChecked"])
                fixture.assertFalse(result["approvedForInstall"] or result["publicUpload"])
                fixture.assertEqual([receipt[k][2] for k in ("installed","target","recovery")],
                                    [11056,11288,11289])
                fixture.assertEqual({p.name for p in (root/"pair").iterdir()},set(dual.OUTPUTS)|{"package.json"})
                file=root/"pair"/"package.json"
                fixture.assertEqual(file.stat().st_mode & 0o777,0o600)
                fixture.assertEqual(json.loads(file.read_bytes()),receipt)
                fixture.assertEqual(sha(file),result["packageReceiptSha256"])
                for name,field in zip(dual.OUTPUTS,("signedSha256","recoverySha256")):
                    fixture.assertEqual(sha(root/"pair"/name),receipt[field])
                fixture.assertEqual(signer.sign.call_count,2)
            else:
                with fixture.assertRaises(ValueError):
                    attempt()
                fixture.assertEqual(signer.sign.call_count,int(mode=="revoked"))
                fixture.assertEqual(signer.public_certificate_der.call_count,int(mode=="revoked"))
                fixture.assertFalse(any(root.iterdir()))
            if mode in ("no-permission","wrong-proof","wrong-stage"):
                authority.consume.assert_not_called()
            else:
                authority.consume.assert_called_once_with(123,pin)
    print("PASS 868 owner pair: exact request, expiry, substituted pair, proof, separate permission, one consumption, revocation after first, atomic package.json with both APKs")


if __name__=="__main__":
    unittest.main()
