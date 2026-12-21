"""Read GitHub control metadata only. No deployment, policy changes or secret APIs."""
import json
import os
import re
from datetime import datetime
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
    run_info = re.fullmatch(r"(?:rulesets/[1-9][0-9]{0,18}|actions/runs/[1-9][0-9]{0,18}(?:/approvals)?)",path)
    if path not in (ENV, POLICIES, *BRANCHES.values(), *RULES.values()) and not run_info:
        raise ValueError("unapproved endpoint")
    req = urllib.request.Request("https://api.github.com/repos/"+REPO+"/"+path,
        headers={"Accept":"application/vnd.github+json", "User-Agent":"private-policy-check",
                 "Authorization":"Bearer "+os.environ["POLICY_READ_TOKEN"]}, method="GET")
    try:
        with urllib.request.build_opener(NoRedirect()).open(req, timeout=15) as response:
            if 'rel="next"' in response.headers.get("Link",""):
                return 0,{}
            raw=response.read(512*1024+1)
            if len(raw)>512*1024:
                return 0,{}
            data=json.loads(raw)
            expected = list if path in RULES.values() or path.endswith("/approvals") else dict
            return (200,data) if isinstance(data,expected) else (0,{})
    except urllib.error.HTTPError as error:
        return error.code,{}
    except (OSError,ValueError):
        return 0,{}


def _complete_rule(rule, independent_review, trust, run, pin, started, clock):
    """The Actions read token normally cannot see bypass_actors.
    A second, live repository administration observation may supply the
    full rule only for this approval. Never accept a cached 'no bypass' bit.
    """
    from verify_private_candidate import require
    if "bypass_actors" in rule:
        require(rule["bypass_actors"]==[], "signing rule has exceptions")
        return rule
    require(callable(independent_review), "missing privileged ruleset evidence")
    observed=independent_review(trust.ruleset,run,pin)
    now=int(clock())
    require(type(observed) is dict and observed.get("run")==run and observed.get("review")==pin and
            type(observed.get("observedAt")) is int and started <= observed["observedAt"] <= now
            and now-observed["observedAt"]<=900,"unbound or expired ruleset evidence")
    full=observed.get("rule")
    keys=("id","source","source_type","name","target","enforcement","node_id","created_at",
          "updated_at","conditions","rules")
    require(type(full) is dict and full.get("bypass_actors")==[] and
            all(k in rule and rule[k] and rule[k]==full.get(k) for k in keys),
            "different signing rule or missing exception list")
    return full


def current_owner(trust, evidence, pin, clock, *, independent_review=None):
    """Live provider for OwnerRunAuthority on the protected host only.

    evidence() is the independent host, never a request, workflow input or
    bundle. It retains responsibility for custody, OTA, source review, the
    approval timestamp and its own explicit permission. No grant is issued
    here. Every call replaces ALL GitHub observations, including revocations.
    """
    import owner_signing as owner
    from verify_private_candidate import require
    require(type(trust) is owner.Enrollment, "missing enrollment")
    facts=dict(evidence())
    owner._sha(pin,64)
    run=facts["run"]
    require(owner._id(run) and facts["approvedReview"]==pin and
            facts["executionCommit"]==trust.revision, "wrong execution")

    def read(path,kind=dict):
        status,body=get(path)
        require(status==200 and type(body) is kind,"incomplete GitHub evidence")
        return body

    path=f"actions/runs/{run}"
    env=read(ENV)
    policies=read(POLICIES)
    rule=_complete_rule(read(f"rulesets/{trust.ruleset}"),independent_review,trust,run,pin,
                        facts["runStartedAt"],clock)
    branch=read(BRANCHES["reserved"])
    require(branch["name"]==BRANCH and branch["protected"] is True and
            branch["commit"]["sha"]==trust.revision,"unprotected signing revision")
    approvals=read(path+"/approvals",list)
    current=read(path)
    require(len(approvals)==1 and approvals[0]["state"]=="approved","expected one live decision")
    start=current["run_started_at"]
    require(re.fullmatch(r"[0-9]{4}-[0-9]{2}-[0-9]{2}T[0-9]{2}:[0-9]{2}:[0-9]{2}Z",start) and
            int(datetime.fromisoformat(start.replace("Z","+00:00")).timestamp())==facts["runStartedAt"],
            "run time mismatch")
    facts.update(environment=env,policies=policies,ruleset=rule,workflowRun=current,
                 branchHead=branch["commit"]["sha"],approvalHistoryRun=run,approvals=approvals,
                 actor=current["actor"]["id"],reviewer=approvals[0]["user"]["id"])
    owner.preflight(trust,facts,pin,int(clock()))
    return facts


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
    effective=[]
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
            effective=active if status==200 and isinstance(active,list) else []
            result["reserved_creation_blocked"]=(any(r.get("type")=="creation" for r in active
                                                   if isinstance(r,dict))
                                                   if status==200 and isinstance(active,list) else None)
        result[name+"_rules_status"]=status
        result[name+"_rules_present"]=(needed<={r.get("type") for r in active if isinstance(r,dict)}
                                        if status==200 and isinstance(active,list) else None)
    # Resolve the source of the effective restrictions before freezing the
    # only branch revision. Combined rules from unrelated sources do not count.
    result["single_freeze_rule"]=False
    result["freeze_exceptions_empty"]=None
    if result["reserved_rules_present"]:
        ids={r.get("ruleset_id") for r in effective if isinstance(r,dict)
             and r.get("type") in ("deletion","non_fast_forward","update")}
        if len(ids)==1:
            rule_id=ids.pop()
            if type(rule_id) is int and rule_id>0:
                code,rule=fetch(f"rulesets/{rule_id}")
                if code==200 and type(rule) is dict:
                    result["freeze_exceptions_empty"]=(rule["bypass_actors"]==[]
                        if isinstance(rule.get("bypass_actors"),list) else None)
                    result["single_freeze_rule"]=(
                        rule.get("source_type")=="Repository" and rule.get("source")==REPO and
                        rule.get("target")=="branch" and rule.get("enforcement")=="active" and
                        rule.get("id")==rule_id and rule.get("conditions")==
                        {"ref_name":{"include":["refs/heads/"+BRANCH],"exclude":[]}} and
                        isinstance(rule.get("rules"),list) and
                        {r.get("type") for r in rule["rules"] if isinstance(r,dict)}==
                        {"deletion","non_fast_forward","update"})
    result.update(identity_summary(users,actor_id,owner_id))
    # A read-only view of the effective rules does not prove that the bypass list
    # is empty. Do not equate this structure with permission to handle any key.
    result["owner_branch_shape"]=(result["reserved_status"]==200 and
                                  result["reserved_protected"] is True and
                                  result["reserved_rules_present"] is True)
    # Distinguish stale/missing evidence from a confirmed policy failure.
    # This is intentionally not an authorization decision.
    if result["environment_status"] != 200 or result["branches_status"] != 200:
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
