"""Live GitHub gate. Never receives a keystore, credential for signing, APK or patient data."""
import json, os, re, time, urllib.request
from datetime import datetime

REPO = "trsavecdusan-wq/rehab2"
BRANCH = "codex/private-signing"
ENV = "novarehab-private-signing"
OWNER = 275805248
REPOSITORY = 1234275142
RULE = 30091022
WORKFLOW = 462150082
FILE = ".github/workflows/private-signing.yml"

def check(ok):
    if not ok:
        raise ValueError("hold")

class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, *args):
        return None

def get(path):
    req=urllib.request.Request("https://api.github.com/repos/"+REPO+"/"+path,
          headers={"Authorization":"Bearer "+os.environ["POLICY_READ_TOKEN"],
                   "User-Agent":"REHAB-approval","Accept":"application/vnd.github+json"})
    with urllib.request.build_opener(NoRedirect()).open(req, timeout=15) as result:
        check(result.status==200 and 'rel="next"' not in result.headers.get("Link",""))
        return json.loads(result.read(524288))

def owner(u):
    return u["id"]==OWNER and u["type"]=="User" and u["login"]==REPO.split("/")[0]

def instant(s):
    d=datetime.fromisoformat(s.replace("Z","+00:00"))
    check(d.tzinfo is not None)
    return d.timestamp()

def policy(read):
    env=read("environments/"+ENV)
    check(env["name"]==ENV and env["can_admins_bypass"] is False)
    branch=env["deployment_branch_policy"]
    check(branch["custom_branch_policies"] is True and branch["protected_branches"] is False)
    p=read("environments/"+ENV+"/deployment-branch-policies?per_page=100")
    [allowed]=p["branch_policies"]
    check(p["total_count"]==1 and allowed["name"]==BRANCH and allowed["type"]=="branch")
    [guard]=[x for x in env["protection_rules"] if x["type"]=="required_reviewers"]
    [who]=guard["reviewers"]
    check(guard["prevent_self_review"] is False and who["type"]=="User" and owner(who["reviewer"]))
    rule=read("rulesets/"+str(RULE))
    # The read-only token can omit bypass_actors. Bind the exact rule revision
    # independently inspected with the owner's GitHub connection (zero bypasses).
    check(rule["source"]==REPO and rule["id"]==RULE and rule["source_type"]=="Repository" and
          rule["target"]=="branch" and rule["enforcement"]=="active" and
          instant(rule["updated_at"])==instant("2026-12-21T05:12:00.037+01:00") and
          ("bypass_actors" not in rule or rule["bypass_actors"]==[]) and
          rule["conditions"]=={"ref_name":{"include":["refs/heads/"+BRANCH],"exclude":[]}} and
          sorted(x["type"] for x in rule["rules"])==["deletion","non_fast_forward","update"])
    return env["id"]

def decision(read,run,rev,now):
    check(re.fullmatch("[0-9a-f]{40}",rev) and type(run) is int and run>0)
    environment=policy(read)
    branch=read("branches/"+BRANCH)
    check(branch["protected"] is True and branch["name"]==BRANCH and branch["commit"]["sha"]==rev)
    path="actions/runs/"+str(run)
    record=read(path)
    check(record["id"]==run and record["workflow_id"]==WORKFLOW and record["path"]==FILE and
          record["head_sha"]==rev and record["head_branch"]==BRANCH and record["run_attempt"]==1 and
          record["event"]=="workflow_dispatch" and record["status"]=="in_progress" and
          record["conclusion"] is None and 0<=now-instant(record["run_started_at"])<3600 and
          owner(record["actor"]) and owner(record["triggering_actor"]))
    for item in (record["repository"],record["head_repository"]):
        check(item["full_name"]==REPO and item["id"]==REPOSITORY and owner(item["owner"]))
    [approval]=read(path+"/approvals")
    [target]=approval["environments"]
    check(target["name"]==ENV and target["id"]==environment and
          approval["state"]=="approved" and owner(approval["user"]))
    comment=approval["comment"]
    if comment=="PREVERI":
        return "identity"
    # This never invokes a signer. The separate protected host must check
    # the exact review SHA, recovery drill and single-use grant independently.
    check(re.fullmatch("F1 "+str(run)+" [0-9a-f]{64}",comment) and not comment.endswith("0"*64))
    return "host"

def main():
    e=os.environ
    for name,val in dict(GITHUB_REPOSITORY=REPO,GITHUB_REF="refs/heads/"+BRANCH,
         GITHUB_REF_PROTECTED="true",GITHUB_EVENT_NAME="workflow_dispatch",GITHUB_RUN_ATTEMPT="1",
         GITHUB_ACTIONS="true",HOSTED="github-hosted",GITHUB_ACTOR=REPO.split("/")[0],
         GITHUB_TRIGGERING_ACTOR=REPO.split("/")[0]).items():
        check(e[name]==val)
    check(not any(k.startswith("ANDROID_KEY") for k in e))
    def live():
        return decision(get,int(e["GITHUB_RUN_ID"]),e["GITHUB_SHA"],time.time())
    mode=live()
    if mode=="host":
        print("Review window for the enrolled signing host only. No signing or distribution here.",flush=True)
        for _ in range(10):
            time.sleep(30)
            check(live()=="host")
    with open(e["GITHUB_OUTPUT"],"a") as out:
        print("mode="+mode,file=out)

if __name__=="__main__":
    try:
        main()
    except Exception:
        raise SystemExit("HOLD: could not verify the protected run and exact manual decision.") from None
