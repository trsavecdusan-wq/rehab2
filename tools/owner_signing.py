"""F1 single-owner review contract, v1. No credential, HTTP or workflow entry point.

Only a protected host may supply the immutable enrollment and live API evidence.
The normal two-person signer cannot select this policy through a dispatch input.
"""
from dataclasses import dataclass
import re
import os
import stat
import remote_signing_review as review

from protected_signing import REPO, BRANCH, ENVIRONMENT, _reviewers, _execution
from verify_private_candidate import require

WORKFLOW = ".github/workflows/private-signing.yml"


def _id(value):
    return type(value) is int and value > 0


def _sha(value, length):
    require(isinstance(value, str) and len(value) == length and
            re.fullmatch("[0-9a-f]+", value) and value != "0"*length, "unbound digest")


@dataclass(frozen=True)
class Enrollment:
    """Private, out-of-band trust anchors. Never read from the released bundle."""
    owner: int
    repository: int
    environment: int
    workflow: int
    revision: str
    ruleset: int

    def __post_init__(self):
        require(all(_id(v) for v in (self.owner, self.repository, self.environment,
                                     self.workflow, self.ruleset)), "invalid enrollment")
        _sha(self.revision, 40)


def confirmation(run, review_sha):
    """Paste the public run-bound digest into the GitHub approval comment."""
    require(_id(run), "unknown run")
    _sha(review_sha, 64)
    return f"F1 {run} {review_sha}"


def _same_id(actual, expected):
    require(_id(actual) and actual == expected, "different identity")


def _owner(user, owner):
    require(user["type"] == "User", "owner must be human")
    _same_id(user["id"], owner)


def _locked(rule, trust):
    _same_id(rule["id"], trust.ruleset)
    require(rule["source_type"] == "Repository" and rule["source"] == REPO and
            rule["target"] == "branch" and rule["enforcement"] == "active" and
            rule["bypass_actors"] == [] and
            rule["conditions"] == {"ref_name":{"include":["refs/heads/"+BRANCH],"exclude":[]}},
            "branch policy not verified")
    require({"update", "deletion", "non_fast_forward"} <= {r["type"] for r in rule["rules"]},
            "branch must be immutable")


def preflight(trust, state, review_sha, now):
    """Check trusted live GitHub snapshots and pair binding. Issues no signing authority."""
    require(type(trust) is Enrollment and _id(now), "untrusted configuration")
    _sha(review_sha, 64)
    _execution(state, review_sha, now)
    for k in ("stationVerified","accountVerified","branchHeadVerified","ownerPolicyApproved",
              "oneTimeUseAvailable","credentialsIsolated","otaContinuityVerified"):
        require(state[k] is True, "owner prerequisites incomplete")
    env = state["environment"]
    _same_id(env["id"], trust.environment)
    users = _reviewers(env, state["policies"], prevent_self_review=False)
    require(users == {trust.owner}, "sole reviewer required")
    _locked(state["ruleset"], trust)
    run = state["workflowRun"]
    _same_id(run["id"], state["run"])
    _same_id(run["workflow_id"], trust.workflow)
    _same_id(run["repository"]["id"], trust.repository)
    _same_id(run["head_repository"]["id"], trust.repository)
    require(run["repository"]["full_name"] == REPO and run["event"] == "workflow_dispatch"
            and run["head_branch"] == BRANCH and run["path"] == WORKFLOW
            and run["head_sha"] == trust.revision == state["executionCommit"] == state["branchHead"]
            and run["status"] == "in_progress" and run["conclusion"] is None, "wrong workflow")
    _same_id(run["run_attempt"], 1)
    _same_id(state["actor"], trust.owner)
    _same_id(state["reviewer"], trust.owner)
    for user in (run["actor"], run["triggering_actor"], run["repository"]["owner"]):
        _owner(user, trust.owner)
    # GET actions/runs/{id}/approvals, from this exact run, never from dispatch inputs.
    _same_id(state["approvalHistoryRun"], run["id"])
    approvals = state["approvals"]
    require(type(approvals) is list and len(approvals) == 1, "one recorded decision required")
    approval = approvals[0]
    _owner(approval["user"], trust.owner)
    require(approval["state"] == "approved" and
            approval["comment"] == confirmation(run["id"], review_sha) and
            len(approval["environments"]) == 1 and
            approval["environments"][0]["name"] == ENVIRONMENT, "wrong manual approval")
    _same_id(approval["environments"][0]["id"], trust.environment)
    require(_id(state["runStartedAt"]) and
            state["runStartedAt"] <= state["approvedAt"] <= now < state["expiresAt"] <=
            state["runStartedAt"] + 3600, "stale run")
    return dict(manualReviewMatched=True, approvedForSigning=False,
                approvedForInstall=False, publicUpload=False)


class OwnerRunAuthority:
    """One-use permit in the host's existing private audit directory.

    Use a single durable, owner-only Linux directory shared by all attempts.
    A hosted runner's temporary checkout is NOT durable. The host provides
    live GitHub observations and attests storage availability at preflight.
    A crash, incomplete write or later revocation never unlocks the same run.
    """
    def __init__(self, trust, current, directory, clock):
        self.trust, self.current = trust, current
        self.directory, self.clock = directory, clock

    def consume(self, run, pin):
        require(_id(run), "invalid execution")
        state = self.current()
        preflight(self.trust, state, pin, int(self.clock()))
        require(state["run"] == run and state.get("signingAuthorized") is True,
                "live permission required")
        root=self.directory
        require(root.is_absolute() and root.resolve(strict=True)==root, "private audit location required")
        directory=os.open(root,os.O_RDONLY | os.O_DIRECTORY | os.O_NOFOLLOW)
        try:
            meta=os.fstat(directory)
            require(meta.st_uid==os.getuid() and stat.S_IMODE(meta.st_mode)==0o700,
                    "private audit permissions required")
            # Scope by repository + run, never by a replaceable APK digest.
            name=f"owner-{self.trust.repository}-{run}.used"
            try:
                entry=os.open(name,os.O_WRONLY|os.O_CREAT|os.O_EXCL|os.O_NOFOLLOW,
                              0o600,dir_fd=directory)
            except FileExistsError:
                return False
            with os.fdopen(entry,"wb") as stream:
                stream.write((pin+"\n").encode("ascii"))
                stream.flush()
                os.fsync(stream.fileno())
            os.fsync(directory)
            return True
        finally:
            os.close(directory)


def verify_reviewed_pair(trust, authority, folder, tools, review_sha, clock):
    """Read-only rehearsal. The actual signer remains inaccessible in this module."""
    initial = authority.current()
    preflight(trust, initial, review_sha, int(clock()))
    identity = _execution(initial, review_sha, int(clock()))
    pair = review.verify(folder, review_sha, tools, int(clock()))
    final = authority.current()
    result = preflight(trust, final, review_sha, int(clock()))
    require(identity ==
            _execution(final, review_sha, int(clock())) and pair["pairChecked"] is True and
            pair["signedPairChecked"] is False, "review changed during verification")
    return dict(result, stagedPairChecked=True)


def _record_868(trust, run, start, end, stage, checks):
    """Only trusted host observations, never a dispatch payload or file from Gradle."""
    from restore_858 import origin_for
    from recovery_858_review import MAPPED_868
    require(type(trust) is Enrollment and _id(run) and _id(start) and _id(end) and
            start < end <= start+3600, "invalid owner review window")
    source, original, live, undo = origin_for("868")
    require(stage["executionRevision"]==trust.revision and stage["original"]==original and
            stage["installed"]==list(live) and stage["target"]==list(review.policy.RESERVED) and
            stage["recovery"]==list(undo) and _id(stage["payloadCount"]) and
            all(stage[k] is False for k in ("approvedForSigning","approvedForInstall","publicUpload")),
            "unexpected staging result")
    fields=("environmentProtected","reviewedWorkflow","noPublicUpload","codesChecked",
            "contentCleared","scopedClientConfig","originConfirmed")
    require(all(checks.get(k) is True for k in fields) and
            checks.get("payloadDigest")==stage["payloadDigest"] and
            checks.get("payloadCount")==stage["payloadCount"], "independent checks incomplete")
    _sha(stage["payloadDigest"],64)
    build=stage["build"]
    require(build["scope"]=="private-868-1100" and build["source"]==review.SOURCE and
            build["recoverySource"]==source and build["signer"]==review.policy.HISTORICAL and
            build["stageCertificate"] not in (review.policy.HISTORICAL, review.policy.DEBUG) and
            build["regular"]!=build["recovery"], "wrong private pair")
    result={k:build[k] for k in ("scope","source","recoverySource","signer",
                                  "regular","recovery","stageCertificate","recoveryDifference")}
    for k in ("regular","recovery","stageCertificate","recoveryDifference"):
        _sha(result[k],64)
    if "reviewed868CodeInventory" in build:
        require(build["reviewed868CodeInventory"]==result["recoveryDifference"]==MAPPED_868,
                "unexpected code inventory")
        result["reviewed868CodeInventory"]=MAPPED_868
    result.update({k:checks[k] for k in fields})
    result.update(ownerRun=run, ownerRevision=trust.revision, ownerWorkflow=trust.workflow,
                  ownerRepository=trust.repository, ownerEnvironment=trust.environment,
                  ownerRuleset=trust.ruleset, ownerId=trust.owner, original=original,
                  payloadDigest=stage["payloadDigest"],payloadCount=stage["payloadCount"],until=end)
    result["from"]=start
    return result


def _encoding(record):
    import json
    return json.dumps(record,sort_keys=True,separators=(",",":"),allow_nan=False).encode("ascii")


def owner_request_868(trust, run, start, end, stage, checks):
    """Commit to the exact future receipt. No permission, file or key is issued."""
    import hashlib
    record=_record_868(trust,run,start,end,stage,checks)
    pin=hashlib.sha256(_encoding(dict(record,signingAuthorized=True))).hexdigest()
    return dict(reviewSha256=pin,comment=confirmation(run,pin),regular=record["regular"],
                recovery=record["recovery"],until=end,approvedForSigning=False,
                approvedForInstall=False,publicUpload=False)


def approved_record_868(trust, authority, stage, checks, clock):
    """Reconstruct only after a live GitHub decision and separate host permission.
    The existing signer still verifies the actual files, restored identity and
    single-use permit. This function never consumes the owner's permission.
    """
    import hashlib
    state=authority.current()
    pin=state["approvedReview"]
    preflight(trust,state,pin,int(clock()))
    require(state.get("signingAuthorized") is True,"owner permission absent")
    record=_record_868(trust,state["run"],state["runStartedAt"],state["expiresAt"],stage,checks)
    record["signingAuthorized"]=state["signingAuthorized"]
    raw=_encoding(record)
    require(hashlib.sha256(raw).hexdigest()==pin,"approval does not cover this pair")
    return raw
