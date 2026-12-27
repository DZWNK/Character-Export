"""Exercise the same fictional snapshots and failure modes in every reader."""
from pathlib import Path
import copy
import json
import subprocess
import sys
from tempfile import TemporaryDirectory

ROOT = Path(__file__).resolve().parents[1]
FIXTURES = ROOT / "examples/fixtures"
OUTPUT = ROOT / "build/readers"


def commands(portable):
    readers = {
        "Python": [sys.executable, "-B", "examples/holdings.py", "--counts"],
        "JavaScript": ["node", "examples/holdings.js"],
    }
    if not portable:
        OUTPUT.mkdir(parents=True, exist_ok=True)
        subprocess.run(["g++", "-std=c++17", "-Wall", "-Wextra", "-pedantic",
                        "examples/holdings.cpp", "-o", OUTPUT / "read-cpp"], cwd=ROOT, check=True)
        subprocess.run(["cargo", "build", "--offline", "--manifest-path", "examples/rust/Cargo.toml",
                        "--target-dir", OUTPUT], cwd=ROOT, check=True)
        subprocess.run(["g++", "-std=c++17", "examples/test_watch.cpp", "-o", OUTPUT / "watch-cpp"],
                       cwd=ROOT, check=True)
        subprocess.run([OUTPUT / "watch-cpp"], cwd=ROOT, check=True)
        subprocess.run(["cargo", "test", "--offline", "--lib", "--manifest-path", "examples/rust/Cargo.toml",
                        "--target-dir", OUTPUT], cwd=ROOT, check=True)
        readers["C++"] = [OUTPUT / "read-cpp"]
        readers["Rust"] = [OUTPUT / "debug/read-holdings"]
    return readers


def cases():
    source = FIXTURES / "Juniper"
    pair = [json.loads((source / name).read_text(encoding="utf-8"))
            for name in ("manifest.json", "holdings.json")]
    yield "placeholder", pair, "1 7"
    future = copy.deepcopy(pair)
    for document in future:
        document["plugin_version"] = "1.0.0"
        document["future_optional_field"] = 1
        document["datasets"]["inventory"]["future_optional_field"] = True
    yield "additive fields", future, "1 7"
    manifest, data = copy.deepcopy(pair)
    data["datasets"]["inventory"]["items"] = []
    yield "zero", (manifest, data), "0 0"
    manifest, data = copy.deepcopy(pair)
    inventory = data["datasets"]["inventory"]["items"]
    inventory.append(dict(inventory[0], slot=1, quantity=2147483647, owned_quantity=2147483647))
    yield "wide sum", (manifest, data), "1 2147483654"
    for label, path, value in (
        ("wrong file", (0, "file"), "bank.json"),
        ("different plugin builds", (0, "plugin_version"), "other"),
        ("mismatched time", (1, "captured_at"), "2026-01-02T00:00:00Z"),
        ("stale observation", (1, "datasets", "bank", "last_observed"), "2025-01-01T00:00:00Z"),
        ("stale index time", (0, "datasets", "equipment", "last_observed"), "2025-01-01T00:00:00Z"),
        ("wrong login", (0, "login_id"), "other"),
        ("wrong capture", (1, "capture_id"), "other"),
        ("new manifest", (0, "schema_version"), 2),
        ("new data", (1, "schema_version"), 2),
        ("bad version", (1, "schema_version"), True),
        ("stale manifest", (0, "datasets", "bank", "status"), "cached"),
        ("disabled", (1, "datasets", "equipment", "status"), "disabled"),
        ("unknown", (1, "datasets", "inventory", "status"), "unknown"),
        ("missing items", (1, "datasets", "bank", "items"), None),
        ("false ownership", (1, "datasets", "bank", "items", 0, "owned_quantity"), 1),
        ("bad flag", (1, "datasets", "bank", "items", 0, "placeholder"), 1),
        ("negative", (1, "datasets", "inventory", "items", 0, "quantity"), -1),
        ("duplicate", (1, "datasets", "bank", "items"), pair[1]["datasets"]["bank"]["items"] * 2),
        ("missing manifest", (0,), None),
        ("missing holdings", (1,), None),
        ("truncated", (0,), "{"),
    ):
        changed = copy.deepcopy(pair)
        obj = changed
        for key in path[:-1]:
            obj = obj[key]
        obj[path[-1]] = value
        yield label, changed, None


def check(readers, label, path, expected):
    for name, command in readers.items():
        run = subprocess.run([*command, path], capture_output=True, text=True, cwd=ROOT, timeout=15)
        if expected is None:
            ok = run.returncode == 1 and not run.stdout and "Missing, stale or invalid" in run.stderr
        else:
            ok = run.returncode == 0 and run.stdout.strip() == expected
        if not ok:
            raise SystemExit(f"{name} failed {label} with exit {run.returncode}")


def main():
    subprocess.run(["node", "examples/test_watch.js"], cwd=ROOT, check=True)
    readers = commands("--portable" in sys.argv)
    check(readers, "cached bank", FIXTURES / "Pebble", None)
    count = 1
    for label, pair, expected in cases():
        with TemporaryDirectory() as tmp:
            for name, doc in zip(("manifest.json", "holdings.json"), pair):
                if doc is not None:
                    (Path(tmp) / name).write_text(doc if isinstance(doc, str) else json.dumps(doc), encoding="utf-8")
            check(readers, label, tmp, expected)
            count += 1
    print(f"Passed {count} cases each in " + ", ".join(readers))


if __name__ == "__main__":
    main()
