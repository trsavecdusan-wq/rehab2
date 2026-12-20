"""Read GitHub control metadata only. No deployment, policy changes or secret APIs."""
import json
import os
import urllib.error
import urllib.request

from protected_signing import REPO, ENVIRONMENT, BRANCH, environment_check

ENV = "environments/" + ENVIRONMENT
POLICIES = ENV + "/deployment-branch-policies?per_page=100"
BRANCHES = {key:"branches/" + name for key,name in (
    ("reserved",BRANCH), ("development","codex/development-package-f-g"), ("default","main"))}


class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, *args, **kwargs):
        return None


def get(path):
    if path not in (ENV, POLICIES, *BRANCHES.values()):
        raise ValueError("unapproved endpoint")
    req = urllib.request.Request("https://api.github.com/repos/"+REPO+"/"+path,
        headers={"Accept":"application/vnd.github+json", "User-Agent":"private-policy-check",
                 "Authorization":"Bearer "+os.environ["POLICY_READ_TOKEN"]}, method="GET")
    try:
        with urllib.request.build_opener(NoRedirect()).open(req, timeout=15) as response:
            data=json.loads(response.read(512*1024))
            return (200,data) if isinstance(data,dict) else (0,{})
    except urllib.error.HTTPError as error:
        return error.code,{}
    except (OSError,ValueError):
        return 0,{}


def report(fetch):
    status,env=fetch(ENV)
    code,rules=fetch(POLICIES)
    result={"environment_status":status, "branches_status":code,
            "name":env.get("name")==ENVIRONMENT, "policy_confirmed":False,
            "signing_allowed":False, "station_verified":False}
    result["admins_blocked"]=(env.get("can_admins_bypass") is False
                              if type(env.get("can_admins_bypass")) is bool else None)
    review=[p for p in (env.get("protection_rules") or []) if p.get("type")=="required_reviewers"]
    result["review_required"]=len(review)==1 and bool(review[0].get("reviewers"))
    result["self_review_blocked"]=len(review)==1 and review[0].get("prevent_self_review") is True
    policy=env.get("deployment_branch_policy") or {}
    result["custom_only"]=policy.get("custom_branch_policies") is True and policy.get("protected_branches") is False
    rows=rules.get("branch_policies") or []
    result["one_exact_pattern"]=rules.get("total_count")==1 and len(rows)==1 and rows[0].get("name")==BRANCH
    result["branch_type"]=len(rows)==1 and rows[0].get("type")=="branch"
    if status==code==200:
        try:
            environment_check(env,rules)
            result["policy_confirmed"]=True
        except (ValueError,TypeError,KeyError):
            pass
    for name,path in BRANCHES.items():
        http,branch=fetch(path)
        result[name+"_status"]=http
        result[name+"_protected"]=branch.get("protected") is True if http==200 else None
    return result


if __name__=="__main__":
    if (os.getenv("GITHUB_REPOSITORY")!=REPO or os.getenv("GITHUB_ACTIONS")!="true" or
        os.getenv("GITHUB_REF")!="refs/heads/codex/development-package-f-g"):
        raise SystemExit("Hosted development job only")
    print("POLICY_METADATA",json.dumps(report(get),sort_keys=True))
    print("Inspection only. No installation, signing or release authorization.")
