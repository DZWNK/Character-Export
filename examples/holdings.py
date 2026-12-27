"""Read a local Character Export snapshot with Python 3.9+ and no dependencies."""
import json
from collections import Counter
from pathlib import Path
import sys
import time

CONTAINERS = ("bank", "inventory", "equipment")


def read_capture(directory, attempts=5):
    directory = Path(directory)
    for attempt in range(attempts):
        if attempt:
            time.sleep(0.05)
        try:
            manifest = json.loads((directory / "manifest.json").read_text(encoding="utf-8"))
            data = json.loads((directory / "holdings.json").read_text(encoding="utf-8"))
        except (FileNotFoundError, PermissionError, json.JSONDecodeError):
            continue
        if not isinstance(manifest, dict) or not isinstance(data, dict):
            raise ValueError("Invalid holdings documents")
        if manifest.get("file") != "holdings.json" or "file" in data:
            raise ValueError("Wrong document type")
        if any(type(doc["schema_version"]) is not int or doc["schema_version"] != 1
               for doc in (manifest, data)):
            raise ValueError("Unsupported holdings schema")
        if all(isinstance(data.get(key), str) and data[key] and manifest.get(key) == data[key]
               for key in ("login_id", "capture_id")):
            for key in ("captured_at", "plugin_version"):
                if not isinstance(data.get(key), str) or not data[key] or manifest.get(key) != data[key]:
                    raise ValueError("Inconsistent snapshot header")
            for name in CONTAINERS:
                entry, section = manifest["datasets"][name], data["datasets"][name]
                if "items" in entry or entry["status"] != section["status"]:
                    raise ValueError("Inconsistent source status")
                if section["status"] == "observed" and (entry.get("last_observed") != data["captured_at"]
                        or section.get("last_observed") != data["captured_at"]):
                    raise ValueError("Inconsistent observation time")
            return data
    raise RuntimeError("No matching snapshot. Check the folder, enable Local holdings API and Export All Data.")


def section_counts(name, section):
    counts = Counter()
    if not isinstance(section["items"], list):
        raise ValueError(f"Invalid item list for {name}")
    slots = set()
    for item in section["items"]:
        slot, item_id = item["slot"], item["id"]
        quantity, owned = item["quantity"], item["owned_quantity"]
        placeholder = item.get("placeholder", False)
        if (any(type(n) is not int for n in (slot, item_id, quantity, owned))
                or item_id < 1 or slot < 0 or slot in slots or quantity < 1
                or type(placeholder) is not bool
                or owned != (0 if placeholder else quantity)):
            raise ValueError(f"Invalid or duplicate slot in {name}")
        slots.add(slot)
        if owned:
            counts[item_id] += owned
    return counts


def totals(data):
    counts = Counter()
    for name in CONTAINERS:
        section = data["datasets"][name]
        if section["status"] != "observed":
            hint = section.get("refresh_hint", "Check export settings and Export All Data.")
            raise ValueError(f"{name} is {section['status']}. {hint}")
        counts.update(section_counts(name, section))
    return counts


if __name__ == "__main__":
    if len(sys.argv) == 3 and sys.argv[1] == "--counts":
        try:
            counts = totals(read_capture(sys.argv[2], attempts=1))
            print(len(counts), sum(counts.values()))
        except (OSError, ValueError, RuntimeError, KeyError, TypeError, AttributeError):
            sys.exit("Missing, stale or invalid holdings pair")
        sys.exit(0)
    if len(sys.argv) != 2:
        sys.exit('Usage: python3 holdings.py "path/to/character-folder"')
    try:
        capture = read_capture(sys.argv[1])
        print("Captured", capture["captured_at"])
        print("Distinct owned IDs across the three containers:", len(totals(capture)))
    except (OSError, ValueError, RuntimeError, KeyError, TypeError, AttributeError) as error:
        sys.exit(str(error))
