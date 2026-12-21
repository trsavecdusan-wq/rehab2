"""Read GitHub control metadata only. No deployment, policy changes or secret APIs."""
import json
import os
import urllib.error
import urllib.request
from urllib.parse import quote

from protected_signing import REPO, ENVIRONMENT, BRANCH, environment_check, _reviewers

ENV = "environments/" + ENVIRONMENT
POLICIES = ENV + "/deployment-branch-policies?per_page=100"
BRANCHES = {key:"branches/" + name for key,name in (
    ("reserved",BRANCH), ("development","codex/development-package-f-g"), ("default","main"))}

RULES = {k: "rules/branches/"+quote(path.removeprefix("branches/"), safe="")
         for k,path in BRANCHES.items()}


def identity_summary(users, actor_id, owner_id):
    """Report separation, never names, account IDs, permission or approval."""
    valid = all(type(i) is int and i>0 for i in (actor_id,owner_id))
    return dict(trigger_is_owner=actor_id==owner_id if valid else None,
                owner_is_reviewer=owner_id in users if valid and users else None,
                other_reviewer_available=bool(users-{actor_id}) if valid and users else None)


class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, *args, **kwargs):
        return None


def get(path):
    if path not in (ENV, POLICIES, *BRANCHES.values(), *RULES.values()):
        raise ValueError("unapproved endpoint")
    req = urllib.request.Request("https://api.github.com/repos/"+REPO+"/"+path,
        headers={"Accept":"application/vnd.github+json", "User-Agent":"private-policy-check",
                 "Authorization":"Bearer "+os.environ["POLICY_READ_TOKEN"]}, method="GET")
    try:
        with urllib.request.build_opener(NoRedirect()).open(req, timeout=15) as response:
            data=json.loads(response.read(512*1024))
            expected = list if path in RULES.values() else dict
            return (200,data) if isinstance(data,expected) else (0,{})
    except urllib.error.HTTPError as error:
        return error.code,{}
    except (OSError,ValueError):
        return 0,{}


def report(fetch, actor_id=None, owner_id=None):
    users=set()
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
    result["owner_only_configuration"]=False
    if status==code==200:
        try:
            if type(owner_id) is int and owner_id>0 and result["self_review_blocked"] is False:
                users=_reviewers(env,rules,prevent_self_review=False)
                result["owner_only_configuration"]=users=={owner_id}
        except (ValueError,TypeError,KeyError):
            pass
        try:
            users=environment_check(env,rules)
            result["policy_confirmed"]=True
        except (ValueError,TypeError,KeyError):
            pass
    for name,path in BRANCHES.items():
        http,branch=fetch(path)
        result[name+"_status"]=http
        result[name+"_protected"]=branch.get("protected") is True if http==200 else None
        # A protected flag alone does not say which rules apply. This endpoint
        # can also evaluate the reserved name before the branch exists.
        status,active=fetch(RULES[name])
        needed={"deletion","non_fast_forward"}
        if name=="reserved":
            needed.add("update")
            result["reserved_creation_blocked"]=(any(r.get("type")=="creation" for r in active
                                                   if isinstance(r,dict))
                                                   if status==200 and isinstance(active,list) else None)
        result[name+"_rules_status"]=status
        result[name+"_rules_present"]=(needed<={r.get("type") for r in active if isinstance(r,dict)}
                                        if status==200 and isinstance(active,list) else None)
    result.update(identity_summary(users,actor_id,owner_id))
    # A read-only view of the effective rules does not prove that the bypass list
    # is empty. Do not equate this structure with permission to handle any key.
    result["owner_branch_shape"]=(result["reserved_status"]==200 and
                                  result["reserved_protected"] is True and
                                  result["reserved_rules_present"] is True)
    # Distinguish stale/missing evidence from a confirmed policy failure.
    # This is intentionally not an authorization decision.
    if status != 200 or code != 200:
        result["owner_review_status"]="METADATA_UNAVAILABLE"
    elif result["admins_blocked"] is None or type(owner_id) is not int or owner_id<=0:
        result["owner_review_status"]="INCOMPLETE"
    elif not result["owner_only_configuration"]:
        result["owner_review_status"]="OWNER_RULE_NOT_MATCHED"
    elif result["reserved_status"]==404:
        result["owner_review_status"]="NO_SIGNING_BRANCH"
    elif not result["owner_branch_shape"]:
        result["owner_review_status"]="BRANCH_RULES_NOT_CONFIRMED"
    else:
        result["owner_review_status"]="STRUCTURE_ONLY"
    return result


if __name__=="__main__":
    if (os.getenv("GITHUB_REPOSITORY")!=REPO or os.getenv("GITHUB_ACTIONS")!="true" or
        os.getenv("GITHUB_REF")!="refs/heads/codex/development-package-f-g"):
        raise SystemExit("Hosted development job only")
    print("POLICY_METADATA",json.dumps(report(get,int(os.getenv("GITHUB_ACTOR_ID") or 0),
                                         int(os.getenv("GITHUB_REPOSITORY_OWNER_ID") or 0)),sort_keys=True))
    print("Inspection only. No installation, signing or release authorization.")
