"""Only disposable test data. No repository signing secret or APK build."""
from dataclasses import replace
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
