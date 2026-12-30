"""Check the latest developer login without importing production data."""
from pathlib import Path

from jsonschema import Draft202012Validator

from examples.contracts import KEYS, validate
from examples.overview import matches, read_overview
from .monitor import probe, read_json, timestamp, validate_pair, verify_login_files


def review_extras(folder, index, keys, defaults=False):
    """Check opt-in boundaries and revision links without assuming membership."""
    waiting = False
    for key in sorted(keys):
        row = index["datasets"].get(key)
        if not row or row["enabled"] == defaults:
            print(f"[WAIT] {key} setting does not match this test phase")
            waiting = True
            continue
        if row.get("pending") or row.get("changes_after_tick"):
            print(f"[WAIT] {key} update pending")
            waiting = True
            continue
        if defaults:
            if row["status"] != "disabled" or row.get("file_exported_at"):
                raise ValueError(f"{key} disabled but still published")
            continue
        if row["status"] == "failed":
            raise ValueError(f"{key} publication failed")
        path = folder / (key + ".json")
        if not path.is_file() or not row.get("file_exported_at"):
            print(f"[WAIT] {key} needs a normal world and a completed tick")
            waiting = True
            continue
        doc = read_json(path)
        if (doc.get("login_id") != index["login_id"] or doc.get("exported_at") != row["file_exported_at"]
                or doc.get("plugin_version") != index["plugin_version"]):
            print(f"[WAIT] {key} revision changed")
            waiting = True
            continue
        validate(key, doc)
        unavailable = doc.get("available") is False
        if unavailable != (row["status"] == "unknown"):
            raise ValueError(f"{key} availability disagrees with the overview")
        if key == "storage_signals" and not {"small", "medium", "large", "giant", "colossal"}.issubset(
                doc.get("essence_pouches", {})):
            raise ValueError("Missing essence pouch readings")
        if key == "unlocks":
            if not {"edgeville", "wilderness"}.issubset(doc.get("respawn", {})):
                raise ValueError("Missing respawn readings")
            raw = doc["auto_weed_raw"]
            if raw in (0, 1, 2) and (doc.get("auto_weed_purchased") != (raw > 0)
                                      or doc.get("auto_weed_enabled") != (raw == 2)):
                raise ValueError("Inconsistent Auto-weed state")
        if key == "exchange" and bool(doc["slots"]) != doc["available"]:
            raise ValueError("Inconsistent offer coverage")
        if key == "kingdom" and not unavailable:
            if doc["approval_percent"] != doc["signals"]["approval"] * 100 // 127:
                raise ValueError("Inconsistent kingdom approval")
        if key == "farming":
            for group in ("birdhouses", "seaweed"):
                for reading in doc[group].values():
                    estimate = reading.get("estimated_ready_at")
                    if estimate and (reading["state"] not in {"growing", "seeded"}
                                     or timestamp(estimate) <= timestamp(reading["first_seen_at"])):
                        raise ValueError("Inconsistent farming estimate")
        print("[PASS]", key, "unavailable as reported" if unavailable else row["status"])
    if not waiting:
        print("[PASS] Optional settings off" if defaults else "[PASS] All optional file revisions matched")
    return 2 if waiting else 0


def check_overview(root, info, phase=None):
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
        print("[WAIT] Enable Account overview and use Export All Data.")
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
    if phase:
        validate("character", character)
        if not matches(index, "character", character):
            print("[WAIT] Character revision changed")
            return 2
        return review_extras(folder, index, schema["properties"]["datasets"]["properties"], phase == "defaults")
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
