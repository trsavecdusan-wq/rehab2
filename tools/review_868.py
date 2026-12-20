"""Read-only public evidence. No personal files, uploads, private keys or installation."""
from collections import Counter
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import sys
import tempfile
from urllib.request import build_opener, HTTPRedirectHandler
from xml.etree import ElementTree as ET
import zipfile
from verify_private_candidate import HISTORICAL, inspect, require, sha


def archive():
    base = Path(os.environ["RUNNER_TEMP"])
    path = base/"fixture-868.zip"
    require(sha(path)=="ffc051550b57e77344c85d68e2757517c19d8c63d1e9d86815c9ae2491e6a8cf", "different archive")
    with tempfile.TemporaryDirectory(dir=base) as folder, zipfile.ZipFile(path) as src:
        require(src.namelist()==["rehab-release.apk"],"unexpected archive")
        dst = Path(folder)/"archive.apk"
        with src.open("rehab-release.apk") as apk, dst.open("xb") as target:
            require(0 < src.getinfo("rehab-release.apk").file_size < 350_000_000, "size")
            shutil.copyfileobj(apk, target)
        pin = sha(dst)
        info = inspect(dst, Path(os.environ["ANDROID_HOME"])/"build-tools/34.0.0", HISTORICAL, pin)
        require(info==("com.rehab2","1.2.868",11056),"version")
        print("Historical certificate confirmed on archived release only", *info, "APK SHA256", pin)


class NoRedirect(HTTPRedirectHandler):
    def redirect_request(self,*args,**kwargs):
        return None


def notices():
    # Ignore project URLs in metadata. Only exact reviewed public repositories are contacted.
    direct = re.findall(r'implementation\s*\(?\s*"([\w.]+):([\w.-]+):([\d.]+)"',
                        Path("app/build.gradle").read_text())
    require(len(direct)==len(set(direct))==8,"review dependency changes")
    for group, artifact, version in sorted(direct):
        google = group.startswith("androidx.") or group=="com.google.firebase"
        root = "https://dl.google.com/dl/android/maven2" if google else "https://repo.maven.apache.org/maven2"
        url = f"{root}/{group.replace('.','/')}/{artifact}/{version}/{artifact}-{version}.pom"
        try:
            with build_opener(NoRedirect()).open(url, timeout=10) as stream:
                doc = stream.read(1024*1024)
            require(b"<!DOCTYPE" not in doc.upper(), "unsafe XML")
            pom = ET.fromstring(doc)
            require(pom.findtext("{*}artifactId")==artifact,"identity")
            names = [e.text or "" for e in pom.findall("./{*}licenses/{*}license/{*}name")]
            label = "declares Apache 2" if any("apache" in n.lower() and "2" in n for n in names) else "review parent or terms"
            print(group, artifact, version, label, hashlib.sha256(doc).hexdigest())
        except Exception as reason:
            print(group, artifact, version, "unverified", type(reason).__name__)
    lock = json.loads(Path("backend/package-lock.json").read_text())
    deps = [r for p,r in lock["packages"].items() if p]
    require(deps and all(x.get("integrity","").startswith("sha512-") for x in deps),"dependency pin")
    print("Locked backend declarations",Counter(r.get("license","unknown") for r in deps))
    print("No attribution, reproduction or redistribution decision")


if __name__=="__main__":
    require(os.getenv("GITHUB_ACTIONS")=="true" and os.getenv("GITHUB_REPOSITORY")=="trsavecdusan-wq/rehab2",
            "hosted only")
    {"archive":archive, "notices":notices}[sys.argv[1]]()
