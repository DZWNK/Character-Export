"""Report only aggregate health. Never print paths, identifiers or document values."""
import json
from collections import Counter
from pathlib import Path
import sys

from jsonschema import Draft202012Validator

try:
    from .contracts import DOCS, KEYS, validate
    from .overview import matches, read_overview
except ImportError:
    from contracts import DOCS, KEYS, validate
    from overview import matches, read_overview


def read(path):
    return json.loads(path.read_text(encoding="utf-8"))


def report(folder, task_folder=None):
    """Only known filenames can be opened. Never follow names supplied by an index."""
    index = read_overview(folder)
    schema = read(DOCS / "account-overview.schema.json")
    if not Draft202012Validator(schema, format_checker=Draft202012Validator.FORMAT_CHECKER).is_valid(index):
        raise ValueError("Invalid overview")
    counts = Counter()
    for key in sorted(KEYS | {"holdings"}):
        row = index["datasets"].get(key)
        if row is None:
            counts["unsupported"] += 1
        elif not row["enabled"]:
            counts["disabled"] += 1
        elif row.get("pending") or row.get("changes_after_tick"):
            counts["pending"] += 1
        elif row["status"] in {"failed", "unknown"}:
            counts[row["status"]] += 1
        elif key == "slayer_task" and task_folder is None:
            counts["separate_folder"] += 1
        else:
            base = task_folder if key == "slayer_task" else folder
            try:
                doc = read(base / (key + ".json"))
                if not matches(index, key, doc):
                    counts["mismatch"] += 1
                    continue
                if key == "holdings":
                    manifest = read(folder / "manifest.json")
                    rule = Draft202012Validator(read(DOCS / "holdings.schema.json"),
                                                format_checker=Draft202012Validator.FORMAT_CHECKER)
                    if not rule.is_valid(doc) or not rule.is_valid(manifest):
                        raise ValueError("Invalid holdings schema")
                    if not matches(index, key, manifest) or "file" not in manifest or "file" in doc:
                        counts["mismatch"] += 1
                        continue
                else:
                    validate(key, doc)
                counts[row["status"]] += 1
            except FileNotFoundError:
                counts["missing"] += 1
            except (ValueError, OSError, TypeError, KeyError, AttributeError):
                counts["invalid"] += 1
    return {"login_ended": index["login_ended"], "counts": dict(counts)}


def main(folder, task_folder=None):
    try:
        result = report(Path(folder), Path(task_folder) if task_folder else None)
    except (ValueError, OSError, TypeError, KeyError, AttributeError):
        print("Overview missing, unreadable or unsupported.")
        return 1
    print(json.dumps(result, sort_keys=True))
    return int(any(result["counts"].get(key) for key in ("failed", "mismatch", "missing", "invalid")))


if __name__ == "__main__":
    if len(sys.argv) not in (2, 3):
        sys.exit("Supply an account directory and optionally its separate Slayer task directory.")
    sys.exit(main(*sys.argv[1:]))
