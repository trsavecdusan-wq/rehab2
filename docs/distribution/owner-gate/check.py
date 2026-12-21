"""Live read-only policy and offline dispatch contract. No key access or deployment."""
import copy, os, sys, time
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parent))
import gate as g

g.check(not any(k.startswith("ANDROID_KEY") for k in os.environ))
uid=g.policy(g.get)
print("Live owner environment and pinned repository rule confirmed.")
run=int(os.environ["GITHUB_RUN_ID"])
rev=os.environ["GITHUB_SHA"]
path="actions/runs/"+str(run)
real=g.get(path)
# Exercise the exact response format from this read-only run with synthetic
# dispatch and approval fields. No signing ref or credentials are required.
g.check(real["repository"]["id"]==g.REPOSITORY and g.owner(real["actor"]))
g.check(g.get("actions/workflows/"+str(g.WORKFLOW))["path"]==g.FILE)
data={path:dict(real,event="workflow_dispatch",path=g.FILE,head_branch=g.BRANCH,workflow_id=g.WORKFLOW),
      "branches/"+g.BRANCH:dict(name=g.BRANCH,protected=True,commit=dict(sha=rev)),
      path+"/approvals":[dict(user=real["actor"],environments=[dict(name=g.ENV,id=uid)],
                              comment="PREVERI",state="approved")]}
for k in ["environments/"+g.ENV,"environments/"+g.ENV+"/deployment-branch-policies?per_page=100","rulesets/"+str(g.RULE)]:
    data[k]=g.get(k)
now=g.instant(real["run_started_at"])+1
def check(d):
    return g.decision(d.__getitem__,run,rev,now)
g.check(check(data)=="identity")
for field,vals in [(path,dict(run_attempt=2,head_branch="main",head_sha="b"*40,event="push",status="completed")),
                   ("branches/"+g.BRANCH,dict(protected=False)),
                   ("rulesets/"+str(g.RULE),dict(bypass_actors=[{"actor_id":1}],enforcement="disabled")),
                   ("environments/"+g.ENV,dict(can_admins_bypass=True)),
                   ("approval",dict(user={"id":1},state="rejected",comment="",environments=[]))]:
    for k,v in vals.items():
        wrong=copy.deepcopy(data)
        item=wrong[path+"/approvals"][0] if field=="approval" else wrong[field]
        item[k]=v
        try: check(wrong)
        except (ValueError,TypeError,KeyError): continue
        raise AssertionError("incorrectly accepted decision")
data[path+"/approvals"][0]["comment"]="F1 "+str(run)+" "+"a"*64
g.check(check(data)=="host")
print("Identity check and host review are separate. Invalid decisions refused.")
