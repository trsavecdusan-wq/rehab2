"""Install only a pinned, private graphics addendum. Requires a checked, single-profile
backup from that device. Never overwrite content, modify the catalogue or reset an app."""
import argparse, hashlib, json, os, re, secrets, subprocess
from pathlib import Path
from prepare_soca_beta import OUT, digest, read

def run():
    parser=argparse.ArgumentParser()
    parser.add_argument("serial")
    parser.add_argument("backup",type=Path)
    parser.add_argument("--activate",action="store_true")
    args=parser.parse_args()
    adb=[str(Path(os.environ["LOCALAPPDATA"])/"Android/Sdk/platform-tools/adb.exe"),"-s",args.serial]
    def shell(command):
        return subprocess.check_output(adb+["shell",command],encoding="utf-8",timeout=120).strip()
    if shell("getprop ro.product.model") not in {"SM-X306B","SM-T575"}:
        raise RuntimeError("Not a test tablet")
    receipt=read(args.backup/"result.json")
    audit=read(args.backup/"audit-hashes.json")
    if not (args.backup/"recovery-key.dpapi").is_file() or receipt["sourceVersionCode"]!=audit["sourceVersionCode"]:
        raise RuntimeError("Incomplete backup")
    if not (args.backup/receipt["file"]).is_file():
        raise RuntimeError("Missing encrypted backup")
    owners=[x.split("/")[-1] for x in audit["entries"] if re.fullmatch(r"private/aac-patients/[0-9a-f-]{36}",x)]
    if len(owners)!=1: raise RuntimeError("Ambiguous profile")
    key=digest(owners[0].encode())
    parent="/sdcard/Android/data/com.rehab2/files/NovaRehab/ContentPacks/Beta1"
    final=parent+"/"+key
    staged=parent+"/pending-"+key
    checksum=digest((OUT/"index.json").read_bytes())
    if checksum not in Path("app/src/main/java/com/rehab2/aac/SocaBeta.kt").read_text(encoding="utf8"):
        raise RuntimeError("Unsigned content index")
    doc=read(OUT/"index.json")
    expected={"images/"+r[k]+".png":r[k] for r in doc["nodes"] for k in ("realistic","illustrated","original") if k in r}
    expected["index.json"]=checksum
    if shell("test -e "+final+" && echo exists || echo new")!="new": raise RuntimeError("Existing pack retained")
    if not args.activate:
        shell("mkdir -p "+parent+" && mkdir "+staged)
        for file in ("images","index.json"):
            subprocess.run(adb+["push",str(OUT/file),staged+"/"],check=True,timeout=420,stdout=subprocess.DEVNULL)
    listing=shell("cd "+staged+" && sha256sum index.json images/*.png")
    actual={entry.split()[-1]:entry.split()[0] for entry in listing.splitlines()}
    if expected!=actual: raise RuntimeError("Invalid transfer; previous view remains active")
    if args.activate:
        if "versionName=1.2.1078" not in shell("dumpsys package com.rehab2 | grep versionName"):
            raise RuntimeError("Candidate not installed")
        shell("test ! -e "+final+" && mv -T "+staged+" "+final)
    print("activated" if args.activate else "staged",len(actual)-1,"verified images",checksum)

if __name__=="__main__":
    run()
