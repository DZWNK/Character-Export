"""Print sizes only. Uses fictional benchmark files unless a folder is given."""
from pathlib import Path
import json
import sys


def report(root):
    files = [p for p in root.glob("*.json") if p.is_file() and not p.is_symlink()]
    if not files:
        raise ValueError("No snapshots. Run previewBenchmark first.")
    sizes = {p.name: p.stat().st_size for p in files}
    return {"files": len(sizes), "bytes": sum(sizes.values()), "bank": sizes.get("bank.json"),
            "combined_items": sizes.get("holdings.json"), "planner": sizes.get("planner_snapshot.json"),
            "history": sizes.get("planner_history.json"), "overview": sizes.get("account_overview.json")}


def benchmark():
    base = Path("build/footprint")
    result = {mode: report(base / mode) for mode in ("automatic", "legacy", "holdings", "combined")}
    doc = json.loads((base / "automatic/bank.json").read_text(encoding="utf-8"))
    assert len(doc["items"]) + len(doc["placeholders"]) == 1000
    result["bank_indented_bytes"] = len(json.dumps(doc, indent=2, ensure_ascii=False).encode()) + 1
    return result


if __name__ == "__main__":
    print(json.dumps(report(Path(sys.argv[1])) if len(sys.argv) > 1 else benchmark(), indent=2))
