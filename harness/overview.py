"""Check the latest developer login without importing production data."""
from pathlib import Path

from jsonschema import Draft202012Validator

from examples.contracts import KEYS, validate
from examples.overview import matches, read_overview
from .monitor import probe, read_json, timestamp, validate_pair, verify_login_files


def check_overview(root, info):
    work = root / "logs" / info["run"]
    states = [line[6:] for line in probe(work, info) if line.startswith("STATE ")]
    exports = root / "home/.runelite/character-exporter"
    current = max(exports.glob("*/character.json"), key=lambda p: p.stat().st_mtime_ns, default=None)
    if not current or current.stat().st_mtime < info["started"] or "LOGGED_IN" not in states:
        print("[WAIT] Log in and enable character export.")
        return 2
    folder = current.parent
    character = read_json(current)
    if not (folder / "account_overview.json").exists():
        print("[WAIT] Enable Account overview and use Sync Available.")
        return 2
    index = read_overview(folder)
    schema = read_json(Path("docs/account-overview.schema.json"))
    validator = Draft202012Validator(schema, format_checker=Draft202012Validator.FORMAT_CHECKER)
    error = next(validator.iter_errors(index), None)
    if error:
        raise ValueError("Overview schema mismatch at " + "/".join(map(str, error.path)))
    if (index["login_id"] != character.get("login_id") or index["plugin_version"] != info["version"]
            or timestamp(index["published_at"]) < info["started"]
            or timestamp(character["exported_at"]) < info["started"]):
        print("[WAIT] No overview matching this login and build.")
        return 2
    if states[-1] == "LOGIN_SCREEN" and not index["login_ended"]:
        print("[WAIT] No final logout overview yet.")
        return 2
    if states[-1] == "LOGGED_IN" and index["login_ended"]:
        print("[WAIT] Saved overview belongs to an ended login.")
        return 2
    verify_login_files(folder, character, info)
    print("[PASS] Matching login and overview schema, ended =", index["login_ended"])
    waiting = False
    for key, row in index["datasets"].items():
        state = row["status"]
        if state == "failed":
            raise ValueError(f"{key} publication failed")
        if row.get("pending") or row.get("changes_after_tick"):
            print(f"[WAIT] {key} has outstanding changes")
            waiting = True
            continue
        if state in {"unknown", "disabled"}:
            print(f"[INFO] {key} {state}")
            waiting |= key in {"character", "quests", "inventory", "equipment", "holdings"}
            continue
        if key == "holdings":
            data = validate_pair(folder, info)
        else:
            base = folder
            if key == "slayer_task":
                base = exports.parent / "plugin-data/character-export" / folder.name
            if key not in schema["properties"]["datasets"]["required"] and key not in schema["properties"]["datasets"].get("properties", {}):
                continue
            data = read_json(base / (key + ".json"))
        if not data or not matches(index, key, data):
            print(f"[WAIT] {key} changed during verification or has a different revision")
            waiting = True
            continue
        if key in KEYS:
            validate(key, data)
        if "last_changed" in row and timestamp(row["last_changed"]) > timestamp(row["last_observed"]):
            raise ValueError(f"Invalid observation order for {key}")
        if "item_count" in row and row["item_count"] != data["item_count"]:
            raise ValueError(f"Row count mismatch for {key}")
        print(f"[PASS] {key} {state}")
    return 2 if waiting else 0
