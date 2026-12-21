"""Only synthetic local files on the hosted runner."""
import json
from pathlib import Path
import sys
import tempfile
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[2]/"tools"))
import check_beta_evidence as gate
import verify_private_candidate as apk


def save(path, data):
    path.write_text(json.dumps(data), encoding="utf-8")
    return gate.sha(path)


class RecoveryChangeReview(unittest.TestCase):
    def test_pinned_origin_cannot_cross_versions(self):
        import remote_signing_review as review
        from restore_858 import origin_for
        for version,other,code in (("858","868",11046),("868","858",11056)):
            source,digest,current,undo=origin_for(version)
            record=dict(scope="private-"+version+"-1100",recoverySource=source)
            self.assertEqual(review.reviewed_origin(record),(source,digest,current,undo))
            self.assertEqual(current,("com.rehab2","1.2."+version,code))
            self.assertEqual(undo,("com.rehab2","1.2."+version,11289))
            with self.assertRaises(ValueError):
                review.reviewed_origin(dict(record,recoverySource=origin_for(other)[0]))
            with self.assertRaises(ValueError):
                review.reviewed_origin(dict(record,scope="other"))
        with self.assertRaises(ValueError):
            origin_for("unknown")

    def test_exact_868_inventory_binds_resources_dex_and_profiles(self):
        import hashlib
        from unittest.mock import patch
        import recovery_858_review as mapping
        old=(8,b"a"*32)
        new=(8,b"b"*32)
        original=dict.fromkeys(["AndroidManifest.xml","classes.dex",apk.PROFILE,apk.PROFILE+"m"],old)
        rescue=dict.fromkeys(original,new)
        original["resources.arsc"]=rescue["resources.arsc"]=old
        seen=[]
        rows=mapping.delta(original,rescue,seen.append)
        pin=hashlib.sha256(json.dumps(rows,separators=(",",":")).encode()).hexdigest()
        with self.assertRaises(ValueError):
            mapping.exact_mapping(original,rescue,seen.append,pin)
        with patch.object(mapping,"MAPPED_868",pin):
            self.assertEqual(mapping.exact_mapping(original,rescue,seen.append,pin),pin)
            def reject(_):
                raise ValueError("different methods")
            for override,checker,approval in [({},reject,pin),({},seen.append,None),
                ({"resources.arsc":new},seen.append,pin),({"classes.dex":(8,b"c"*32)},seen.append,pin),
                ({apk.PROFILE+"m":(8,b"d"*32)},seen.append,pin),({"classes2.dex":new},seen.append,pin)]:
                with self.assertRaises(ValueError):
                    mapping.exact_mapping(original,{**rescue,**override},checker,approval)

    def test_art_report_does_not_authorize_an_exception(self):
        from recovery_858_review import delta
        a, b = (8,b"a"*32), (8,b"b"*32)
        original = {key:a for key in ("AndroidManifest.xml","classes.dex",apk.PROFILE,apk.PROFILE+"m")}
        rescue = dict.fromkeys(original,b)
        original["assets/control"] = rescue["assets/control"] = a
        seen=[]
        report = delta(original,rescue,seen.append)
        self.assertEqual(len(report),4)
        self.assertEqual(seen,[set(original)-{"assets/control"}])
        with self.assertRaises(ValueError):
            apk.recovery_difference(original,rescue)
        def changed(_):
            raise ValueError("different methods")
        with self.assertRaises(ValueError):
            delta(original,rescue,changed)
        for key,value in (("classes2.dex",b),("assets/control",b),("classes.dex",a),
                          ("classes.dex",(0,b"b"*32)),(apk.PROFILE,a),("AndroidManifest.xml",a)):
            with self.assertRaises(ValueError):
                delta(original,{**rescue,key:value},seen.append)
        self.assertEqual(len(seen),1)


class Usb858Test(unittest.TestCase):
    def setUp(self):
        import usb_858
        self.m=usb_858
        self.path="/data/app/~~Abc-01==/com.rehab2-synthetic_1==/base.apk"
        self.commands=[]
        self.data={"getprop ro.product.manufacturer":"Xiaomi","getprop ro.product.model":"2107113SG",
                   "getprop ro.product.device":"vili","am get-current-user":"0",
                   "getprop ro.build.version.sdk":"34","getprop ro.build.version.release":"14",
                   "pm path --user 0 com.rehab2":"package:"+self.path,
                   "dumpsys package com.rehab2":"  versionCode=11046 minSdk=21\n versionName=1.2.858",
                   "sha256sum "+self.path:self.m.ORIGIN+"  "+self.path}
        self.args=dict(serial="phone01",model="2107113SG",inventory="other device\nphone01 device usb:1\n",
                       station_verified=True,physical_usb_confirmed=True)

    def test_hold_and_scope(self):
        def blocked(*args):
            self.fail("unexpected transport")
        for change in (dict(station_verified=False),dict(physical_usb_confirmed=False),
                       dict(inventory="phone01 unauthorized"),dict(inventory="phone01 offline"),
                       dict(inventory="phone01 device\nphone01 device"),dict(serial="host:5555"),
                       dict(model="SM-X306B")):
            with self.assertRaises(ValueError):
                self.m.probe(**dict(self.args,**change),transport=blocked)
        for key,bad in (("getprop ro.product.device","other"),("am get-current-user","10"),
                        ("pm path --user 0 com.rehab2","package:"+self.path+"\npackage:split"),
                        ("dumpsys package com.rehab2","versionCode=11056\nversionName=1.2.868"),
                        ("sha256sum "+self.path,"0"*64+"  "+self.path)):
            with self.assertRaises(ValueError):
                self.probe({key:bad})

    def probe(self,change=None,version="858"):
        data={**self.data,**(change or {})}
        def query(*args):
            self.assertEqual(args[:3],("-s","phone01","shell"))
            return data[" ".join(args[3:])]
        return self.m.probe(**self.args,transport=query,version=version)

    def test_868_separate_pinned_receipt(self):
        from restore_858 import ORIGIN_868
        change={"dumpsys package com.rehab2":"versionCode=11056 minSdk=21\nversionName=1.2.868",
                "sha256sum "+self.path:ORIGIN_868+"  "+self.path}
        for data,version in [(change,"858"),({},"868"),(change,"other")]+[({k:v},"868") for k,v in change.items()]:
            with self.assertRaises(ValueError):
                self.probe(data,version)
        before=self.probe(change,"868")
        self.assertEqual(before.details["code"],11056)
        self.assertFalse(before.details["approvedForBackup"] or before.details["approvedForInstall"])
        with tempfile.TemporaryDirectory() as work:
            folder=Path(work)
            file=folder/"00000000-0000-4000-8000-000000000001.rhb"
            file.write_bytes(b"opaque synthetic fixture")
            def check(version,code,after):
                save(folder/"result.json",dict(status="VERIFIED_ENCRYPTED_BACKUP",sourceVersionCode=code,
                     readerHash="1"*64,candidateHash="2"*64,file=file.name,sha256=gate.sha(file)))
                return self.m.inspect_copy(folder,before,after,reader_sha="1"*64,candidate_sha="2"*64,version=version)
            for args in [("858","11056",before),("868","11046",before),("868","11056",self.probe())]:
                with self.assertRaises(ValueError):
                    check(*args)
            self.assertEqual(check("868","11056",self.probe(change,"868")),
                             dict(transferConsistent=True,restored=False,approvedForInstall=False))

    def test_receipt_not_restore(self):
        import dataclasses
        before=self.probe()
        self.assertNotIn("phone01",repr(before))
        self.assertFalse(before.details["approvedForBackup"] or before.details["approvedForInstall"])
        with tempfile.TemporaryDirectory() as work:
            folder=Path(work)
            file=folder/"00000000-0000-4000-8000-000000000001.rhb"
            file.write_bytes(b"synthetic opaque transport fixture")
            info=dict(status="VERIFIED_ENCRYPTED_BACKUP",sourceVersionCode="11046",
                      readerHash="1"*64,candidateHash="2"*64,file=file.name,sha256=gate.sha(file))
            def check(after,**updates):
                save(folder/"result.json",dict(info,**updates))
                return self.m.inspect_copy(folder,before,after,reader_sha="1"*64,candidate_sha="2"*64)
            self.assertEqual(check(self.probe()),dict(transferConsistent=True,restored=False,approvedForInstall=False))
            with self.assertRaises(ValueError):
                check(dataclasses.replace(before,serial="other"))
            for changes in (dict(file="../archive"),dict(readerHash="3"*64),dict(sourceVersionCode="11056")):
                with self.assertRaises(ValueError):
                    check(self.probe(),**changes)
            file.write_bytes(b"changed")
            with self.assertRaises(ValueError):
                check(self.probe())


class ModelTests(unittest.TestCase):
    def test_apk_rights_index(self):
        payload={"classes.dex":(0,bytes(32)), "AndroidManifest.xml":(8,bytes([7])*32)}
        result=apk.rights_inventory(payload)
        self.assertEqual(result["payloadCount"],2)
        self.assertEqual(result,apk.rights_inventory(dict(reversed(list(payload.items())))))
        self.assertNotEqual(result,apk.rights_inventory({"classes.dex":payload["classes.dex"]}))
        self.assertNotIn("classes.dex",str(result))

    def test_release_routes_are_distinct_and_not_authorizations(self):
        self.assertEqual(gate.release_spec("1094"),(gate.SOURCE,gate.TARGET))
        commit,target=gate.release_spec("1098")
        self.assertEqual(commit,"30f3c2e1a6daa946cc9ea5be26b3eedecc39a845")
        self.assertEqual(target,gate.NEXT)
        info=gate.read(Path(__file__).resolve().parents[2]/"docs/BETA_1_PRIVATE_INPUTS_1098.json")
        self.assertFalse(any(info[k] for k in ("approvedForSigning","approvedForInstall","approvedForPublication")))
        self.assertFalse(info["reviewedDebugBuild"]["installableUpgrade"])
        self.assertNotEqual(info["historicalCertificateSha256"],info["reviewedDebugBuild"]["certificateSha256"])
        self.assertEqual({row["model"] for row in info["targets"] if row["installation"]=="HOLD"},set(gate.FLEET))
        self.assertEqual([x["codes"] for x in info["preserve"]],[[11282,11283],[11284,11285]])

    def setUp(self):
        scope = dict(device=gate.MODELS[0], artifact="a"*64, model="b"*64, system="c"*64,
                     language="uk", channel="ambient")
        self.policy = dict(scope, start=1, end=20, runs=20, maxP95ms=100, maxMiB=300,
                           minSeconds=1800, maxExtraMWhPerHour=15)
        self.sample = dict(scope, measuredAt=8, latencyMs=list(range(1,21)), peakMiB=200,
                           seconds=1800, assistedMWh=55, baselineMWh=50)

    def test_metrics_and_no_activation(self):
        r = gate.model_report(self.policy, self.sample, 10)
        self.assertEqual((r["medianMs"], r["p95Ms"], r["extraMWhPerHour"]), (10.5, 19, 10))
        self.assertTrue(r["measurementsWithinLimits"])
        self.assertFalse(r["optionalTierEnabled"] or r["remoteAuthorized"])

    def test_bound_by_existing_provider_timeout_and_other_limits(self):
        r = gate.model_report(self.policy, dict(self.sample, latencyMs=[81]*20,
                              peakMiB=301, assistedMWh=80), 10)
        self.assertEqual(r["failed"], ["latency","memory","energy"])
        self.assertFalse(r["measurementsWithinLimits"])

    def test_invalid_or_unrelated_samples(self):
        for change in (dict(device="SM-T575"), dict(language="sl"), dict(channel="call"),
                       dict(artifact="d"*64), dict(model="e"*64), dict(system="f"*64),
                       dict(peakMiB=True), dict(seconds=1), dict(measuredAt=11),
                       dict(assistedMWh=float("nan")), dict(latencyMs=[1]*19),
                       dict(latencyMs=[1]*19+[float("inf")]), dict(transcript="fixture")):
            with self.assertRaises(ValueError):
                gate.model_report(self.policy, dict(self.sample, **change), 10)
        with self.assertRaises(ValueError):
            gate.model_report(self.policy, self.sample, 20)


    def test_device_matrix_never_combines_scopes_or_enables_a_model(self):
        scope=[dict(device=m,language=l,channel=c) for m in gate.FLEET
               for l in ("sl","uk") for c in ("ambient","call")]
        policies=[dict(self.policy,**key) for key in scope]
        samples=[dict(self.sample,**key) for key in scope]
        report=gate.model_matrix(policies,samples[::-1],10)
        self.assertTrue(report["measurementsWithinLimits"])
        self.assertFalse(report["optionalTierEnabled"] or report["remoteAuthorized"])
        self.assertFalse(gate.model_matrix(policies,samples[:-1],10)["measurementsWithinLimits"])
        samples[-1]["latencyMs"]=[83]*20
        self.assertFalse(gate.model_matrix(policies,samples,10)["measurementsWithinLimits"])
        with self.assertRaises(ValueError):
            gate.model_matrix(policies,samples+[samples[0]],10)
        altered=policies[:-1]+[dict(policies[-1],system="e"*64)]
        with self.assertRaises(ValueError):
            gate.model_matrix(altered,samples[:-1],10)
        for bad in (dict(end=9),dict(runs=1),dict(model=""),dict(start=11),
                    dict(maxMiB=0),dict(maxP95ms=False),dict(maxExtraMWhPerHour=float("inf"))):
            with self.assertRaises(ValueError):
                gate.model_matrix(policies[:-1]+[dict(policies[-1],**bad)],samples[:-1],10)
        policies[-1]["artifact"]="e"*64
        with self.assertRaises(ValueError):
            gate.model_matrix(policies,samples,10)


class DeviceTests(unittest.TestCase):
    def test_recovery_payload_boundary(self):
        a,b = (0,b"a"*32),(0,b"b"*32)
        old = {"AndroidManifest.xml":a,"classes.dex":a,"assets/icon.png":a}
        restore = dict(old, **{"AndroidManifest.xml":b})
        self.assertNotEqual(apk.recovery_difference(old,restore),
                apk.recovery_difference(old,dict(restore,**{"classes.dex":b})))
        for change in (old,dict(restore,**{"assets/icon.png":b}),dict(restore,**{"classes2.dex":b}),
                       dict(restore,**{"classes.dex":(8,b"b"*32)})):
            with self.assertRaises(ValueError):
                apk.recovery_difference(old,change)

    def test_art_profile_only_verified_dex_checksums_may_differ(self):
        import struct, zlib, zipfile
        with tempfile.TemporaryDirectory() as work:
            def fixture(name, dex, tail=b"\x00", wrong=False, extra=b"", key=b"base.apk"):
                path=Path(work)/name
                crc=zlib.crc32(dex)^int(wrong)
                body=struct.pack("<HHIII",len(key),0,0,crc,1)+key+tail
                data=zlib.compress(body)+extra
                profile=b"pro\x00010\x00"+struct.pack("<BII",1,len(body),len(data))+data
                with zipfile.ZipFile(path,"w") as archive:
                    archive.writestr("AndroidManifest.xml",name)
                    archive.writestr("classes.dex",dex)
                    archive.writestr(apk.PROFILE,profile)
                return path
            first=fixture("first",b"A")
            def check(other):
                return apk.recovery_difference(apk.contents(first),apk.contents(other),pair=(first,other))
            self.assertEqual(len(check(fixture("next",b"B"))),64)
            for args in [dict(tail=b"\x01"),dict(wrong=True),dict(extra=b"junk"),
                         dict(key=b"base.apk!classes2.dex"),dict(key=b"changed.apk")]:
                with self.assertRaises(ValueError):
                    check(fixture("reject",b"C",**args))

    def test_reserved_source_and_recovery(self):
        for bad in (None, 'main', '0'*40, 'a'*40, apk.SOURCE, apk.release_spec('1098')[0]):
            with self.assertRaises(ValueError):
                apk.release_spec('1100',bad)
        with self.assertRaises(ValueError):
            apk.release_spec('1098','c'*40)
        _, target = apk.release_spec('1100',apk.SOURCE_1100)
        for version in (858, 868, 1092, 1094, 1096, 1098):
            origin = (target[0], '1.2.'+str(version), 10188+version)
            apk.rollback_check(origin, (*origin[:2], 11289), target)
            for stale in (11287,11288,11291):
                with self.assertRaises(ValueError):
                    apk.rollback_check(origin, (*origin[:2],stale),target)

    def setUp(self):
        root = tempfile.TemporaryDirectory()
        self.addCleanup(root.cleanup)
        self.root, self.approved = Path(root.name), {}
        self.name = "12345678-1234-4567-8123-123456789abc.rhb"
        for i, device in enumerate(gate.MODELS):
            self.record(device, bytes([i]))
        self.first = self.root/gate.MODELS[0]

    def record(self, model, content):
        folder = self.root/model
        folder.mkdir(exist_ok=True)
        apk = dict(source=gate.SOURCE, signed=True, certificate=gate.HISTORICAL, staged="d"*64,
                   signedSha256="a"*64, installedSha256="b"*64, recoverySha256="c"*64,
                   recoveryMetadata=True, restored=False, approvedForInstall=False, target=list(gate.TARGET),
                   installed=["com.rehab2","1.2.1092",11280], recovery=["com.rehab2","1.2.1092",11283])
        save(folder/"package.json", apk)
        file = folder/self.name
        file.write_bytes(content)
        backup = dict(status="VERIFIED_ENCRYPTED_BACKUP", sha256=gate.sha(file), file=self.name,
                      sourceVersionCode="11280", candidateHash="a"*64, readerHash="e"*64, files="1", bytes="10")
        save(folder/"result.json", backup)
        proof = dict(device=model, backup=backup["sha256"], candidate="a"*64, original="b"*64,
                     recovery="c"*64, keyAvailable=True, restoredSeparately=True, externalVerified=True,
                     interruptionSafe=True, outOfSpaceSafe=True, contentCompared=True, identityChecked=True,
                     verifiedAt=5, expiresAt=12, packageReceipt=gate.sha(folder/"package.json"),
                     backupReceipt=gate.sha(folder/"result.json"))
        self.approved[model] = dict(candidate="a"*64, reader="e"*64, review=save(folder/"rehearsal.json", proof))

    def test_four_distinct_recoveries_with_remote_device(self):
        self.verify_fleet(gate.NEXT)

    def test_remote_858_only_does_not_authorize_fleet_or_installation(self):
        model=gate.FLEET[-1]
        self.record(model,b"remote-858")
        folder=self.root/model
        r,p,b=(folder/(n+".json") for n in ("rehearsal","package","result"))
        original,undo,delta,identity=gate.ARCHIVE_858,"c"*64,"6"*64,"7"*64
        package=dict(gate.read(p),source=gate.SOURCE_1100,target=list(gate.RESERVED),
                     installed=["com.rehab2","1.2.858",11046], installedSha256=original,
                     minSdk=24,payloadCount=5,payloadDigest="2"*64,
                     recovery=["com.rehab2","1.2.858",11289],recoveryDifference=delta)
        proof=dict(gate.read(r),original=original,packageReceipt=save(p,package),
                   backupReceipt=save(b,dict(gate.read(b),sourceVersionCode="11046")),
                   recoveryDifference=delta,installationBinding=identity,subject="3"*64,liveCheckedAt=4,
                   observedApk=original,observedCode=11046,observedSigner=gate.HISTORICAL)
        flags=("stationVerified","authorizedSession","recoveryPayloadVerified","settingsCompared",
               "offDeviceCopy","sourceRechecked","storageSufficient","privateChannel","noUsb",
               "remoteConfirmation","protectedRemoteRunner","codeReservationChecked","privateSigningApproved",
               "contentRightsVerified","noIdentityReplacement","noLocalWorkstation",
               "liveBindingAfterUpgrade","liveBindingAfterRecovery","legacyDataComparedAfterRecovery")
        proof.update(dict.fromkeys(flags,True))
        def evaluate(**changes):
            expected=dict(self.approved[model],review=save(r,dict(proof,**changes)),recovery=undo,
                          recoveryDifference=delta,installationBinding=identity,subject="3"*64)
            return gate.remote_858(self.root,expected,10)
        state=evaluate()
        self.assertTrue(state["consistent"])
        self.assertEqual((state["subject"],state["payloadDigest"],state["payloadCount"],
                          state["minSdk"],state["recoveryDifference"]),("3"*64,"2"*64,5,24,delta))
        with self.assertRaises(ValueError):
            evaluate(subject="9"*64)
        self.assertFalse(state["approvedForInstall"] or state["physicallyVerified"] or state["fleetApproved"])
        for flag in flags:
            with self.assertRaises(ValueError):
                evaluate(**{flag:False})
        for item in (dict(observedSigner="0"*64),dict(observedCode=11056),dict(observedCode=11058),dict(observedApk="a"*64),
                     dict(installationBinding="8"*64),dict(expiresAt=905),dict(liveCheckedAt=6),
                     dict(restoredSeparately=False),dict(keyAvailable=False),dict(expiresAt=10)):
            with self.assertRaises(ValueError):
                evaluate(**item)

    def test_reserved_four_device_path(self):
        self.verify_fleet(gate.RESERVED)

    def test_usb_868_device_and_four_device_review(self):
        self.verify_fleet(gate.RESERVED,usb=True)

    def verify_fleet(self, target, *, usb=False):
        self.record(gate.FLEET[-1],b"remote")
        spec=(gate.SOURCE_1100 if target==gate.RESERVED else "9"*40,target)
        for device,version in zip(gate.FLEET,[1092,1092,1094,868 if usb else 858]):
            folder=self.root/device
            p,b,r=(folder/name for name in ("package.json","result.json","rehearsal.json"))
            label="1.2."+str(version)
            old=["com.rehab2",label,10188+version]
            original=gate.hashlib.sha256(("source"+label).encode()).hexdigest()
            if target == gate.RESERVED and version in (858,868):
                original=gate.origin_for(str(version))[1]
            undo=gate.hashlib.sha256(("undo"+label).encode()).hexdigest()
            package=dict(gate.read(p),source=spec[0],target=list(spec[1]),installed=old,
                         installedSha256=original,recoverySha256=undo,
                         recovery=["com.rehab2",label,target[2]+1])
            if target == gate.RESERVED:
                package.update(minSdk=24,payloadCount=5,payloadDigest="2"*64)
                package["recoveryDifference"]=self.approved[device]["recoveryDifference"]=gate.hashlib.sha256(label.encode()).hexdigest()
            proof=dict(gate.read(r),original=original,recovery=undo,packageReceipt=save(p,package),backupReceipt=save(b,
                dict(gate.read(b),sourceVersionCode=str(old[-1]))),stationVerified=True,authorizedSession=True,
                recoveryPayloadVerified=True,settingsCompared=True,offDeviceCopy=True,sourceRechecked=True,
                storageSufficient=True,privateChannel=True,noUsb=True,remoteConfirmation=True)
            if target == gate.RESERVED:
                binding=gate.hashlib.sha256(("install"+device).encode()).hexdigest()
                subject=("5" if device in (gate.FLEET[0],gate.FLEET[2]) else "6")*64
                self.approved[device].update(installationBinding=binding,subject=subject,recovery=undo)
                proof.update(recoveryDifference=package["recoveryDifference"],installationBinding=binding,
                             subject=subject,liveCheckedAt=4,observedApk=original,observedCode=old[-1],
                             observedSigner=gate.HISTORICAL,protectedRemoteRunner=True,codeReservationChecked=True,
                             privateSigningApproved=True,contentRightsVerified=True,noIdentityReplacement=True,
                             noLocalWorkstation=True,liveBindingAfterUpgrade=True,liveBindingAfterRecovery=True,
                             legacyDataComparedAfterRecovery=True)
            self.approved[device]["review"]=save(r,proof)
        if usb:
            from dataclasses import replace
            lab=Usb858Test()
            lab.setUp()
            change={"dumpsys package com.rehab2":"versionCode=11056 minSdk=21\nversionName=1.2.868",
                    "sha256sum "+lab.path:original+"  "+lab.path}
            before,after=(lab.probe(change,"868") for _ in range(2))
            expected=self.approved[device]
            expected.update(transport="usb",originVersion="868")
            proof.update(noUsb=False,noLocalWorkstation=False,physicalUsbConfirmed=True,remoteConfirmation=False)
            expected["review"]=save(r,proof)
            def receipt(first=before,last=after):
                return gate.usb_868(self.root,expected,10,first,last)
            self.assertEqual(receipt(),dict(consistent=True,transport="usb",originCode=11056,
                             approvedForInstall=False,physicallyVerified=False,fleetApproved=False))
            self.assertTrue(gate.check_set(self.root,self.approved,10,spec,xiaomi_usb=(before,after))["consistent"])
            self.assertFalse(gate.check_set(self.root,self.approved,10,spec)["consistent"])
            with self.assertRaises(ValueError):
                gate.remote_intake(self.root,expected,10,"868")
            for other in (before,lab.probe(),replace(after,serial="other")):
                with self.assertRaises(ValueError):
                    receipt(last=other)
            for field in ("physicalUsbConfirmed","remoteConfirmation","stationVerified","restoredSeparately",
                          "noUsb","noLocalWorkstation","offDeviceCopy","liveBindingAfterRecovery"):
                expected["review"]=save(r,dict(proof,**{field:not proof[field]}))
                with self.assertRaises(ValueError):
                    receipt()
            return
        result=gate.check_set(self.root,self.approved,10,spec)
        self.assertTrue(result["consistent"])
        self.assertFalse(result["approvedForInstall"] or result["physicallyVerified"])
        if target == gate.RESERVED:
            for field,value in (("subject","5"*64),
                                ("installationBinding",self.approved[gate.FLEET[1]]["installationBinding"])):
                swapped={**self.approved,device:{**self.approved[device],field:value}}
                with self.assertRaises(ValueError):
                    gate.check_set(self.root,swapped,10,spec)
            for changes in (dict(subject="7"*64),dict(noIdentityReplacement=False),dict(observedCode=11054)):
                self.approved[device]["review"]=save(r,dict(proof,**changes))
                self.assertEqual(gate.check_set(self.root,self.approved,10,spec)["devices"][device],
                                 "MISSING_OR_INCONSISTENT")
            self.approved[device]["review"]=save(r,proof)
            self.approved[device]["recoveryDifference"]="0"*64
            self.assertFalse(gate.check_set(self.root,self.approved,10,spec)["consistent"])
            self.approved[device]["recoveryDifference"]=package["recoveryDifference"]
        for field in ("remoteConfirmation","noUsb","sourceRechecked","stationVerified","recoveryPayloadVerified"):
            self.approved[device]["review"]=save(r,dict(proof,**{field:False}))
            result=gate.check_set(self.root,self.approved,10,spec)
            self.assertEqual(list(result["devices"].values()).count("CONSISTENT"),3)
            self.assertFalse(result["consistent"])
        # A receipt signed off for a different source must not silently reuse
        # its rollback binary under the common odd version code.
        other=gate.read(self.root/gate.FLEET[0]/"package.json")["recoverySha256"]
        self.approved[device]["review"]=save(r,dict(proof,recovery=other,
            packageReceipt=save(p,dict(package,recoverySha256=other))))
        if target == gate.RESERVED:
            self.approved[device]["recovery"]=other
        conflict=gate.check_set(self.root,self.approved,10,spec)
        self.assertEqual(conflict["devices"][device],"AMBIGUOUS_PAIR")
        self.assertEqual(list(conflict["devices"].values()).count("AMBIGUOUS_PAIR"),3)
        self.assertFalse(conflict["consistent"])
        for bad in (11283,11285,11286,11289):
            with self.assertRaises(ValueError):
                gate.rollback_check(tuple(old),("com.rehab2",label,bad),gate.NEXT)
        with self.assertRaises(ValueError):
            gate.rollback_check(("com.rehab2",label,11280),("com.rehab2",label,11287),gate.NEXT)

    def test_only_consistency(self):
        r = gate.check_set(self.root, self.approved, 10)
        self.assertTrue(r["consistent"])
        self.assertFalse(r["approvedForInstall"] or r["physicallyVerified"])
        self.assertFalse(gate.check_set(self.root, self.approved, 12)["consistent"])

    def test_duplicate_archive(self):
        self.record(gate.MODELS[1], bytes([0]))
        r = gate.check_set(self.root, self.approved, 10)
        self.assertEqual(list(r["devices"].values()).count("DUPLICATE_BACKUP"), 2)

    def test_changed_archive_isolated(self):
        (self.first/self.name).write_bytes(b"changed")
        r = gate.check_set(self.root, self.approved, 10)
        self.assertFalse(r["consistent"])
        self.assertEqual(list(r["devices"].values()).count("CONSISTENT"), 2)

    def test_wrong_inputs(self):
        for file, field, value in (("result","file","../backup"), ("result","readerHash","9"*64),
                                   ("result","sourceVersionCode","11270"), ("package","certificate","d"*64),
                                   ("package","target",["com.rehab2","1.2.1094",11283]),
                                   ("package","signedSha256","f"*64), ("package","recoveryMetadata",False),
                                   ("rehearsal","restoredSeparately",False), ("rehearsal","externalVerified",False)):
            path = self.first/(file+".json")
            original = gate.read(path)
            previous = self.approved[gate.MODELS[0]]["review"]
            value_hash = save(path, dict(original, **{field:value}))
            if file != "rehearsal":
                receipt = self.first/"rehearsal.json"
                prior = gate.read(receipt)
                value_hash = save(receipt, dict(prior, **{("packageReceipt" if file == "package" else "backupReceipt"): value_hash}))
            self.approved[gate.MODELS[0]]["review"] = value_hash
            self.assertFalse(gate.check_set(self.root, self.approved, 10)["consistent"])
            if file != "rehearsal":
                save(receipt, prior)
            save(path, original)
            self.approved[gate.MODELS[0]]["review"] = previous

    def test_review_is_independent_and_json_unambiguous(self):
        self.approved[gate.MODELS[0]]["review"] = "0"*64
        self.assertFalse(gate.check_set(self.root, self.approved, 10)["consistent"])
        with self.assertRaises(ValueError):
            gate.check_set(self.root, {}, 10)
        path = self.first/"result.json"
        path.write_text('{"files":"1","files":"2"}')
        with self.assertRaises(ValueError):
            gate.read(path)


if __name__ == "__main__":
    unittest.main()
