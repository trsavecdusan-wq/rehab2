"""Build-time recipe for the pinned 858 and 868 recovery trees. No release key access.
Both inputs must be clean, pinned temporary checkouts. Never run on a live app.
"""
from pathlib import Path
from verify_private_candidate import run, require, SOURCE_1100

BASE = "8c8e3fe055cda6800208c66dac8f6783771daa93"
ORIGIN = "4b3316f79443a435db291c885b3d46d2634faec44d29587869d8ff30bcb5f595"
LIVE = ("com.rehab2","1.2.858",11046)
UNDO = (*LIVE[:2],11289)


BASE_868 = "af1d3e0ea2adb0bc47d74050d11b323f40121283"
ORIGIN_868 = "095fa1d122cb80d7fa91db755b234305792970a165048eeaf1c275493a73279f"
LIVE_868 = ("com.rehab2","1.2.868",11056)
UNDO_868 = (*LIVE_868[:2],11289)


def origin_for(version):
    if version=="868":
        return BASE_868, ORIGIN_868, LIVE_868, UNDO_868
    require(version=="858", "unsupported source version")
    return BASE, ORIGIN, LIVE, UNDO


def prepare(previous, candidate, *, version="858"):
    base, _, live, undo = origin_for(version)
    for root, pin in [(previous,base),(candidate,SOURCE_1100)]:
        require(run("git","-C",root,"rev-parse","HEAD").strip()==pin and
                not run("git","-C",root,"status","--porcelain","--untracked-files=no").strip() and
                not run("git","-C",root,"ls-files","--others","--","app/src").strip(),"unreviewed inputs")
    path=Path("app/src/main/java/com/rehab2")
    backend=previous/path/"aac/LiveBackend.kt"
    config=previous/"app/build.gradle"
    data=backend.read_text()
    old=config.read_text()
    require(old.count(f"versionCode {live[2]}")==1 and f'versionName "{live[1]}"' in old,
            "wrong recovery base")
    # 1100 migrates live-backend.json on first read. Use the same non-migrating
    # snapshot reader, keeping the installation's existing Keystore keys.
    start=data.index("    private fun key(): SecretKey")
    end=data.index("    fun url(",start)
    data=data[:start]+'''    private fun key(): SecretKey =
        com.rehab2.security.DeviceKey.get(ALIAS,false)
    private fun configuration(c: Context): JSONObject =
        com.rehab2.security.EncryptedSettingsStore(c, "rehab-live-config-v1",
            "live-backend-v1", file(c)).readSnapshot() ?: throw java.io.FileNotFoundException()
'''+data[end:]
    start=data.index("    fun save(")
    end=data.index("    fun deviceToken(",start)
    # This package is for rollback only. Never let a new pairing overwrite
    # a migrated device credential or its profile grants.
    data=data[:start]+'''    fun save(c: Context, url: String, token: String) {
        throw IllegalStateException("RECOVERY_READ_ONLY")
    }
'''+data[end:]
    for name in ("security/DeviceKey.kt","security/EncryptedSettingsStore.kt",
                 "data/RecoverableFileStore.java","data/PlatformAtomicFiles.java",
                 "data/ProtectedEnvelope.java"):
        source, target=candidate/path/name,previous/path/name
        require(source.is_file() and not source.is_symlink() and not target.exists() and
                not target.is_symlink() and target.resolve().is_relative_to((previous/path).resolve()),
                "unexpected recovery source")
        target.parent.mkdir(parents=True,exist_ok=True)
        with target.open("xb") as dst:
            dst.write(source.read_bytes())
    # Reject claims locally before the old client could contact the pairing service.
    calls=previous/path/"calls/CallNetwork.kt"
    source=calls.read_text()
    guard='require(action in setOf("claim","status"))'
    require(source.count(guard)==1,"unknown pairing code")
    calls.write_text(source.replace(guard,'error("RECOVERY_READ_ONLY")'))
    backend.write_text(data)
    config.write_text(old.replace(f"versionCode {live[2]}",f"versionCode {undo[2]}"))


def _client_config(raw, approved):
    """Project only four public Android resource values, never server credentials."""
    import hashlib
    require(hashlib.sha256(raw.encode()).hexdigest()==approved,"unapproved client configuration")
    return project_client_resources(raw)


def project_client_resources(raw):
    """Select Android client fields. A projection alone is never approval.
    The isolated compiler must prove exact 868 archive equivalence before
    accepting these as the pair's resources. Signing also needs a host pin.
    """
    import json
    from remote_signing_review import unique
    obj=json.loads(raw,object_pairs_hook=unique)
    require("private_key" not in obj and "type" not in obj and "private_key_id" not in obj,
            "server configuration not accepted")
    matches=[c for c in obj["client"] if c["client_info"].get("android_client_info",{}).get("package_name")=="com.rehab2"]
    require(len(matches)==1,"one reviewed client required")
    info=obj["project_info"]
    number,project=info["project_number"],info["project_id"]
    app=matches[0]["client_info"]["mobilesdk_app_id"]
    key=matches[0]["api_key"][0]["current_key"]
    require(all(type(s) is str and s and s.strip()==s for s in (number,project,app,key)) and
            number.isdecimal() and int(number)>0 and app.startswith("1:"+number+":android:") and
            not project.startswith("demo-") and key!="invalid-offline-fixture","missing release resources")
    return json.dumps(dict(project_info=dict(project_id=project,project_number=number),
        client=[dict(client_info=dict(mobilesdk_app_id=app,android_client_info=dict(package_name="com.rehab2")),
                     api_key=[dict(current_key=key)])]),separators=(",",":"))


# Verified on the hosted Android build in run 50751177623 (ea3b6ef0).
# Package ZIP timestamps, alignment and the disposable staging certificate
# are not inputs. Every non-signature entry, including client resources, is.
REVIEWED_PAYLOADS_868 = (
    (1574, "61ac8cf64c186619ddb4ed14bc0dac4213cc411172a951c64729c4f3915a1b2f"),
    (1556, "bf336c631f1bed9d80bbece519053addd5fe36d006df6cbb5742358422bf12c8"),
)


def checked_inventories_868(stage, build):
    """Bind the host's approval request to the exact two compiled inventories."""
    import verify_private_candidate as policy
    source, _, _, _ = origin_for("868")
    require(build["source"] == SOURCE_1100 and build["recoverySource"] == source and
            build["scope"] == "private-868-1100", "different reviewed trees")
    pair = (("reviewed.apk","regular"), ("reviewed-recovery.apk","recovery"))
    rows = []
    for (name,field),expected in zip(pair,REVIEWED_PAYLOADS_868,strict=True):
        apk = stage/name
        require(apk.is_file() and not apk.is_symlink() and policy.sha(apk)==build[field],
                "changed file in private stage")
        row = policy.rights_inventory(policy.contents(apk))
        require((row["payloadCount"],row["payloadDigest"])==expected and policy.sha(apk)==build[field],
                "changed compiled inventory, review the difference before signing")
        rows.append(row)
    return rows[0]


def stage_868(root, reference, private_dir, approved_config_sha, revision):
    """Full Gradle release + 868 rollback on the isolated build runner only.
    Immutable checked-out trees are disposable. No signing authority, uploader,
    callbacks into the owner job or installation. Review the returned build pins
    independently. The final signer must never execute Gradle or candidate code.
    """
    import hashlib
    import os
    import re
    import secrets
    import shutil
    import subprocess
    import tempfile
    import verify_private_candidate as policy
    from recovery_858_review import MAPPED_868
    from remote_signing_review import preview_868
    from protected_signing import REPO, BRANCH
    env=os.environ
    require(all(env.get(k)==v for k,v in dict(GITHUB_ACTIONS="true",RUNNER_ENVIRONMENT="github-hosted",
        GITHUB_REPOSITORY=REPO,GITHUB_REF="refs/heads/"+BRANCH,GITHUB_REF_PROTECTED="true",
        GITHUB_RUN_ATTEMPT="1",GITHUB_EVENT_NAME="workflow_dispatch",GITHUB_SHA=revision).items())
        and re.fullmatch("[0-9a-f]{40}",revision) and revision.strip("0") and
        env.get("GITHUB_ACTOR")==env.get("GITHUB_TRIGGERING_ACTOR")==REPO.split("/")[0]
        and not any(k.startswith("ANDROID_KEY") for k in env),"isolated owner build required")
    require(root.resolve()==Path(env["GITHUB_WORKSPACE"]).resolve() and
            private_dir.resolve()==private_dir and private_dir.is_dir() and
            private_dir.stat().st_mode & 0o077==0 and not any(private_dir.iterdir()) and
            not private_dir.is_relative_to(root.resolve()),"private staging volume required")
    tools=Path(env["ANDROID_HOME"])/"build-tools/34.0.0"
    require(policy.inspect(reference,tools,policy.HISTORICAL,ORIGIN_868)==LIVE_868,"wrong archived APK")
    config=_client_config(env["NOVAREHAB_FIREBASE_CONFIG_JSON"],approved_config_sha)
    previous,candidate=root/"previous",root/"candidate"
    for tree in (previous,candidate):
        require(tree.resolve()==tree and (tree/".git").is_dir() and
                not run("git","-C",tree,"ls-files","--others").strip(),
                "clean ephemeral checkout required")
    prepare(previous,candidate,version="868")
    with tempfile.TemporaryDirectory(dir=private_dir) as tmp:
        work=Path(tmp)
        stage=work/"stage"
        stage.mkdir(mode=0o700)
        shutil.copyfile(reference,stage/"original.apk")
        # No inherited runner tokens, GitHub credentials, signing secrets, or
        # shared init scripts. Both variants use the SAME ephemeral identity.
        child={k:env[k] for k in ("PATH","JAVA_HOME","ANDROID_HOME")}
        child.update(HOME=str(work),GRADLE_USER_HOME=str(work/"gradle"),LANG="C.UTF-8",
                     GITHUB_ACTIONS="true",REHAB_VERIFY_MIRROR="1")
        password=secrets.token_hex(32)
        ks=work/"stage.p12"
        child.update(ANDROID_KEYSTORE_PATH=str(ks),ANDROID_KEY_ALIAS="stage",
                     ANDROID_KEYSTORE_PASSWORD=password,ANDROID_KEY_PASSWORD=password)
        def execute(args,cwd,public=False):
            proc=subprocess.run(args,cwd=cwd,env=child,stdin=subprocess.DEVNULL,
                  stdout=subprocess.PIPE if public else subprocess.DEVNULL,stderr=subprocess.DEVNULL,
                  timeout=1200)
            require(proc.returncode==0,"private release stage failed")
            return proc.stdout
        store=["-keystore",ks,"-storepass:env","ANDROID_KEYSTORE_PASSWORD","-alias","stage"]
        execute(["keytool","-genkeypair","-noprompt","-keyalg","RSA","-keysize","2048",
                 "-storetype","PKCS12","-validity","2","-dname","CN=Private stage",*store],work)
        cert=hashlib.sha256(execute(["keytool","-exportcert",*store],work,True)).hexdigest()
        require(cert not in (policy.HISTORICAL,policy.DEBUG),"unexpected temporary signer")
        child["NOVAREHAB_FIREBASE_CONFIG_JSON"]=config
        for tree,name in ((candidate,"reviewed.apk"),(previous,"reviewed-recovery.apk")):
            execute(["gradle","-q","--no-daemon","--max-workers=2","--no-build-cache",
                     "-Dorg.gradle.jvmargs=-Xmx4096m -Dfile.encoding=UTF-8","app:assembleRelease"],tree)
            output=tree/"app/build/outputs/apk/release/app-release.apk"
            require(output.is_file() and output.resolve()==output,"unexpected release output")
            shutil.copyfile(output,stage/name)
        result=preview_868(stage,tools,cert,policy.sha(stage/"reviewed.apk"),
                           policy.sha(stage/"reviewed-recovery.apk"),MAPPED_868,mapped=True)
        inventory=checked_inventories_868(stage,result["build"])
        result.update(inventory)
        result["executionRevision"]=revision
        require(not (private_dir/"stage").exists(),"occupied handoff")
        stage.rename(private_dir/"stage")
        return result
