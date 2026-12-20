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

    def test_unknown_does_not_pass(self):
        self.env.pop("can_admins_bypass")
        result=self.inspect()
        self.assertIsNone(result["admins_blocked"])
        self.assertFalse(result["policy_confirmed"])
        for code in (0,403,404):
            self.assertFalse(check.report(lambda path:(code,{}))["policy_confirmed"])

    def test_disallow_other_paths(self):
        for path in ("actions/secrets","actions/variables","environments","/","../actions"):
            with self.assertRaises(ValueError):
                check.get(path)


if __name__=="__main__":
    unittest.main()
