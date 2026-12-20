"""MOD01: lightweight source boundary check. No Android SDK, devices or build."""
import json
from pathlib import Path
import re
from graphlib import TopologicalSorter, CycleError

ROOT = Path(__file__).resolve().parents[1]
BASE = ROOT / "app/src/main/java/com/rehab2"


def imports(source, owner=None, siblings=()):
    code = re.sub(r'/\*.*?\*/|//[^\n]*|"(?:\\.|[^"\\])*"', ' ', source, flags=re.S)
    symbols = re.findall(r'\bimport\s+(?:static\s+)?([\w.*]+)\s*;', code)
    if any(not name.startswith(('java.', 'javax.', 'com.rehab2.')) for name in symbols):
        raise ValueError("Adapter or SDK import in a pure core")
    if re.search(r'\b(?:android|androidx)\.', code):
        raise ValueError("Android dependency in a pure core")
    if re.search(r'\b(?:org\.json|kotlin|kotlinx|dalvik|java\.awt)\.', code):
        raise ValueError("Adapter reference in a pure core")
    refs = set()
    for symbol in re.findall(r'\bcom\.rehab2\.([\w.]+(?:\.\*)?)', code):
        parts = symbol.split('.')
        if '*' in parts:
            raise ValueError("Wildcard hides core dependencies")
        for idx, part in enumerate(parts):
            if part[:1].isupper():
                refs.add('/'.join(parts[:idx+1]))
                break
    if owner:
        package, name = owner.rsplit('/',1)
        if not re.search(r'\bpackage\s+com\.rehab2\.'+re.escape(package.replace('/','.'))+r'\s*;',code):
            raise ValueError("Wrong core package")
        refs.update(package+'/'+item for item in siblings
                    if item != name and re.search(r'\b'+re.escape(item)+r'\b',code))
        refs.discard(owner)
    return refs


def affected(graph, changed):
    selected = set(changed)
    for name in TopologicalSorter(graph).static_order():
        if graph[name] & selected:
            selected.add(name)
    return selected


def verify():
    spec = json.loads((ROOT / "docs/ANDROID_CORE.json").read_text(encoding="utf-8"))
    contracts = spec["contracts"]
    if spec["schema"] != 1 or not contracts:
        raise SystemExit("Missing Android contracts")
    graph = {}
    for key, entry in contracts.items():
        name = key.split('/')[-1]
        source = (BASE / (key + ".java")).read_text(encoding="utf-8")
        test = (ROOT / "tests" / entry["test"]).read_text(encoding="utf-8")
        if (len(source.splitlines()) > entry["maxLines"] or name not in test or
                f"public final class {name}" not in source or
                not re.search(r'\b' + re.escape(entry["api"]) + r'\b', source)):
            raise SystemExit("Review API, test or core size for " + key)
        peers = {p.stem for p in (BASE / key).parent.iterdir() if p.suffix in (".java",".kt")}
        actual = imports(source,key,peers)
        if actual != set(entry["uses"]) or not actual.issubset(contracts):
            raise SystemExit("Review Android imports for " + key + ": " + str(sorted(actual)))
        graph[key] = actual
    try:
        tuple(TopologicalSorter(graph).static_order())
    except CycleError as exc:
        raise SystemExit("Android core cycle " + str(exc)) from exc
    # Keep diagnostic class-name strings legal. Real platform dependencies fail.
    if imports('String tag = "android.app.Activity"; // import foo.bar;'):
        raise SystemExit("Class-name string treated as import")
    for example in ('import kotlin.Unit;', 'android.app.Activity host;', 'import androidx.core.Foo;'):
        try:
            imports(example)
        except ValueError:
            continue
        raise SystemExit("Undetected platform dependency")
    sample = "package com.rehab2.a; class A { B b; com.rehab2.c.C.Type c; }"
    if imports(sample,"a/A",{"B"}) != {"a/B","c/C"}:
        raise SystemExit("Hidden dependencies missed")
    if affected({"a":set(),"b":{"a"},"c":{"b"},"d":set()},{"a"}) != {"a","b","c"}:
        raise SystemExit("Incomplete impact traversal")
    for root in ("content/ContentPackageStage","aac/IconPathBoundary","data/ProtectedEnvelope","data/RecoverableFileStore"):
        print("Test impact",root,sorted({contracts[x]["test"] for x in affected(graph,{root})}))
    print("Android core source contracts:", len(graph))


if __name__ == "__main__":
    verify()
