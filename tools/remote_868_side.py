"""Independent, synthetic 1100 controller trial. Never accept a signing input."""
import hashlib
import os
from pathlib import Path
import re
import secrets
import shutil
import subprocess as sp
import time
from xml.etree import ElementTree as ET
from verify_private_candidate import HISTORICAL, SOURCE_1100, inspect, require, run, sha

TRIAL = "org.novarehab.trial1100.inspect"
BASE = "com.rehab2"
CONTROLLERS = ("AacFixedTopRow.kt", "AacTilePress.kt")


def compile_trial(out, sdk, other_cert, work):
    require(os.getenv("GITHUB_ACTIONS")=="true" and os.getenv("LAB_HOST")=="github-hosted",
            "hosted only")
    require(not any(k.startswith(("ANDROID_KEY","NOVAREHAB_FIREBASE")) for k in os.environ),
            "no release credentials")
    root = Path("candidate")
    require(run("git","-C",root,"rev-parse","HEAD").strip()==SOURCE_1100 and
            not run("git","-C",root,"status","--porcelain").strip(),"source pin")
    src = Path(__file__).resolve().parents[1]/"tests/beta-s0/side1100"
    project = work/"trial"
    main = project/"app/src/main"
    java = main/"java"
    java.mkdir(parents=True)
    for name in ("settings.gradle","build.gradle","gradle.properties"):
        shutil.copyfile(root/name,project/name)
    shutil.copyfile(src/"build.gradle",project/"app/build.gradle")
    shutil.copyfile(src/"AndroidManifest.xml",main/"AndroidManifest.xml")
    for name in CONTROLLERS:
        shutil.copyfile(root/"app/src/main/java/com/rehab2/aac"/name,java/name)
    for name in ("DemoActivity.kt","Fixture.kt","Installed858.kt"):
        shutil.copyfile(src/name,java/name)
    sp.run(["gradle","-q","--no-daemon","--max-workers=2","app:assembleRelease"],
           cwd=project,env=dict(os.environ,REHAB_VERIFY_MIRROR="1"),check=True)
    unsigned = project/"app/build/outputs/apk/release/app-release-unsigned.apk"
    from xml.etree import ElementTree
    allowed = ElementTree.parse(main/"AndroidManifest.xml").findall("queries/package")
    require(len(allowed)==1 and allowed[0].get("{http://schemas.android.com/apk/res/android}name")==BASE,
            "only one permitted package query")
    tree = run(sdk/"aapt","dump","xmltree",unsigned,"AndroidManifest.xml")
    require(re.findall(r"E: ([\w.-]+)",tree)==["manifest","uses-sdk","queries","package","application","activity",
            "intent-filter","action","category"],"unexpected component or permission")
    require(tree.count('"'+BASE+'"')>=1 and "sharedUserId" not in tree and "android.intent.action.MAIN" in tree and
            "android.intent.category.LAUNCHER" in tree and
            re.search(r"android:allowBackup[^\n]*\(type 0x12\)0x0+\s",tree),"unsafe trial")
    require("uses-permission" not in run(sdk/"aapt","dump","permissions",unsigned),"permissions")
    ks = work/"synthetic-trial.p12"
    env = dict(os.environ,TRIAL_PASSWORD=secrets.token_hex(24))
    sp.run(["keytool","-genkeypair","-noprompt","-alias","synthetic","-storetype","PKCS12",
            "-keystore",ks,"-storepass:env","TRIAL_PASSWORD","-keyalg","RSA","-keysize","2048",
            "-validity","30","-dname","CN=REHAB TEST synthetic only"],env=env,check=True)
    cert = hashlib.sha256(sp.check_output(["keytool","-exportcert","-keystore",ks,"-alias","synthetic",
                            "-storepass:env","TRIAL_PASSWORD"],env=env)).hexdigest()
    require(cert not in {HISTORICAL,other_cert},"trial certificate reuse")
    dst = out/"trial.apk"
    sp.run([sdk/"apksigner","sign","--ks",ks,"--ks-pass","env:TRIAL_PASSWORD","--out",dst,unsigned],
           env=env,check=True)
    require(inspect(dst,sdk,cert,sha(dst))==(TRIAL,"1.2.1100-isolated",11288),"trial identity")
    from verify_private_candidate import contents
    import json
    def fingerprint(apk):
        entries = sorted((name,mode,value.hex()) for name,(mode,value) in contents(apk).items())
        return hashlib.sha256(json.dumps(entries,separators=(",",":")).encode()).hexdigest()
    pin = fingerprint(dst)
    require(fingerprint(unsigned)==pin,"synthetic payload changed at signing")
    print("Trial payload SHA256",pin)
    print("Verified isolated launcher, no permissions, distinct disposable signer")
    return cert,pin


def make_metadata_fixture(work, sdk, ks, env, dst, live):
    # No app code, data or services. For fast *negative* signer checks only.
    manifest = work/"AndroidManifest.xml"
    manifest.write_text(f"""<manifest xmlns:android="http://schemas.android.com/apk/res/android"
        package="com.rehab2" android:versionCode="{live[2]}" android:versionName="{live[1]}">
        <uses-sdk android:minSdkVersion="26" android:targetSdkVersion="34"/>
        <application android:hasCode="false" android:allowBackup="false"/>
    </manifest>""")
    raw, aligned = work/"stub.apk", work/"aligned.apk"
    sp.run([sdk/"aapt","package","-M",manifest,"-I",sdk.parents[1]/"platforms/android-34/android.jar",
            "-F",raw],check=True)
    sp.run([sdk/"zipalign","4",raw,aligned],check=True)
    sp.run([sdk/"apksigner","sign","--ks",ks,"--ks-pass","env:ANDROID_KEYSTORE_PASSWORD",
            "--out",dst,aligned],env=env,check=True)
    print("Negative control only: synthetic REHAB metadata with no application code")


def exercise(out, pins, adb, sh, offline):
    from restore_858 import origin_for
    _, _, live, _ = origin_for("868" if "11056" in pins else "858")
    code = str(live[2])
    require(set(pins)=={code,"trial"} and not sh("pm","list","packages",TRIAL),"dirty lab")
    marker = "/sdcard/Android/data/com.rehab2/files/side-lab.txt"

    def install(name):
        offline()
        apk = out/(name+".apk")
        require(sha(apk)==pins[name] and "Success" in adb("install",str(apk)),"lab install")

    def uid(pkg):
        value = sh("pm","list","packages","-U",pkg)
        match = re.fullmatch("package:"+re.escape(pkg)+r"\s+uid:(\d+)",value)
        require(match,"unexpected package match")
        return match[1]

    def original():
        state = sh("dumpsys","package",BASE)
        require(f"versionCode={code} " in state and "versionName="+live[1] in state,"base version")
        path = sh("pm","path",BASE).removeprefix("package:")
        require(path.startswith("/data/app/") and path.endswith("/base.apk"),"base path")
        digest = sh("sha256sum",path).split()[0]
        require(digest==pins[code] and sh("cat",marker)=="fixtureRehab","base modified")
        return uid(BASE),path,digest

    install(code)
    sh("mkdir","-p",marker.rsplit("/",1)[0])
    sh("test ! -e "+marker+" && echo fixtureRehab > "+marker)
    before = original()
    install("trial")
    require(uid(TRIAL)!=before[0] and original()==before,"not isolated")
    sh("am","start","-W","-n",TRIAL+"/.DemoActivity")

    def screen(first, count):
        time.sleep(0.5)
        sh("uiautomator","dump","/data/local/tmp/lab.xml")
        root = ET.fromstring(adb("exec-out","cat","/data/local/tmp/lab.xml"))
        cells = [n for n in root.iter("node") if n.get("package")==TRIAL and
                 n.get("clickable")=="true" and n.get("enabled")=="true"]
        require(len(cells)==count+3 and [n.get("content-desc") for n in cells[:5]]==first,
                "unexpected grid or fixed controls")
        return cells

    def tap(cells,label):
        hits = [n for n in cells if label in (n.get("content-desc"),n.get("text"))]
        require(len(hits)==1,"missing trial control")
        x,y,r,b = map(int,re.findall(r"\d+",hits[0].get("bounds")))
        sh("input","tap",str((x+r)//2),str((y+b)//2))

    sl = ["DA","NE","HVALA","RAZUMEM","NE RAZUMEM"]
    uk = ["ТАК","НІ","ДЯКУЮ","РОЗУМІЮ","НЕ РОЗУМІЮ"]
    tap(screen(sl,25),"PREVERI")
    for _ in range(5):
        time.sleep(1)
        sh("uiautomator","dump","/data/local/tmp/lab.xml")
        dialog = ET.fromstring(adb("exec-out","cat","/data/local/tmp/lab.xml"))
        labels = [n.get("text") for n in dialog.iter("node") if n.get("package")==TRIAL]
        expected = [f"Različica {live[1]} / {code}", "Enotni paket  ✓ Ujema se",
                    "Podpis  × Se razlikuje", "APK  × Se razlikuje", "SHA-256", pins[code]]
        if any((v or "").splitlines()==expected for v in labels):
            break
    else:
        raise ValueError("must recognize test version but reject both laboratory signer and bytes")
    print("PASS offline inspection recognized version and rejected both non-release certificate and bytes")
    sh("input","keyevent","KEYCODE_BACK")
    tap(screen(sl,25),"PIJAČA")
    tap(screen(sl,7),"VODA")
    tap(screen(sl,7),"SL / UK")
    tap(screen(uk,7),"ХОЛОДНА")
    tap(screen(uk,7),"НІ")
    middle = screen(uk,7)
    require(any(n.get("content-desc")=="ВОДА" for n in middle),"skipped parent")
    tap(middle,"НІ")
    tap(screen(uk,25),"ВИХІД")
    offline()
    require(original()==before,"reference changed")
    print("PASS",code,"unchanged APK digest, path, UID and marker. Separate trial UID, 25 tiles, SL/UK, two levels, NE")
