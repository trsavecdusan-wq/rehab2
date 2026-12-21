from pathlib import Path
import sys
import json
import unittest

sys.path.insert(0,str(Path(__file__).resolve().parents[2]/"tools"))
import signing_policy_report as check


class PolicyTest(unittest.TestCase):
    def setUp(self):
        self.rule=dict(type="required_reviewers",prevent_self_review=True,
                       reviewers=[dict(type="User",reviewer=dict(id=7,login="private-name"))])
        self.env=dict(name=check.ENVIRONMENT,can_admins_bypass=False,
                      deployment_branch_policy=dict(custom_branch_policies=True,protected_branches=False),
                      protection_rules=[self.rule])
        self.policy=dict(total_count=1,branch_policies=[dict(name=check.BRANCH,type="branch")])

    def inspect(self):
        def fixture(path):
            if path==check.ENV:
                return 200,self.env
            if path==check.POLICIES:
                return 200,self.policy
            if path in check.RULES.values():
                return 200,[{"type":"deletion"},{"type":"non_fast_forward"}]
            self.assertIn(path,check.BRANCHES.values())
            return 404,{}
        result=check.report(fixture)
        self.assertNotIn("private-name",json.dumps(result))
        self.assertFalse(result["signing_allowed"] or result["station_verified"])
        return result

    def test_strict_rules_only(self):
        self.assertTrue(self.inspect()["policy_confirmed"])
        self.policy["branch_policies"][0]["type"]="tag"
        self.assertFalse(self.inspect()["policy_confirmed"])
        self.policy["branch_policies"][0]["type"]="branch"
        self.rule["prevent_self_review"]=False
        self.assertFalse(self.inspect()["policy_confirmed"])

    def test_owner_shape_does_not_grant_authority(self):
        def read(path):
            if path==check.ENV:
                return 200,self.env
            if path==check.POLICIES:
                return 200,self.policy
            if path in check.RULES.values():
                return 200,[{"type":t} for t in ("update","deletion","non_fast_forward")]
            return 200,{"protected":True}
        self.assertFalse(check.report(read,7,7)["owner_only_configuration"])
        self.rule["prevent_self_review"]=False
        result=check.report(read,7,7)
        self.assertTrue(result["owner_only_configuration"] and result["owner_branch_shape"])
        self.assertFalse(result["reserved_creation_blocked"])
        self.assertEqual(result["owner_review_status"],"STRUCTURE_ONLY")
        self.assertFalse(result["policy_confirmed"] or result["signing_allowed"])
        self.assertFalse(check.report(read,7,9)["owner_only_configuration"])
        self.rule["reviewers"].append(dict(type="User",reviewer=dict(id=9)))
        self.assertFalse(check.report(read,7,7)["owner_only_configuration"])

    def test_freeze_is_exact_and_independent_of_environment_visibility(self):
        types=("deletion","non_fast_forward","update")
        active=[dict(type=t,ruleset_id=91) for t in types]
        rule=dict(id=91,source_type="Repository",source=check.REPO,target="branch",
                  enforcement="active",bypass_actors=[],rules=active,
                  conditions={"ref_name":{"include":["refs/heads/"+check.BRANCH],"exclude":[]}})
        def fetch(path):
            if path==check.ENV: return 403,{}
            if path==check.POLICIES: return 200,self.policy
            if path in check.RULES.values(): return 200,active
            if path=="rulesets/91": return 200,rule
            return 404,{}
        def verify():
            result=check.report(fetch,7,7)
            self.assertEqual(result["owner_review_status"],"METADATA_UNAVAILABLE")
            self.assertFalse(result["signing_allowed"])
            return result
        self.assertTrue(verify()["single_freeze_rule"])
        self.assertTrue(verify()["freeze_exceptions_empty"])
        rule.pop("bypass_actors")
        self.assertIsNone(verify()["freeze_exceptions_empty"])
        rule["bypass_actors"]=[{}]
        self.assertFalse(verify()["freeze_exceptions_empty"])
        rule["conditions"]["ref_name"]["include"]=["refs/heads/codex/*"]
        self.assertFalse(verify()["single_freeze_rule"])

    def test_unknown_does_not_pass(self):
        self.env.pop("can_admins_bypass")
        result=self.inspect()
        self.assertIsNone(result["admins_blocked"])
        self.assertEqual(result["owner_review_status"],"INCOMPLETE")
        self.assertFalse(result["policy_confirmed"])
        for code in (0,403,404):
            missing=check.report(lambda path:(code,{}))
            self.assertFalse(missing["policy_confirmed"] or missing["signing_allowed"])
            self.assertEqual(missing["owner_review_status"],"METADATA_UNAVAILABLE")

    def test_no_self_approval_or_inference_from_login(self):
        same=check.identity_summary({7},7,7)
        self.assertTrue(same["trigger_is_owner"] and same["owner_is_reviewer"])
        self.assertFalse(same["other_reviewer_available"])
        self.assertTrue(check.identity_summary({7},8,7)["other_reviewer_available"])
        self.assertIsNone(check.identity_summary({7},None,7)["trigger_is_owner"])
        self.assertIsNone(check.identity_summary(set(),7,7)["owner_is_reviewer"])
        self.assertIsNone(check.identity_summary({7},True,7)["other_reviewer_available"])

    def test_branch_proposals_are_narrow_and_inert(self):
        report=self.inspect()
        self.assertTrue(report["development_rules_present"])
        self.assertFalse(report["reserved_rules_present"])
        self.assertIsNone(check.report(lambda p:(403,{}))["default_rules_present"])
        root=Path(__file__).resolve().parents[2]/"docs"/"distribution"
        for name,targets,restrictions in [
            ("branch-history",["main","codex/development-package-f-g"],set()),
            ("reserve-signing",["codex/private-signing"],{"creation","update"})]:
            item=json.loads((root/(name+".json")).read_text())
            self.assertEqual(item["target"],"branch")
            self.assertEqual(item["enforcement"],"active")
            self.assertEqual(item["bypass_actors"],[])
            self.assertEqual(item["conditions"],{"ref_name":{"include":["refs/heads/"+b for b in targets],"exclude":[]}})
            self.assertEqual({rule["type"] for rule in item["rules"]},restrictions|{"deletion","non_fast_forward"})

    def test_disallow_other_paths(self):
        for path in ("actions/secrets","actions/variables","environments","/","../actions"):
            with self.assertRaises(ValueError):
                check.get(path)


if __name__=="__main__":
    unittest.main()
