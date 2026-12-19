from pathlib import Path
import re

root = Path(__file__).resolve().parents[1]
text = (root / "docs/FEATURE_REGISTER.md").read_text(encoding="utf-8")
version = re.search(r'versionName\s+"([\d.]+)"', (root / "app/build.gradle").read_text(encoding="utf-8"))[1]
if f"Pregled različice {version} ·" not in text:
    raise SystemExit("Review open requirements for " + version)
required = set('AAC01 AAC02 AAC03 AAC04 AAC05 AAC06 AAC07 AAC08 AAC09 AAC10 AI01 AI02 AI03 AI04 AI05 AI06 AI07 AI08 AI09 AI10 AI11 AI12 AI13 AI14 AI15 AI16 AI17 AI18 AI19 AI20 CALL01 CALL02 CALL03 CALL04 CALL05 CALL06 CALL07 CALL08 CALL09 MAIL01 MAIL02 MAIL03 MAIL04 TV01 TV02 TV03 SYNC01 SYNC02 SYNC03 SYNC04 SYNC05 SYNC06 S0.1 S0.2 S0.3 S0.4 S0.5 S0.6 S0.7 S0.8'.split())
known = set()
pending = []
accepted = set()
for line in text.splitlines():
    if not line.startswith("| ") or line.startswith("| ID "):
        continue
    key, name, ordered, code, service, emulator, physical, approved, evidence = [s.strip() for s in line.strip("|").split("|")]
    if key in known or not name or not evidence or ordered != "DA":
        raise SystemExit("Missing or duplicate entry " + key)
    known.add(key)
    if {code, service, emulator, physical, approved} - {"—", "DA", "DELNO"}:
        raise SystemExit("Invalid stage " + key)
    if approved == "DA":
        accepted.add(key)
        if key.startswith("SYNC") and service != "DA":
            raise SystemExit("Service missing for " + key)
        if code != "DA" or physical != "DA":
            raise SystemExit("No physical acceptance " + key)
    else:
        pending.append(key)
if "S0.8" in accepted and any(key.startswith("SYNC") for key in pending):
    raise SystemExit("BETA 1 requires physical profile sync acceptance")
if required - known:
    raise SystemExit("Missing requirements " + str(sorted(required - known)))
print(version, "open:", ", ".join(pending))
