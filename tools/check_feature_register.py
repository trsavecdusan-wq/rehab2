from pathlib import Path
import re

root = Path(__file__).resolve().parents[1]
text = (root / "docs/FEATURE_REGISTER.md").read_text(encoding="utf-8")
version = re.search(r'versionName\s+"([\d.]+)"', (root / "app/build.gradle").read_text(encoding="utf-8"))[1]
if f"Pregled različice {version} ·" not in text:
    raise SystemExit("Review open requirements for " + version)
required = set('AAC01 AAC02 AAC03 AAC04 AAC05 AAC06 AAC07 AAC08 AAC09 AAC10 AI01 AI02 AI03 AI04 AI05 AI06 AI07 AI08 AI09 AI10 AI11 AI12 AI13 AI14 AI15 AI16 AI17 AI18 AI19 AI20 CALL01 CALL02 CALL03 CALL04 CALL05 CALL06 CALL07 CALL08 CALL09 MAIL01 MAIL02 MAIL03 MAIL04 TV01 TV02 TV03 SYNC01 SYNC02 SYNC03 SYNC04 SYNC05 SYNC06 S0.1 S0.2 S0.3 S0.4 S0.5 S0.6 S0.7 S0.8'.split())

def review(document):
    known = set()
    pending = []
    accepted = set()
    for line in document.splitlines():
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
    if required != known:
        raise SystemExit("Unregistered or missing requirements " + str(sorted(required ^ known)))
    if "S0.8" in accepted and pending:
        raise SystemExit("BETA 1 requires individual acceptance of all outstanding requirements")
    return pending


def check_acceptance_rules():
    """Synthetic transitions only. No entry in this fixture is a real test result."""
    def grid(overrides):
        return "\n".join("| " + " | ".join([key, "example", "DA", *overrides.get(key, ["DA"] * 5), "fixture"]) + " |"
                         for key in sorted(required))

    if review(grid({})):
        raise SystemExit("Invalid complete acceptance fixture")
    for key in sorted(required - {"S0.8"}):
        # Even a complete implementation with a configured service is not acceptance.
        try:
            review(grid({key: ["DA", "DA", "DA", "DA", "—"]}))
        except SystemExit as error:
            if "individual acceptance" not in str(error):
                raise
        else:
            raise SystemExit("Premature acceptance allowed with " + key + " open")
    for key, state in [
        ("AAC09", ["DELNO", "DA", "DA", "DA", "DA"]),
        ("AI19", ["DA", "DA", "DA", "—", "DA"]),
        ("SYNC02", ["DA", "DELNO", "DA", "DA", "DA"]),
    ]:
        try:
            review(grid({key: state}))
        except SystemExit:
            continue
        raise SystemExit("Invalid evidence accepted for " + key)
    print("Synthetic register checks:", len(required) + 3)


def combined_review(core_pending, extension_states):
    outstanding = {key for key, state in extension_states.items() if state != "POTRJENO"}
    if "S0.8" not in core_pending and outstanding:
        raise SystemExit("BETA 1 requires individual acceptance of every extension")
    return sorted(set(core_pending) | outstanding)


def check_extensions():
    expected = set("ROLE01 ROLE02 ROLE03 DEV01 DEV02 DEV03 DEV04 DEV05 SET01 SET02 SET03 SET04 DIST01 DIST02 LIC01 LIC02 LIC03 LIC04 ORG01 ORG02 ORG03 DESK01 DESK02 DESK03 DESK04 MOD01 MOD02 MOD03".split())
    registered = set()
    stages = {}
    for line in (root / "docs/EXTENSION_REGISTER.md").read_text(encoding="utf-8").splitlines():
        if line.startswith("| ") and not line.startswith("| ID "):
            key, name, status, criterion = [s.strip() for s in line.strip("|").split("|")]
            if (not name or not criterion or key in registered or key in required or
                    status not in {"NAROČENO", "DELNO", "PREVERJENO V CI", "FIZIČNO PREVERJENO", "POTRJENO"}):
                raise SystemExit("Invalid extension " + key)
            registered.add(key)
            stages[key] = status
    if expected != registered:
        raise SystemExit("Missing or unexpected extension " + str(sorted(expected ^ registered)))
    evidence = set()
    for line in (root / "docs/WORKSPACE_EVIDENCE.md").read_text(encoding="utf-8").splitlines():
        if line.startswith("| ") and not line.startswith("| ID "):
            key, proof, scope, remaining = [s.strip() for s in line.strip("|").split("|")]
            if key in evidence or not all((proof, scope, remaining)):
                raise SystemExit("Missing or repeated evidence for " + key)
            evidence.add(key)
    if evidence != expected:
        raise SystemExit("Extension evidence mismatch: " + str(sorted(expected ^ evidence)))
    # A previous 60-item review must never clear the 88-item decision.
    all_done = dict.fromkeys(expected, "POTRJENO")
    for item in expected:
        for state in ("DELNO", "PREVERJENO V CI", "FIZIČNO PREVERJENO"):
            fixture = {**all_done, item: state}
            if combined_review(["S0.8"], fixture) != sorted(["S0.8", item]):
                raise SystemExit("Missing extension in open report")
            try:
                combined_review([], fixture)
            except SystemExit:
                continue
            raise SystemExit("Premature acceptance allowed with " + item)
    if combined_review([], all_done):
        raise SystemExit("Complete synthetic extension review failed")
    print("Extension register:", len(expected), "early acceptance blocks:", 3*len(expected))
    return stages


if __name__ == "__main__":
    stages = check_extensions()
    from check_android_contracts import verify as verify_android_contracts
    verify_android_contracts()
    pending = combined_review(review(text), stages)
    check_acceptance_rules()
    from private_phase import verify as verify_phases
    verify_phases(required, stages)
    print(version, "open:", ", ".join(pending))
