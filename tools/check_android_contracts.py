"""MOD01: lightweight source boundary check. No Android SDK, devices or build."""
import json
from pathlib import Path
import re
from graphlib import TopologicalSorter, CycleError

ROOT = Path(__file__).resolve().parents[1]
BASE = ROOT / "app/src/main/java/com/rehab2"


def imports(source):
    # This guard covers the explicit Java imports in the registered pure cores.
    code = re.sub(r'/\*.*?\*/|//[^\n]*|"(?:\\.|[^"\\])*"', ' ', source, flags=re.S)
    symbols = re.findall(r'\bimport\s+(?:static\s+)?([\w.*]+)\s*;', code)
    if any(not name.startswith(('java.', 'javax.', 'com.rehab2.')) for name in symbols):
        raise ValueError("Adapter or SDK import in a pure core")
    if re.search(r'\b(?:android|androidx)\.', code):
        raise ValueError("Android dependency in a pure core")
    return {name[len('com.rehab2.'):].replace('.', '/') for name in symbols
            if name.startswith('com.rehab2.')}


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
        actual = imports(source)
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
    print("Android core source contracts:", len(graph))


if __name__ == "__main__":
    verify()
