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
from verify_private_candidate import HISTORICAL, contents, inspect, require, sha


# Public Actions artifacts only. Never authorize a different installed APK.
ARCHIVES = {
    "858": "59d9454e12b9f075820def5008e403d3489085bed671fe4e2a7c0057c8440308",
    "16061916085": "0ff322668b8cf67bdf044e6b9046309381abd88aea0315f7d3cf32cb8fae0a3e",
    "16075829200": "31fd273b3a46229dc247ed52464f4bd29fce7ac1b6b812ac555888268ce0ddd4",
}


def archive(which="858", inventory=False):
    base = Path(os.environ["RUNNER_TEMP"])
    path = base/f"fixture-{which}.zip"
    require(sha(path)==ARCHIVES[which], "different archive")
    with tempfile.TemporaryDirectory(dir=base) as folder, zipfile.ZipFile(path) as src:
        require(src.namelist()==["rehab-release.apk"],"unexpected archive")
        dst = Path(folder)/"archive.apk"
        with src.open("rehab-release.apk") as apk, dst.open("xb") as target:
            require(0 < src.getinfo("rehab-release.apk").file_size < 350_000_000, "size")
            shutil.copyfileobj(apk, target)
        pin = sha(dst)
        info = inspect(dst, Path(os.environ["ANDROID_HOME"])/"build-tools/34.0.0", HISTORICAL, pin)
        require(info==("com.rehab2","1.2.858",11046),"version")
        print("Historical certificate confirmed on archived release only", which, *info, "APK SHA256", pin)
        if inventory:
            return pin, contents(dst)


def compare():
    original, first = archive(inventory=True)
    require(original=="4b3316f79443a435db291c885b3d46d2634faec44d29587869d8ff30bcb5f595",
            "different reference")
    for which in list(ARCHIVES)[1:]:
        pin, other = archive(which, inventory=True)
        changed = {k for k in first.keys() | other.keys() if first.get(k)!=other.get(k)}
        print("Reference comparison", which, "byte identical", pin==original,
              "changed entries", len(changed), "manifest", "AndroidManifest.xml" in changed,
              "dex", sum(k.endswith(".dex") for k in changed),
              "resources", sum(k.startswith(("res/","assets/")) or k=="resources.arsc" for k in changed),
              "native", sum(k.startswith("lib/") for k in changed))
    print("Archive evidence only. No installed APK identified or authorized.")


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
            if not names and group=="com.google.zxing":
                url = f"{root}/com/google/zxing/zxing-parent/{version}/zxing-parent-{version}.pom"
                require(pom.findtext("./{*}parent/{*}artifactId")=="zxing-parent" and
                        pom.findtext("./{*}parent/{*}version")==version, "different parent")
                with build_opener(NoRedirect()).open(url, timeout=10) as stream:
                    parent = ET.fromstring(stream.read(1024*1024))
                names = [e.text or "" for e in parent.findall("./{*}licenses/{*}license/{*}name")]
            label = "declares Apache 2" if any("apache" in n.lower() and "2" in n for n in names) else "review parent or terms"
            print(group, artifact, version, label, hashlib.sha256(doc).hexdigest())
        except Exception as reason:
            print(group, artifact, version, "unverified", type(reason).__name__)
    lock = Path("backend/pnpm-lock.yaml").read_text().split("\npackages:\n")[1].split("\nsnapshots:")[0]
    deps = re.findall(r"^  '?((?:@(?:aws|aws-sdk|smithy)/)?[\w-]+)@([0-9.]+)'?:\n    resolution: \{integrity: (sha512-[\w+/=]+)\}",lock,re.M)
    require(deps and len(deps)==len(re.findall(r"^  \S",lock,re.M)), "unrecognized dependency pin")
    licenses = Counter()
    for name,version,pin in deps:
        url = "https://registry.npmjs.org/"+name.replace("/","%2f")+"/"+version
        try:
            with build_opener(NoRedirect()).open(url, timeout=6) as stream:
                record = json.loads(stream.read(1024*1024))
        except (OSError,ValueError):
            licenses["unknown"] += 1
            continue
        require(record["name"]==name and record["version"]==version and
                record["dist"]["integrity"]==pin, "registry metadata mismatch")
        label = record.get("license")
        licenses[label if label in ("Apache-2.0","MIT","0BSD","BSD-3-Clause") else "review"] += 1
    print("Locked backend declarations",licenses)
    print("No attribution, reproduction or redistribution decision")


if __name__=="__main__":
    require(os.getenv("GITHUB_ACTIONS")=="true" and os.getenv("GITHUB_REPOSITORY")=="trsavecdusan-wq/rehab2",
            "hosted only")
    {"archive":archive, "notices":notices, "compare":compare}[sys.argv[1]]()
