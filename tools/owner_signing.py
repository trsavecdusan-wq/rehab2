"""F1 single-owner review contract, v1. No credential, HTTP or workflow entry point.

Only a protected host may supply the immutable enrollment and live API evidence.
The normal two-person signer cannot select this policy through a dispatch input.
"""
from dataclasses import dataclass
import re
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
