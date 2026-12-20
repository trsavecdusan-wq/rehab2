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


if __name__=="__main__":
    unittest.main()
