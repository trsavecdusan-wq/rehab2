"""868 cold reader rehearsal. Only imported by the isolated hosted guest lab.
No production credentials, physical targets, published artifacts or live restore.
"""
import base64
import hashlib
import json
from pathlib import Path
import re
import secrets
import subprocess as sp
import tempfile
import time

from verify_private_candidate import require, sha

FILES = "/sdcard/Android/data/com.rehab2/files/"
BACKUPS = FILES+"backup-exports/"
READER = "com.novarehab.s0backup/.BackupReader"


def compile_reader(out, sdk, ks, env):
    # Reuse the production backup path and its existing instrumentation, unchanged.
    sp.run(["bash","tests/beta-s0/backup-reader/build.sh",out/"11288.apk"],cwd="lab",check=True)
    sp.run([sdk/"apksigner","sign","--ks",ks,"--ks-key-alias","fixture",
            "--ks-pass","env:ANDROID_KEYSTORE_PASSWORD","--key-pass","env:ANDROID_KEY_PASSWORD",
            "--out",out/"cold.apk","lab/build/s0-backup-reader/aligned.apk"],env=env,check=True)
    sp.run([sdk/"apksigner","verify",out/"cold.apk"],check=True)
    data = Path("candidate/app/src/main/java/com/rehab2/data")
    check = out/"Extract.java"
    check.write_text("""
import com.rehab2.data.PatientArchive;
import java.io.*;
public class Extract {
    public static void main(String[] args) throws Exception {
        char[] secret = new BufferedReader(new InputStreamReader(System.in)).readLine().toCharArray();
        PatientArchive.restore(new File("offsite.rhb"), new File("extracted"), secret);
    }
}
""")
    sp.run(["javac","--release","11","-d",out,check,
            *[data/(n+".java") for n in ("PlatformAtomicFiles","ProtectedEnvelope","PatientArchive")]],check=True)
    pins={n:sha(out/(n+".apk")) for n in ("11056","11288","probe","cold")}
    (out/"pin").write_text(json.dumps(dict(pins,role="contact")))


def snapshot(tmp, tool, serial, adb, candidate, secret):
    binding=hashlib.sha256(b"RHB1."+candidate.encode()+b"."+secret).hexdigest()
    status=tmp/"result"
    with status.open("xb") as stream:
        proc=sp.Popen([tool,"-s",serial,"shell","am","instrument","-w","-r",
            "-e","mode","backup","-e","candidateHash",candidate,
            "-e","keyCommitment",binding,READER],stdout=stream,stderr=sp.DEVNULL)
        try:
            until=time.monotonic()+80
            while proc.poll() is None and time.monotonic()<until:
                found=re.search(rb'INSTRUMENTATION_STATUS: handoff=RHB1\.([a-f0-9-]{36})\.([A-Za-z0-9_-]{563})\r?\n',status.read_bytes())
                if found:
                    pub=tmp/"session.der"
                    pub.write_bytes(base64.urlsafe_b64decode(found[2]+b"="))
                    packet=tmp/"sealed.bin"
                    sp.run(["openssl","pkeyutl","-encrypt","-pubin","-inkey",pub,
                        "-keyform","DER","-out",packet,"-pkeyopt","rsa_padding_mode:oaep",
                        "-pkeyopt","rsa_oaep_md:sha256","-pkeyopt","rsa_mgf1_md:sha256"],
                        input=secret,check=True,timeout=10)
                    adb("push",str(packet),BACKUPS+"handoff-"+found[1].decode()+"/sealed.bin")
                    break
                time.sleep(.2)
            require(proc.wait(timeout=150)==0,"instrumentation failed")
        finally:
            if proc.poll() is None:
                proc.kill()
                proc.wait()
    fields=dict(re.findall(r"^INSTRUMENTATION_RESULT: (\w+)=(.*)$",status.read_text(),re.M))
    if fields.get("status")!="VERIFIED_ENCRYPTED_BACKUP":
        code=fields.get("reason","")
        raise ValueError("cold backup rejected: "+(code if re.fullmatch("[A-Z_]{1,100}",code) else "unknown"))
    require(fields.get("sourceVersionCode")=="11056" and int(fields["files"])>0 and
            int(fields["bytes"])>0 and re.fullmatch("[a-f0-9-]{36}[.]rhb",fields["file"]),"invalid receipt")
    archive=tmp/"offsite.rhb"
    adb("pull",BACKUPS+fields["file"],str(archive))
    require(sha(archive)==fields["sha256"] and archive.read_bytes()[:5]==b"RHBK\x02","archive mismatch")


def exercise(out,pins,tool,serial,adb,sh,offline,surface):
    offline()
    require(serial=="emulator-5554" and sh("getprop","ro.hardware").startswith("ranchu"),"guest only")
    for name in ("11056","probe","cold"):
        file=out/(name+".apk")
        require(sha(file)==pins[name] and "Success" in adb("install","-t",str(file)), "fixture install")
    def contact():
        result=sh("am","instrument","-w","-e","role","contact","org.example.rehearsal/.Check")
        require("INSTRUMENTATION_RESULT: result=verified11056" in result and
                "INSTRUMENTATION_CODE: -1" in result,"legacy role or local credential changed")
    contact()
    require("Status: ok" in sh("am","start","-W","-n","com.rehab2/.MainActivity") and
            surface(720,1600,11056),"contact not visible")
    sh("am","force-stop","com.rehab2")
    marker=FILES+"NovaRehab2/check.txt"
    sh("mkdir","-p",FILES+"NovaRehab2")
    sh("test ! -e "+marker+" && echo rehearsal868 > "+marker)
    offline()
    with tempfile.TemporaryDirectory(dir=out) as folder:
        tmp=Path(folder)
        secret=secrets.token_hex(32).encode("ascii")
        snapshot(tmp,tool,serial,adb,pins["11288"],secret)
        print("PASS 868 encrypted backup and independent export checksum")
        def extract(password):
            return sp.run(["java","-cp",out,"Extract"],cwd=tmp,input=password+b"\n",
                          stderr=sp.DEVNULL,timeout=90).returncode
        require(extract(b"0"*64)!=0 and not (tmp/"extracted").exists(),"invalid recovery accepted")
        require(extract(secret)==0,"independent restore failed")
        root=tmp/"extracted/tree"
        manifest=json.loads((root/"snapshot.json").read_bytes())
        require(manifest["versionCode"]==11056 and manifest["readerVersionCode"]==11288 and
                (root/"external-0/NovaRehab2/check.txt").read_text().strip()=="rehearsal868" and
                (root/"clinical.rdb").is_file() and not (root/"private/live-backend.json").exists(),
                "invalid restored inventory")
        prefs=json.loads((root/"preferences.json").read_bytes())
        roles={d["name"]:{r["key"]:r["value"] for r in d["entries"]} for d in prefs["documents"]}
        role=roles["call_role"]
        require(role.get("patient_name")=="Fixture A" and role.get("language")=="uk" and
                "peer" not in role and roles["call_transcription"].get("peer") is False,
                "contact preference mismatch or portable grant")
    contact()
    require(sh("cat",marker)=="rehearsal868","external data changed")
    offline()
    print("PASS independent decrypt, wrong key refused, preferences, database, external bytes, device-bound grant preserved on source only")
