"""Hosted rehearsal only. No signing material, APK or user data leaves this runner."""
import json
import os
from pathlib import Path
import secrets
import shutil
import subprocess as sp
import tempfile
from verify_private_candidate import (inspect, sha, run, require, RESERVED, HISTORICAL,
                                      recovery_pair, contents, rights_inventory)


def guard():
    for k, v in dict(GITHUB_ACTIONS="true", LAB_HOST="github-hosted",
                     GITHUB_REPOSITORY="trsavecdusan-wq/rehab2",
                     GITHUB_REF="refs/heads/codex/development-package-f-g").items():
        require(os.getenv(k) == v, "hosted development branch only")
    require(not any(k.startswith(("ANDROID_KEY", "NOVAREHAB_FIREBASE")) for k in os.environ),
            "unexpected signing or messaging environment")


def compile_set(work):
    out = Path(os.environ["RUNNER_TEMP"]) / "lab868"
    out.mkdir(mode=0o700)
    sdk = Path(os.environ["ANDROID_HOME"]) / "build-tools/34.0.0"
    env = os.environ.copy()
    password = secrets.token_hex(24)
    ks = work / "fixture.p12"
    env.update(ANDROID_KEYSTORE_PATH=str(ks), ANDROID_KEY_ALIAS="fixture",
               ANDROID_KEYSTORE_PASSWORD=password, ANDROID_KEY_PASSWORD=password,
               REHAB_VERIFY_MIRROR="1", NOVAREHAB_FIREBASE_CONFIG_JSON=json.dumps({
                   "project_info": {"project_number":"000000000000","project_id":"demo-rehab-fixture"},
                   "client":[{"client_info":{"mobilesdk_app_id":"1:000000000000:android:0000000000000000",
                               "android_client_info":{"package_name":"com.rehab2"}},
                              "api_key":[{"current_key":"invalid-offline-fixture"}]}]}))
    sp.run(["keytool","-genkeypair","-noprompt","-alias","fixture","-storetype","PKCS12",
            "-keystore",ks,"-storepass:env","ANDROID_KEYSTORE_PASSWORD","-keyalg","RSA",
            "-keysize","2048","-validity","2","-dname","CN=Disposable"], env=env, check=True)
    import hashlib
    cert = hashlib.sha256(sp.check_output(["keytool","-exportcert","-keystore",ks,"-alias","fixture",
                            "-storepass:env","ANDROID_KEYSTORE_PASSWORD"],env=env)).hexdigest()
    require(cert != HISTORICAL, "unexpected certificate")
    from restore_858 import origin_for, prepare
    version = os.getenv("LAB_ORIGIN","858")
    base, _, live, undo = origin_for(version)
    code = live[2]
    prior = out/f"{code}.apk"
    side = os.getenv("SIDE_LAB")=="1"
    if side:
        require(os.getenv("ONLY_LAYOUT")!="1" and os.getenv("PROFILE_DIAGNOSTIC")!="1", "mixed labs")
    cold = os.getenv("COLD_868")=="1"
    if cold:
        require(version=="868" and not side and os.getenv("CONTACT_FIXTURE")=="1"
                and os.getenv("ONLY_LAYOUT")!="1" and os.getenv("RECOVERY_INVENTORY")!="1",
                "cold lab requires only the synthetic contact and reviewed candidate")
    inventory = os.getenv("RECOVERY_INVENTORY")=="1"
    if inventory:
        require(version=="868" and not side, "wrong origin")
        reference=Path(os.environ["RUNNER_TEMP"])/"reference.apk"
        require(inspect(reference,sdk,HISTORICAL,origin_for(version)[1])==live, "invalid reference")
    if os.getenv("ONLY_LAYOUT")!="1" and not side and not inventory:
        import remote_868_probe
        remote_868_probe.build(work,sdk,ks,env,out/"probe.apk")
    for folder, source in [("previous",base),
                           ("candidate","1f3d84f73c22f4e82ffe8f071a0dadab63ce4ab3")]:
        require(run("git","-C",folder,"rev-parse","HEAD").strip()==source, "unexpected source")
        require(not run("git","-C",folder,"status","--porcelain").strip(), "modified checkout")
    for folder, label, number in [("previous",live[1],code), ("candidate",RESERVED[1],11288),
                                  ("previous",undo[1],undo[2])]:
        if cold and number==11289:
            from remote_868_cold import compile_reader
            compile_reader(out, sdk, ks, env)
            return
        if inventory and number!=11289:
            continue
        if os.getenv("ONLY_LAYOUT")=="1" and number!=11288:
            continue
        app = Path(folder)/"app"
        if number == 11289:
            prepare(Path("previous"),Path("candidate"),version=version)
        if side and os.getenv("INSPECT_FIXTURE")=="1":
            from remote_868_side import make_metadata_fixture
            dst = prior
            make_metadata_fixture(work, sdk, ks, env, dst, live)
        else:
            print("Isolated release fixture", label, number)
            sp.run(["gradle","-q","--no-daemon","--max-workers=2",
                    "-Dorg.gradle.jvmargs=-Xmx4096m -Dfile.encoding=UTF-8","app:assembleRelease"],
                   cwd=folder, env=env, check=True)
            dst = out/f"{number}.apk"
            shutil.copyfile(app/"build/outputs/apk/release/app-release.apk", dst)
        require(inspect(dst, sdk, cert, sha(dst))==("com.rehab2",label,number), "manifest mismatch")
        if side:
            from remote_868_side import compile_trial
            require(number==code, "expected reference fixture")
            compile_trial(out, sdk, cert, work)
            (out/"pin").write_text(json.dumps({str(code):sha(dst),"trial":sha(out/"trial.apk")}))
            return
        if number==11288:
            payload = contents(dst)
            assets = {k:v for k,(_,v) in payload.items() if k.startswith("assets/")}
            sources = {f.relative_to(app/"src/main").as_posix():bytes.fromhex(sha(f))
                       for f in (app/"src/main/assets").rglob("*") if f.is_file()}
            print("Assets matching pinned source",sum(sources.get(k)==v for k,v in assets.items()),
                  "of",len(assets),"source files",len(sources), "rights pending",rights_inventory(payload)["payloadCount"])
            require(sources and all(assets.get(k)==v for k,v in sources.items()),"changed source bytes")
            generated=set(assets)-set(sources)
            require(generated <= {"assets/dexopt/baseline.prof","assets/dexopt/baseline.profm"},
                    "unidentified bundled assets")
            for name in sorted(generated):
                output = app/"build/intermediates"
                matches = [f for f in output.rglob(Path(name).name)
                           if "release" in f.parts and f.is_file() and not f.is_symlink()
                           and bytes.fromhex(sha(f))==assets[name]]
                require(matches, "unverified compiled ART profile")
                print("Verified generated Android profile",Path(name).name)
    if os.getenv("ONLY_LAYOUT")=="1":
        (out/"pin").write_text(json.dumps({"11288":sha(out/"11288.apk")}))
        return
    if inventory:
        from remote_868_art import compare_archive
        compare_archive(reference,out/"11289.apk")
        return
    original, restored = contents(prior), contents(out/"11289.apk")
    changes = {n for n in set(original)|set(restored) if original.get(n)!=restored.get(n)}
    print("Recovery differences",len(changes),"manifest","AndroidManifest.xml" in changes,
          "dex",sum(n.endswith(".dex") for n in changes),"profiles",sum(n.startswith("assets/dexopt/") for n in changes))
    pins = {str(n):sha(out/f"{n}.apk") for n in [code,11288]}
    pins["probe"]=sha(out/"probe.apk")
    if os.getenv("CONTACT_FIXTURE")=="1":
        require(code==11056 and os.getenv("PROFILE_DIAGNOSTIC")=="1","contact origin")
        pins["role"]="contact"
    # A separate, non-distributable migration experiment. Keep the original
    # release guard unchanged. Only compare self-built disposable Android fixtures.
    if os.getenv("PROFILE_DIAGNOSTIC")=="1":
        from remote_868_art import compare
        from verify_private_candidate import rollback_check, profile_fingerprint
        start, end = prior,out/"11289.apk"
        require(inspect(start,sdk,cert,pins[str(code)])==live and
                inspect(end,sdk,cert,sha(end))==undo, "diagnostic pair")
        rollback_check(live,undo,RESERVED)
        require(profile_fingerprint(start)[2]!=profile_fingerprint(end)[2],"unchanged DEX checksums")
        require(cert != HISTORICAL and original.keys()==restored.keys() and
                all(original[n][0]==restored[n][0] for n in original),"changed fixture inventory")
        compare(prior,out/"11289.apk",changes)
        pins["11289"]=sha(out/"11289.apk")
        (out/"pin").write_text(json.dumps(pins))
        return
    try:
        pair = recovery_pair(prior, out/"11289.apk", sha(out/"11289.apk"), sdk, cert, RESERVED)
        print("Non-debug fixture signatures and constrained recovery delta verified", pair["recoveryMetadata"])
        pins["11289"]=sha(out/"11289.apk")
    finally:
        # Never pass a rejected rollback fixture to the Android guest.
        (out/"pin").write_text(json.dumps(pins))


if __name__ == "__main__":
    guard()
    with tempfile.TemporaryDirectory(dir=os.environ["RUNNER_TEMP"]) as folder:
        compile_set(Path(folder))
