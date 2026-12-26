"""Read the local overview without guessing current values from older files."""
import json
from pathlib import Path
import sys


def read_overview(folder):
    index = json.loads((Path(folder) / "account_overview.json").read_text(encoding="utf-8"))
    if index["schema_version"] != 1:
        raise ValueError("Unsupported account overview version")
    return index


def matches(index, key, document):
    row = index["datasets"][key]
    if row.get("pending") or not row["enabled"] or row["status"] not in {"observed", "cached", "partial"}:
        return False
    if key == "holdings":
        return (not row.get("changes_after_tick") and bool(row.get("capture_id"))
                and row["capture_id"] == document.get("capture_id")
                and row["holdings_login_id"] == document.get("login_id"))
    return (document.get("login_id") == index["login_id"]
            and document.get("exported_at") == row.get("file_exported_at")
            and bool(row.get("file_exported_at")))


if __name__ == "__main__":
    if len(sys.argv) != 2:
        sys.exit("Usage: python3 examples/overview.py ACCOUNT_DIRECTORY")
    overview = read_overview(sys.argv[1])
    print("Published", overview["published_at"], "login ended", overview["login_ended"])
    for key, row in overview["datasets"].items():
        print(key, row["status"], row.get("last_observed", "-"), row["refresh_hint"])
