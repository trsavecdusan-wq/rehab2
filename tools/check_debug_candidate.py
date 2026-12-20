"""Verify the hosted debug artifact. Never signs or installs anything."""
import hashlib
import json
from pathlib import Path
import re
import subprocess
import sys


def expect(condition):
    if not condition:
        raise ValueError("Invalid development APK metadata")


def metadata(gradle, badging, signature, sha):
    version = re.findall(r'^\s*versionName\s+"([0-9.]+)"\s*$', gradle, re.M)
    number = re.findall(r'^\s*versionCode\s+(\d+)\s*$', gradle, re.M)
    expect(len(number) == len(version) == 1 and int(number[0]) > 0 and int(number[0]) % 2 == 0)
    expect(re.fullmatch(r"[a-f0-9]{40}", sha))
    expect(re.fullmatch(r"1\.2\.\d+", version[0]))
    package = re.findall(r"^package: name='([^']+)' versionCode='([^']+)' versionName='([^']+)'", badging, re.M)
    expect(package == [("com.rehab2", number[0], version[0])])
    expect("application-debuggable" in badging.splitlines())
    cert = re.findall(r"^Signer #\d+ certificate SHA-256 digest: ([a-fA-F0-9]{64})$", signature, re.M)
    expect(len(cert) == 1)
    return dict(commit=sha, package="com.rehab2", versionName=version[0], versionCode=int(number[0]),
                certificateSha256=cert[0].lower(), variant="debug", approvedForInstall=False)


def self_test():
    code = 'versionName "1.2.1094"\nversionCode 11282\n'
    apk = "package: name='com.rehab2' versionCode='11282' versionName='1.2.1094' platformBuildVersionName='14'\napplication-debuggable\n"
    sig = "Signer #1 certificate SHA-256 digest: " + "1" * 64 + "\n"
    commit = "b" * 40
    record = metadata(code, apk, sig, commit)
    expect(record["versionCode"] == 11282 and record["approvedForInstall"] is False)
    cases = [
        (code, apk.replace("com.rehab2", "com.other"), sig, commit),
        (code, apk.replace("1094", "1092"), sig, commit),
        (code, apk.replace("11282", "11280"), sig, commit),
        (code.replace("11282", "11283"), apk.replace("11282", "11283"), sig, commit),
        (code, apk.replace("application-debuggable", ""), sig, commit),
        (code, apk, "", commit), (code, apk, sig * 2, commit),
        (code, apk, sig, "not-a-commit"), (code + code, apk, sig, commit)
    ]
    for args in cases:
        try:
            metadata(*args)
        except ValueError:
            continue
        raise AssertionError("Unexpected acceptance")
    print("Debug APK metadata: positive fixture and", len(cases), "reject cases passed")


def verify(sdk, sha):
    base = Path(sdk) / "build-tools/34.0.0"
    apk = Path("app/build/outputs/apk/debug/app-debug.apk")
    expect(subprocess.check_output(["git", "rev-parse", "HEAD"], text=True).strip() == sha)
    def digest():
        with apk.open("rb") as stream:
            return hashlib.file_digest(stream, "sha256").hexdigest()
    before = digest()
    signature = subprocess.check_output([base / "apksigner", "verify", "--print-certs", apk], text=True)
    badging = subprocess.check_output([base / "aapt", "dump", "badging", apk], text=True)
    # Check the final merged manifest too, not only the source declaration.
    tree = subprocess.check_output([base/"aapt", "dump", "xmltree", apk, "AndroidManifest.xml"], text=True)
    activities = re.split(r"(?m)^\s*E: activity\s+\(",tree)[1:]
    for name in ("PatientSetupWizardActivity","workspace.WorkspaceActivity","workspace.InvitationReader"):
        matches = [a.split("E: ",1)[0] for a in activities
                   if re.search(r'android:name[^=\n]*="(?:com\.rehab2)?\.'+re.escape(name)+r'"',a.split("E: ",1)[0])]
        expect(len(matches)==1 and re.search(r"android:exported[^=\n]*=\(type 0x12\)0x0+\b", matches[0]))
    info = metadata(Path("app/build.gradle").read_text(encoding="utf-8"), badging, signature, sha)
    expect(digest() == before)
    info["apkSha256"] = before
    manifest = json.dumps(info, indent=2, sort_keys=True)
    apk.with_name("debug-verification.json").write_text(manifest + "\n", encoding="utf-8")
    print(manifest)


if __name__ == "__main__":
    if sys.argv[1:] == ["--self-test"]:
        self_test()
    else:
        verify(*sys.argv[1:])
