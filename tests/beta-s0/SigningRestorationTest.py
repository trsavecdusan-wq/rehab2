"""Only disposable test data. No repository signing secret or APK build."""
from dataclasses import replace
import base64
from pathlib import Path
import hashlib
import os
import secrets
import subprocess
import sys
import tempfile
import unittest
from unittest.mock import Mock, patch

sys.path.insert(0,str(Path(__file__).resolve().parents[2]/"tools"))
import OwnerReviewTest as fixture
import signing_restoration as gate


class SigningIdentityTest(unittest.TestCase):
    def test_only_disposable_identity_no_key_material_in_output(self):
        if any(k.startswith(("ANDROID_KEY","NOVAREHAB_FIREBASE")) for k in os.environ):
            self.fail("disposable runner required")
        source=Path(__file__).resolve().parents[2]/"tools/SigningIdentity.java"
        program=source.read_text()
        self.assertEqual(program.count(gate.policy.HISTORICAL),1)
        with tempfile.TemporaryDirectory() as work:
            folder=Path(work)
            secret=secrets.token_hex(18)
            base={"PATH":os.environ["PATH"],"LANG":"C.UTF-8","HOME":work}
            def run(args,env=base):
                return subprocess.run(args,cwd=work,env=env,stdin=subprocess.DEVNULL,
                        stdout=subprocess.PIPE,stderr=subprocess.PIPE,timeout=35)
            def check(args,env,status,message):
                result=run(["java","-cp",work,"SigningIdentity",*args],env)
                self.assertEqual((result.returncode,result.stdout,result.stderr)==
                                 (status,(message+"\n").encode(),b""),True,"unexpected validator result")
            def compile_for(pin):
                src=folder/source.name
                src.write_text(program.replace(gate.policy.HISTORICAL,pin))
                self.assertEqual(run(["javac","--release","17",str(src)]).returncode,0)
            for fmt in ("JKS","PKCS12"):
                ks=folder/(fmt+".jks")
                env=dict(base,DISPOSABLE=secret)
                common=["-keystore",str(ks),"-alias","disposable","-storepass:env","DISPOSABLE"]
                self.assertEqual(run(["keytool","-genkeypair","-noprompt","-keyalg","RSA",
                        "-storetype",fmt,"-keypass:env","DISPOSABLE","-validity","1",
                        "-dname","CN=Fixture",*common],env).returncode,0)
                data=ks.read_bytes()
                der=run(["keytool","-exportcert",*common],env)
                self.assertEqual(der.returncode,0)
                pin=hashlib.sha256(der.stdout).hexdigest()
                self.assertNotEqual(pin,gate.policy.HISTORICAL)
                # Isolated subprocess only. No token, checkout credential or external API.
                config=dict(base,ANDROID_KEY_ALIAS="disposable",ANDROID_KEYSTORE_PASSWORD=secret,
                    ANDROID_KEY_PASSWORD=secret,ANDROID_KEYSTORE_BASE64=base64.b64encode(data).decode(),
                    GITHUB_ACTIONS="true",GITHUB_REPOSITORY="trsavecdusan-wq/rehab2",
                    GITHUB_REF="refs/heads/codex/private-signing",GITHUB_EVENT_NAME="workflow_dispatch",
                    GITHUB_RUN_ATTEMPT="1",GITHUB_REF_PROTECTED="true",RUNNER_ENVIRONMENT="github-hosted",
                    GITHUB_REPOSITORY_OWNER="fixture",GITHUB_ACTOR="fixture",GITHUB_TRIGGERING_ACTOR="fixture")
                step=["--protected-check"]
                compile_for(gate.policy.HISTORICAL)
                check(step,config,2,"HOLD")
                compile_for(pin)
                check(step,config,0,"IDENTITY_AND_ACCESS_MATCH_ONLY")
                for name in ("ANDROID_KEYSTORE_PASSWORD","ANDROID_KEY_PASSWORD","ANDROID_KEY_ALIAS",
                             "ANDROID_KEYSTORE_BASE64","GITHUB_REF","GITHUB_REF_PROTECTED",
                             "GITHUB_RUN_ATTEMPT","GITHUB_TRIGGERING_ACTOR","RUNNER_ENVIRONMENT"):
                    check(step,dict(config,**{name:"invalid"}),2,"HOLD")
                if fmt=="JKS":
                    check(["--public-hint",str(ks)],base,2,"PUBLIC_MATCH_UNVERIFIED")
                    link=folder/"link.jks"
                    link.symlink_to(ks)
                    check(["--public-hint",str(link)],base,2,"INCONCLUSIVE")
                self.assertEqual(ks.read_bytes()==data,True,"archive changed")


class Restoration(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        if any(k.startswith(("ANDROID_KEY","NOVAREHAB_FIREBASE")) for k in os.environ):
            raise RuntimeError("only disposable fixtures allowed")
        cls.drill=gate.Drill(secrets.token_bytes(32),"a"*64,123,10,30)
        with tempfile.TemporaryDirectory() as work:
            def command(*args, data=b""):
                return subprocess.run(["openssl",*args],cwd=work,input=data,check=True,
                    stdout=subprocess.PIPE,stderr=subprocess.DEVNULL,timeout=20).stdout
            cls.der=command("req","-new","-x509","-newkey","rsa:2048","-nodes","-days","1",
                            "-subj","/CN=Disposable","-keyout","only-test.pem","-outform","DER")
            cls.sig=command("dgst","-sha256","-sign","only-test.pem",data=cls.drill.message())
        cls.digest=hashlib.sha256(cls.der).hexdigest()
        if cls.digest==gate.policy.HISTORICAL:
            raise RuntimeError("unexpected identity")

    def setUp(self):
        owner=fixture.OwnerReviewTest()
        owner.setUp()
        self.trust=owner.trust
        self.state=owner.live
        self.flags=("separateEncryptedCopy","recoveryAccessVerified","originalSourceDisconnected",
                    "restoredInIsolation","challengeCurrent")
        self.state.update(dict.fromkeys(self.flags,True))

    def test_historical_pin_is_mandatory(self):
        with self.assertRaises(ValueError):
            gate.check_proof(self.drill,self.state,self.der,self.sig,11)

    def test_binding_and_deadlines(self):
        with patch.object(gate.policy,"HISTORICAL",self.digest):
            gate.check_proof(self.drill,self.state,self.der,self.sig,11)
            for change in (dict(nonce=secrets.token_bytes(32)),dict(run=124),
                           dict(review_sha="b"*64),dict(issued=9),dict(until=29)):
                with self.assertRaises(ValueError):
                    gate.check_proof(replace(self.drill,**change),self.state,self.der,self.sig,11)
            for now in (9,30):
                with self.assertRaises(ValueError):
                    gate.check_proof(self.drill,self.state,self.der,self.sig,now)
            with self.assertRaises(ValueError):
                gate.check_proof(self.drill,self.state,self.der,self.sig[:-1],11)
            for flag in self.flags:
                with self.assertRaises(ValueError):
                    gate.check_proof(self.drill,dict(self.state,**{flag:False}),self.der,self.sig,11)

    def test_live_owner_binding_and_withdrawal(self):
        import signing_policy_report as live
        from copy import deepcopy
        source=self.state
        path="actions/runs/123"
        server={live.ENV:source["environment"],live.POLICIES:source["policies"],
                "rulesets/55":source["ruleset"],live.BRANCHES["reserved"]:dict(
                    name=live.BRANCH,protected=True,commit=dict(sha=self.trust.revision)),
                path+"/approvals":source["approvals"],
                path:dict(source["workflowRun"],run_started_at="1970-01-01T00:00:07Z")}
        def current():
            return live.current_owner(self.trust,lambda:source,self.drill.review_sha,lambda:11)
        with patch.object(live,"get",side_effect=lambda key:(200,deepcopy(server[key]))) as api:
            original=current()
            self.assertEqual(api.call_count,6)
            self.assertNotIn("signingAuthorized",original)
            for key,field,value in ((live.BRANCHES["reserved"],"protected",False),
                                    (path,"run_attempt",2),(path,"run_started_at","1970-01-01T00:00:08Z"),
                                    (path,"status","completed"),("rulesets/55","bypass_actors",[{}])):
                old=server[key][field]
                server[key][field]=value
                with self.assertRaises(ValueError):
                    current()
                server[key][field]=old
            server[path+"/approvals"]=[dict(source["approvals"][0],state="rejected")]
            with self.assertRaises(ValueError):
                current()
            self.assertEqual(original["approvals"][0]["state"],"approved")
        with patch.object(live,"get",return_value=(403,{})), self.assertRaises(ValueError):
            current()
        for bad in ("actions/runs/123/logs","actions/runs/123/approvals?x","rulesets/55/../secrets"):
            with self.assertRaises(ValueError):
                live.get(bad)

    def test_hidden_exceptions_require_separate_same_revision(self):
        import signing_policy_report as live
        full=dict(self.state["ruleset"],updated_at="current",created_at="previous",node_id="rule-55")
        hidden={k:v for k,v in full.items() if k!="bypass_actors"}
        record=dict(rule=full,observedAt=10,run=123,review=self.drill.review_sha)
        def resolve(rule=hidden,observed=record,now=11):
            observe=None if observed is None else lambda ident,run,pin:observed
            return live._complete_rule(rule,observe,self.trust,123,self.drill.review_sha,7,lambda:now)
        self.assertEqual(resolve(),full)
        for other in (None,dict(record,run=124),dict(record,review="f"*64),dict(record,observedAt=6),
                      dict(record,observedAt=12),dict(record,rule=hidden),
                      dict(record,rule=dict(full,bypass_actors=[{}]))):
            with self.assertRaises(ValueError):
                resolve(observed=other)
        for altered in (dict(hidden,updated_at="newer"),dict(hidden,node_id="other"),
                        dict(hidden,conditions={}),dict(full,bypass_actors=[{}])):
            with self.assertRaises(ValueError):
                resolve(rule=altered)
        with self.assertRaises(ValueError):
            resolve(now=911)

    def test_owner_handoff_never_signs(self):
        live=Mock()
        live.current.return_value=self.state
        def verify():
            return gate.verify_owner_handoff(self.trust,live,None,None,self.drill,self.der,self.sig,lambda:11)
        # Only the existing APK byte inspection is stubbed. Exercise the real
        # manual owner and public proof checks on both sides of that boundary.
        with patch.object(gate.policy,"HISTORICAL",self.digest), patch.object(
            gate.owner_signing.review,"verify",return_value=dict(pairChecked=True,signedPairChecked=False)):
            result=verify()
            self.assertTrue(result["restorationProofMatched"] and result["manualReviewMatched"])
            self.assertFalse(result["approvedForSigning"] or result["approvedForInstall"] or result["publicUpload"])
            for revoked in (dict(challengeCurrent=False),dict(approvals=[]),dict(run=124)):
                live.current.side_effect=[self.state,dict(self.state,**revoked)]
                with self.assertRaises(ValueError):
                    verify()
        live.consume.assert_not_called()


if __name__=="__main__":
    unittest.main()
