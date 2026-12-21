"""Read-only Xiaomi intake for a separately approved USB station.

The station owns the connection, OS security review and physical identification.
This module cannot start ADB, supply consent, install, grant or modify anything.
Pass the serial selected from Invoke-RehabLightCheck -Task Devices and a trusted
read transport that raises on errors. Keep all raw responses in memory only.
"""
import re
from pathlib import Path
from check_beta_evidence import ARCHIVE, digest, read
from dataclasses import dataclass, field
from restore_858 import LIVE, ORIGIN, origin_for
from verify_private_candidate import HISTORICAL, require, sha


@dataclass(frozen=True)
class Snapshot:
    serial: str = field(repr=False)
    path: str = field(repr=False)
    details: dict


def probe(serial, model, inventory, transport, *, station_verified, physical_usb_confirmed, version="858"):
    _, archive, live, _ = origin_for(version)
    require(station_verified is True and physical_usb_confirmed is True, "hold USB")
    require(re.fullmatch(r"[a-zA-Z0-9][a-zA-Z0-9_-]{3,63}",serial) and
            not serial.lower().startswith("emulator-"), "physical serial required")
    # Model must have been checked separately in the phone's settings.
    require(model in ("Xiaomi 11T Pro","2107113SG","2107113SI","2107113SR"),"wrong model")
    matches=[line.split() for line in inventory.splitlines() if line.split()[:1]==[serial]]
    require(len(matches)==1 and matches[0][1:2]==["device"],"not authorized or ambiguous")
    def query(*args):
        return transport("-s",serial,"shell",*args).strip()
    def identify():
        require(query("getprop","ro.product.manufacturer").lower()=="xiaomi" and
                query("getprop","ro.product.model")==model and
                query("getprop","ro.product.device")=="vili" and
                query("am","get-current-user")=="0","wrong target or Android user")
    identify()
    sdk=query("getprop","ro.build.version.sdk")
    require(re.fullmatch(r"[1-9]\d{1,2}",sdk) and int(sdk)>=26,"Android API")
    release=query("getprop","ro.build.version.release")
    require(re.fullmatch(r"[1-9]\d?(?:\.\d{1,2}){0,2}",release),"Android release")
    def installed():
        line=query("pm","path","--user","0",live[0])
        require(re.fullmatch(r"package:/data/app/(?:[A-Za-z0-9_~=-]+/)?com\.rehab2-[A-Za-z0-9_=-]+/base\.apk",line),
                "package missing, split or unexpected path")
        return line[8:]
    path=installed()
    raw=query("dumpsys","package",live[0])
    require(re.findall(r"(?m)^\s*versionCode=(\d+)(?=\s|$)",raw)==[str(live[2])] and
            re.findall(r"(?m)^\s*versionName=(\S+)",raw)==[live[1]],"unexpected version")
    # The archived bytes were independently verified with apksigner. Never
    # infer signer identity from Android's abbreviated signatures= field.
    require(query("sha256sum",path).split()==[archive,path],"not the reviewed signed APK")
    require(installed()==path,"package changed")
    identify()
    return Snapshot(serial,path,dict(model=model,android=release,api=int(sdk),package=live[0],
                version=live[1],code=live[2],apk=archive,certificateByExactMatch=HISTORICAL,
                approvedForBackup=False,approvedForInstall=False))


def verify_probes(before, after, *, version):
    _, origin, live, _ = origin_for(version)
    require(type(before) is type(after) is Snapshot and before is not after and before==after and before.details["apk"]==origin and
            before.details["version"]==live[1] and before.details["package"]==live[0] and
            before.details["code"]==live[2] and before.details["certificateByExactMatch"]==HISTORICAL,"recheck source")


def inspect_copy(folder, before, after, *, reader_sha, candidate_sha, version="858"):
    """Private transfer consistency only. Never decrypt or claim a restore."""
    verify_probes(before, after, version=version)
    _, origin, live, _ = origin_for(version)
    folder=Path(folder)
    require(folder.is_dir() and not folder.is_symlink(),"backup folder")
    info=read(folder/"result.json")
    require(info["status"]=="VERIFIED_ENCRYPTED_BACKUP" and
            info["sourceVersionCode"]==str(live[2]) and
            info["readerHash"]==digest(reader_sha) and
            info["candidateHash"]==digest(candidate_sha) and
            len({reader_sha,candidate_sha,origin})==3,"backup binding")
    require(ARCHIVE.fullmatch(info["file"]),"unexpected archive path")
    archive=folder/info["file"]
    require(archive.is_file() and not archive.is_symlink() and archive.stat().st_size>0 and
            sha(archive)==digest(info["sha256"]),"archive mismatch")
    return dict(transferConsistent=True,restored=False,approvedForInstall=False)
