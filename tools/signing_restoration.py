"""F1 1100: verify a restored signer's public proof and bind it to a private pair.

An independently trusted host supplies the fresh challenge, custody facts and
current enrollment. Never accept those from the package or from the prover.
No handling of keystores, signing credentials, network or installation.
"""
from dataclasses import dataclass
import hashlib
from pathlib import Path
import re
import subprocess
import tempfile

import owner_signing
import verify_private_candidate as policy
from verify_private_candidate import require


@dataclass(frozen=True)
class Drill:
    # Nonce comes from a fresh 32-byte random challenge at the trusted host.
    nonce: bytes
    review_sha: str
    run: int
    issued: int
    until: int

    def message(self):
        require(type(self.nonce) is bytes and len(self.nonce)==32 and any(self.nonce),
                "invalid challenge")
        require(isinstance(self.review_sha, str) and re.fullmatch("[a-f0-9]{64}",self.review_sha)
                and self.review_sha != "0"*64, "invalid review")
        require(all(type(i) is int and i>0 for i in (self.run,self.issued,self.until)) and
                self.issued < self.until <= self.issued+3600, "invalid time or run")
        return ("NovaRehab/restore-proof/v1\n" + owner_signing.REPO + "\n" +
                policy.SOURCE_1100 + "\ncom.rehab2/11288/11289\n" + self.review_sha +
                f"\n{self.run}\n{self.issued}\n{self.until}\n{self.nonce.hex()}\n").encode("ascii")


def check_proof(drill, state, certificate_der, signature, now):
    """Successful signature verification alone cannot prove storage independence."""
    require(type(drill) is Drill, "trusted challenge required")
    message=drill.message()
    require(type(now) is int and drill.issued <= now < drill.until and
            drill.run == state["run"] and drill.review_sha == state["approvedReview"] and
            state["runStartedAt"] <= drill.issued and drill.until <= state["expiresAt"],
            "stale or unrelated restoration")
    for flag in ("separateEncryptedCopy","recoveryAccessVerified","originalSourceDisconnected",
                 "restoredInIsolation","challengeCurrent"):
        require(state.get(flag) is True,"missing private rehearsal evidence")
    require(type(certificate_der) is bytes and 0 < len(certificate_der) <= 16384 and
            hashlib.sha256(certificate_der).hexdigest()==policy.HISTORICAL,
            "wrong signing certificate")
    require(type(signature) is bytes and 0 < len(signature) <= 16384, "invalid signature")
    # OpenSSL sees the pinned public certificate, public key and signature only.
    try:
        with tempfile.TemporaryDirectory() as work:
            public=Path(work)/"public.pem"
            proof=Path(work)/"proof.sig"
            key=subprocess.run(["openssl","x509","-inform","DER","-pubkey","-noout"],
                input=certificate_der,stdout=subprocess.PIPE,stderr=subprocess.DEVNULL,
                timeout=10,check=True)
            public.write_bytes(key.stdout)
            proof.write_bytes(signature)
            subprocess.run(["openssl","dgst","-sha256","-verify",str(public),"-signature",str(proof)],
                input=message,stdout=subprocess.DEVNULL,stderr=subprocess.DEVNULL,
                timeout=10,check=True)
    except (OSError,subprocess.SubprocessError):
        raise ValueError("restored signing identity not verified") from None


def verify_owner_handoff(trust, authority, folder, tools, drill, certificate_der, signature, clock):
    """Read-only check before any future owner signing. Never grants authority."""
    require(type(drill) is Drill, "trusted challenge required")

    class WithRestoration:
        def current(self):
            state=authority.current()
            check_proof(drill,state,certificate_der,signature,int(clock()))
            return state

    result=owner_signing.verify_reviewed_pair(
        trust,WithRestoration(),folder,tools,drill.review_sha,clock)
    require(int(clock()) < drill.until, "expired during review")
    require(result["approvedForSigning"] is False and result["approvedForInstall"] is False,
            "no authorization in restoration check")
    return dict(result,restorationProofMatched=True)


def sign_owner_868(trust, authority, folder, private_root, tools, drill,
                   certificate_der, signature, signer, clock, *, stage, checks):
    """Private host only. No dispatch switch, raw key, upload or install path.
    The host supplies the enrolled workflow, live owner authorization and
    durable atomic consume(run, review). Preflight or a drill alone cannot sign.
    """
    from protected_signing import _publish_pair
    require(type(drill) is Drill, "trusted challenge required")

    def current():
        state = authority.current()
        now = int(clock())
        owner_signing.preflight(trust, state, drill.review_sha, now)
        require(state.get("signingAuthorized") is True, "explicit owner signing permission required")
        check_proof(drill, state, certificate_der, signature, now)
        require(drill.issued >= state["approvedAt"] and int(clock()) < drill.until,
                "fresh post-approval proof required")
        return owner_signing._execution(state, drill.review_sha, int(clock()))

    # Rebuild the approval from live host evidence, not from caller-supplied
    # review.json or a certificate packaged by the Gradle job.
    current()
    raw=owner_signing.approved_record_868(trust, authority, stage, checks, clock)
    require(hashlib.sha256(raw).hexdigest()==drill.review_sha,"different restoration approval")
    return _publish_pair(folder, private_root, tools, drill.review_sha, authority, signer,
                         clock, current, scope="private-868-1100", owner_inputs=(raw,certificate_der))


OWNER_WORKFLOW = (275805248,1234275142,462150082,30091022,"4db32cd976f9c9e5d0a4f36be002aaac7d81a356")


def restore_and_sign_868(trust, authority, folder, private_root, tools, certificate_der,
                         restored_proof, signer, clock, *, stage, checks):
    """Protected host only. The offline operator receives just the fixed
    challenge and returns its proof, never the keystore or credentials.
    Custody, live approval and durable consumption remain independent.
    """
    import secrets
    from restore_858 import checked_inventories_868
    require(type(trust) is owner_signing.Enrollment and
            (trust.owner,trust.repository,trust.workflow,trust.ruleset,trust.revision)==
            OWNER_WORKFLOW,
            "wrong protected workflow")
    require(type(certificate_der) is bytes and 0<len(certificate_der)<=16384 and
            hashlib.sha256(certificate_der).hexdigest()==policy.HISTORICAL,
            "wrong independent public certificate")
    raw=owner_signing.approved_record_868(trust,authority,stage,checks,clock)
    pin=hashlib.sha256(raw).hexdigest()
    inventory=checked_inventories_868(folder,stage["build"])
    require(all(stage[k]==v for k,v in inventory.items()),"changed compiled pair")
    state=authority.current()
    now=int(clock())
    owner_signing.preflight(trust,state,pin,now)
    require(state.get("signingAuthorized") is True and all(state.get(k) is True for k in
            ("separateEncryptedCopy","originalSourceDisconnected","restoredInIsolation")),
            "isolated recovery unavailable")
    drill=Drill(secrets.token_bytes(32),pin,state["run"],now,state["expiresAt"])
    signature=restored_proof(drill.message())
    # The host must independently observe recovery access and freshness;
    # neither the callback nor its response can set either permission.
    return sign_owner_868(trust,authority,folder,private_root,tools,drill,
                          certificate_der,signature,signer,clock,stage=stage,checks=checks)
