"""Hosted fixture only, no release code, accounts, retained artifacts or upload."""
import os
import secrets
from pathlib import Path
import tempfile
import subprocess
import sys
import re
import zipfile

sys.path.insert(0, str(Path("tools").resolve()))
import verify_private_candidate as policy


def rejected(fn, *args):
    try:
        fn(*args)
    except (ValueError, subprocess.CalledProcessError):
        return
    raise AssertionError(fn.__name__ + " accepted invalid evidence")


def check_full_stage_contract(root,bundle,tools,cert,record):
    # Reuse the two disposable signed APKs. No third application or live config.
    import hashlib
    import json
    import shutil
    from unittest import mock
    import restore_858 as origins
    import remote_signing_review as review
    workspace=root/"work"
    workspace.mkdir()
    for name in ("previous","candidate"):
        (workspace/name/".git").mkdir(parents=True)
    config=dict(project_info=dict(project_id="fixture",project_number="42"),
                client=[dict(client_info=dict(mobilesdk_app_id="1:42:android:abc",
                  android_client_info=dict(package_name="com.rehab2")),api_key=[dict(current_key="placeholder")])])
    def pin(raw):
        return hashlib.sha256(raw.encode()).hexdigest()
    raw=json.dumps(config)
    for wrong in (dict(config,private_key="forbidden"),dict(config,client=config["client"]*2),
                  dict(config,project_info=dict(project_id="fixture",project_number="17"))):
        item=json.dumps(wrong)
        rejected(origins._client_config,item,pin(item))
    rejected(origins._client_config,raw,"0"*64)
    data=dict(GITHUB_ACTIONS="true",RUNNER_ENVIRONMENT="github-hosted",
        GITHUB_REPOSITORY="trsavecdusan-wq/rehab2",GITHUB_REF="refs/heads/codex/private-signing",
        GITHUB_REF_PROTECTED="true",GITHUB_RUN_ATTEMPT="1",GITHUB_EVENT_NAME="workflow_dispatch",
        GITHUB_SHA="b"*40,GITHUB_ACTOR="trsavecdusan-wq",GITHUB_TRIGGERING_ACTOR="trsavecdusan-wq",
        GITHUB_WORKSPACE=str(workspace),NOVAREHAB_FIREBASE_CONFIG_JSON=raw,
        ANDROID_HOME=str(tools.parents[1]),JAVA_HOME="/unused",PATH="/usr/bin:/bin",GITHUB_TOKEN="not-a-token")
    directory=root/"handoff"
    directory.mkdir(mode=0o700)
    args=(workspace,bundle/"original.apk",directory,pin(raw),data["GITHUB_SHA"])
    builds=[]
    def invoke(cmd,*,cwd,env,**options):
        policy.require("GITHUB_TOKEN" not in env and "ANDROID_KEYSTORE_BASE64" not in env,"inherited secrets")
        if cmd[0]=="gradle":
            policy.require(cmd[-1]=="app:assembleRelease" and "--no-daemon" in cmd,"release build")
            builds.append(cwd.name)
            output=cwd/"app/build/outputs/apk/release/app-release.apk"
            output.parent.mkdir(exist_ok=True,parents=True)
            shutil.copyfile(bundle/("reviewed.apk" if cwd.name=="candidate" else "reviewed-recovery.apk"),output)
        else:
            policy.require(cmd[0]=="keytool" and "NOVAREHAB_FIREBASE_CONFIG_JSON" not in env,"stage tool")
        return subprocess.CompletedProcess(cmd,0,stdout=b"temporary certificate")
    def preview(stage,sdk,identity,regular,undo,difference,*,mapped):
        policy.require(mapped and identity==hashlib.sha256(b"temporary certificate").hexdigest()
                       and regular==record["regular"] and undo==record["recovery"] and sdk==tools,
                       "wrong stage identity or APK")
        build={key:record[key] for key in ("scope","source","recoverySource","regular","recovery")}
        return dict(approvedForInstall=False,approvedForSigning=False,build=build)
    with mock.patch.dict(os.environ,data,clear=True), mock.patch.object(origins,"prepare") as prep, \
         mock.patch.object(origins,"run",return_value=""), mock.patch.object(policy,"inspect",return_value=origins.LIVE_868), \
         mock.patch.object(subprocess,"run",side_effect=invoke), mock.patch.object(review,"preview_868",side_effect=preview) as gate:
        for denied in (dict(GITHUB_REF="refs/heads/main"),dict(ANDROID_KEYSTORE_BASE64="never"),
                       dict(GITHUB_RUN_ATTEMPT="2"),dict(GITHUB_REF_PROTECTED="false")):
            with mock.patch.dict(os.environ,denied):
                rejected(origins.stage_868,*args)
        prep.assert_not_called()
        gate.side_effect=ValueError("rejected staged pair")
        rejected(origins.stage_868,*args)
        policy.require(not any(directory.iterdir()),"partial output")
        gate.side_effect=preview
        # The real Android inventory must reject even this internally valid
        # synthetic pair. The rejected run must never leave a transferable APK.
        rejected(origins.stage_868,*args)
        policy.require(not any(directory.iterdir()),"unreviewed fixture leaked")
        rows=[policy.rights_inventory(policy.contents(bundle/name))
              for name in ("reviewed.apk","reviewed-recovery.apk")]
        pins=tuple((row["payloadCount"],row["payloadDigest"]) for row in rows)
        builds.clear()
        with mock.patch.object(origins,"REVIEWED_PAYLOADS_868",pins):
            result=origins.stage_868(*args)
        policy.require(builds==["candidate","previous"] and result["payloadCount"]>0 and
            not result["approvedForSigning"] and not result["approvedForInstall"] and
            {p.name for p in (directory/"stage").iterdir()}=={"original.apk","reviewed.apk","reviewed-recovery.apk"},
            "unexpected release handoff")
        rejected(origins.stage_868,*args)
    print("PASS 868 full staging contract: isolated inputs, release order, no partial handoff")


def exercise(root):
    sdk = Path(os.environ["ANDROID_HOME"])
    tools = sdk / "build-tools/34.0.0"
    jar = sdk / "platforms/android-34/android.jar"
    require = policy.require
    run = policy.run
    os.environ["SYNTHETIC_PASS"] = secrets.token_hex(18)
    src = root / "Synthetic.java"
    src.write_text("public class Synthetic {}", encoding="ascii")
    run("javac", "--release", "8", src)
    run(tools / "d8", "--min-api", "21", "--lib", jar, "--output", root, root/"Synthetic.class")

    def key(label):
        ks = root/(label+".p12")
        run("keytool", "-genkeypair", "-noprompt", "-keyalg", "RSA", "-keysize", "2048",
            "-storetype", "PKCS12", "-alias", "fixture", "-keystore", ks, "-validity", "2",
            "-storepass:env", "SYNTHETIC_PASS", "-dname", "CN=Synthetic "+label)
        return ks

    def sign(package, ks, label):
        output = root/(label+".apk")
        run(tools/"apksigner", "sign", "--ks", ks, "--ks-pass", "env:SYNTHETIC_PASS",
            "--v4-signing-enabled", "false", "--out", output, package)
        info = run(tools/"apksigner", "verify", "--print-certs", output)
        cert = re.search(r"certificate SHA-256 digest: ([0-9a-f]{64})", info)[1]
        return output, cert

    def fixture(label, attr="", payload=b"synthetic", version="1.2.1094", code=11282):
        xml = root/"AndroidManifest.xml"
        xml.write_text('<manifest xmlns:android="http://schemas.android.com/apk/res/android" '
                       f'package="com.rehab2" android:versionCode="{code}" android:versionName="{version}">'
                       '<uses-sdk android:minSdkVersion="21" android:targetSdkVersion="34"/>'
                       '<application '+attr+'/></manifest>', encoding="ascii")
        unsigned = root/(label+"-raw.apk")
        aligned = root/(label+"-aligned.apk")
        run(tools/"aapt", "package", "-f", "-M", xml, "-I", jar, "-F", unsigned)
        with zipfile.ZipFile(unsigned, "a") as pkg:
            pkg.write(root/"classes.dex", "classes.dex")
            pkg.writestr("assets/test", payload)
        run(tools/"zipalign", "-f", "4", unsigned, aligned)
        return aligned

    first, second = key("stage"), key("reviewed")
    stage, cert = sign(fixture("normal"), first, "first")
    signed, other = sign(stage, second, "second")
    require(cert != other and policy.HISTORICAL not in (cert, other), "only synthetic certs")
    fingerprint = policy.sha(stage)
    policy.source_check(policy.SOURCE, stage, cert, fingerprint, tools)
    policy.signed_check(stage, signed, other, tools)
    rejected(policy.source_check, "f"*40, stage, cert, fingerprint, tools)
    rejected(policy.source_check, policy.SOURCE, stage, cert, "0"*64, tools)
    rejected(policy.source_check, policy.SOURCE, stage, policy.HISTORICAL, fingerprint, tools)
    rejected(policy.signed_check, stage, signed, cert, tools)
    for attr in ("debuggable", "testOnly"):
        bad, _ = sign(fixture(attr, 'android:'+attr+'="true"'), first, attr)
        rejected(policy.source_check, policy.SOURCE, bad, cert, policy.sha(bad), tools)
    changed, _ = sign(fixture("change", payload=b"different"), second, "change")
    rejected(policy.signed_check, stage, changed, other, tools)
    source = ("com.rehab2", "1.2.1000", 11188)
    rollback = (*source[:2], 11283)
    policy.rollback_check(source, rollback)
    for bad in (source, policy.TARGET, (*source[:2],11284), ("com.other",source[1],11283),
                (source[0],"1.2.1092",11283)):
        rejected(policy.rollback_check, source, bad)
    rejected(policy.rollback_check, policy.TARGET, rollback)
    rejected(policy.rollback_check, (*source[:2],11189), rollback)
    live, _ = sign(fixture("live", version=source[1], code=source[2]), second, "old")
    undo, _ = sign(fixture("undo", version=source[1], code=rollback[2]), second, "restore")
    digest = policy.sha(undo)
    pair = policy.recovery_pair(live, undo, digest, tools, other)
    require(pair["installed"] == list(source) and pair["recovery"] == list(rollback)
            and pair["installedSha256"] == policy.sha(live) and pair["recoverySha256"] == digest,
            "wrong recovery handoff")
    rejected(policy.recovery_pair, live, undo, "0"*64, tools, other)
    rejected(policy.recovery_pair, live, undo, digest, tools, cert)
    rejected(policy.recovery_pair, live, live, policy.sha(live), tools, other)
    # Exercise Android build-tools on real, disposable manifests. The old
    # numbers are test inputs, not assertions about installed versions.
    _, version, regular = policy.RESERVED
    package = fixture("slot", version=version, code=regular)
    temp, _ = sign(package, first, "isolated")
    approved, _ = sign(temp, second, "isolated-copy")
    policy.source_check("e"*40, temp, cert, policy.sha(temp), tools, ("e"*40, policy.RESERVED))
    policy.signed_check(temp, approved, other, tools, policy.RESERVED)
    for n in (858, 868, 1092, 1096, 1098):
        old = "1.2."+str(n)
        origin, _ = sign(fixture("source"+str(n), version=old, code=10188+n), second, "live"+str(n))
        recovery, _ = sign(fixture("restore"+str(n), version=old, code=regular+1), second, "undo"+str(n))
        metadata = policy.recovery_pair(origin, recovery, policy.sha(recovery), tools, other, policy.RESERVED)
        require(re.fullmatch("[a-f0-9]{64}",metadata["recoveryDifference"]), "missing difference")
        if n in (858,868):
            # Exercise the protected, read-only CLI with disposable certificates only.
            import json
            import shutil
            import remote_signing_review as review
            import restore_858 as origins
            import unittest.mock as mock
            bundle=root/f"temporary-review-{n}"
            bundle.mkdir()
            staged_undo,_=sign(recovery,first,f"staged-rollback-{n}")
            for path,name in [(origin,"original"),(temp,"reviewed"),(staged_undo,"reviewed-recovery"),
                              (approved,"signed"),(recovery,"signed-recovery")]:
                shutil.copyfile(path,bundle/(name+".apk"))
            subprocess.run(["keytool","-exportcert","-keystore",second,"-alias","fixture",
                            "-storepass:env","SYNTHETIC_PASS","-file",bundle/"signer.der"],check=True)
            record=dict(scope=f"private-{n}-1100",source=review.SOURCE,recoverySource=origins.origin_for(str(n))[0],
                        signer=other,stageCertificate=cert,regular=policy.sha(temp),recovery=policy.sha(staged_undo),
                        recoveryDifference=metadata["recoveryDifference"],environmentProtected=True,
                        reviewedWorkflow=True,noPublicUpload=True,codesChecked=True,contentCleared=True,
                        scopedClientConfig=True,originConfirmed=True,signingAuthorized=True,until=30)
            record["from"]=10
            receipt=bundle/"review.json"
            receipt.write_text(json.dumps(record))
            pin=policy.sha(receipt)
            rejected(review.verify,bundle,pin,tools,11)
            with mock.patch.object(policy,"HISTORICAL",other), mock.patch.object(origins,"ORIGIN" if n==858 else "ORIGIN_868",policy.sha(origin)):
                rejected(review.verify,bundle,"0"*64,tools,11)
                rejected(review.verify,bundle,pin,tools,30)
                require(not review.verify(bundle,pin,tools,11)["signedPairChecked"],"stage only")
                import OwnerReviewTest
                OwnerReviewTest.exercise_pair(bundle,pin,tools)
                import ProtectedPairTest
                ProtectedPairTest.exercise(bundle,pin,tools,second)
                if n == 868:
                    # Review must work before an owner has authorized any key
                    # access. Supply only the historical and two staged APKs.
                    with tempfile.TemporaryDirectory() as private:
                        folder=Path(private)
                        for name in ("original.apk","reviewed.apk","reviewed-recovery.apk"):
                            shutil.copyfile(bundle/name,folder/name)
                        before=set(folder.iterdir())
                        args=(folder,tools,cert,record["regular"],record["recovery"])
                        view=review.preview_868(*args,record["recoveryDifference"])
                        require([view[k][2] for k in ("installed","target","recovery")]==[11056,11288,11289]
                                and not any(view[k] for k in ("approvedForSigning","approvedForInstall","publicUpload"))
                                and "signingAuthorized" not in view["build"]
                                and all(record[k]==v for k,v in view["build"].items()),"owner preview scope")
                        rejected(review.preview_868,*args,"0"*64)
                        rejected(review.preview_868,folder,tools,other,*args[3:],record["recoveryDifference"])
                        require(set(folder.iterdir())==before,"no writes during preview")
                        print("PASS 868 pre-approval: no keystore, no owner receipt, wrong digest and signer refused")
                    # The standalone verifier must forward the reviewed inventory
                    # to the same strict comparator, never ignore a changed .profm.
                    import recovery_858_review as mapping
                    cli=(origin,recovery,policy.sha(recovery),tools,other,policy.RESERVED)
                    with mock.patch.object(policy,"recovery_pair",wraps=policy.recovery_pair) as delegated:
                        rejected(policy.inspect_recovery,*cli,"0"*64)
                        rejected(policy.inspect_recovery,*cli[:-1],policy.TARGET,mapping.MAPPED_868)
                        rejected(policy.inspect_recovery,approved,*cli[1:],mapping.MAPPED_868)
                        delegated.assert_not_called()
                        # A disposable recovery lacks the approved ART inventory.
                        rejected(policy.inspect_recovery,*cli,mapping.MAPPED_868)
                        delegated.assert_called_once_with(*cli,mapping_868=mapping.MAPPED_868)
                    print("PASS 868 standalone intake: exact mapping required, wrong code, archive and ART refused")
                    check_full_stage_contract(root,bundle,tools,cert,record)
                    OwnerReviewTest.exercise_owner_signing(bundle,pin,tools,second)
                pair=review.verify(bundle,pin,tools,11,True)
                require(pair["signedPairChecked"] and not pair["approvedForInstall"],"review only")
                receipt=pair["packageReceipt"]
                require(receipt["recoveryDifference"]==metadata["recoveryDifference"] and
                        receipt["certificate"]==other and receipt["minSdk"]==21 and receipt["payloadCount"]>0 and
                        receipt["installedSha256"]==policy.sha(origin) and receipt["signedSha256"]==policy.sha(approved) and
                        receipt["recoverySha256"]==policy.sha(recovery) and not receipt["restored"] and
                        not receipt["approvedForInstall"],"invalid backup handoff")
                record["reviewed868CodeInventory"]=metadata["recoveryDifference"]
                (bundle/"review.json").write_text(json.dumps(record))
                rejected(review.verify,bundle,policy.sha(bundle/"review.json"),tools,11,True)
                del record["reviewed868CodeInventory"]
                (bundle/"review.json").write_text(json.dumps(record))
                shutil.copyfile(approved,bundle/"signed-recovery.apk")
                rejected(review.verify,bundle,pin,tools,11,True)
            print(n,"PASS remote staging, paired signing, expiry, substituted recovery and untrusted signer")
    changed, _ = sign(fixture("altered", version=old, code=regular+1, payload=b"altered"), second, "modified")
    rejected(policy.recovery_pair,origin,changed,policy.sha(changed),tools,other,policy.RESERVED)
    print("PASS 1100 synthetic staging, five recovery origins and changed-asset refusal")
    print("Signing rehearsal passed: disposable signers, matched payload and recovery pair, negative cases")


if __name__ == "__main__":
    with tempfile.TemporaryDirectory() as work:
        exercise(Path(work))
