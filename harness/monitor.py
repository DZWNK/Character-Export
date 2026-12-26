"""Read only the isolated development client. Never write account files or perform game input."""
from collections import Counter
from datetime import datetime
import json
from pathlib import Path
import time

from jsonschema import Draft202012Validator
from examples.holdings import CONTAINERS, read_capture, section_counts

SCHEMA = Draft202012Validator(json.loads(Path("docs/holdings.schema.json").read_text()),
                              format_checker=Draft202012Validator.FORMAT_CHECKER)
STEPS = {
    "character": "Log in and click Export All Data",
    "holdings": "Enable Local holdings API and all three containers, then click Export All Data",
    "bank": "Open bank, wait for loading, then click Export All Data",
    "closed": "Close bank and click Export All Data",
    "swap": "Equip or remove one unstacked item with the bank closed, then click Export All Data",
    "reopen": "Reopen bank, wait for loading and click Export All Data",
    "hop": "Hop worlds and click Export All Data after loading",
    "logout": "Log out after the last inventory and equipment exports",
}


def timestamp(value):
    instant = datetime.fromisoformat(value.replace("Z", "+00:00"))
    if instant.tzinfo is None:
        raise ValueError("Missing timestamp offset")
    return instant.timestamp()


def read_json(path):
    return json.loads(path.read_text(encoding="utf-8-sig"))


def validate_pair(folder, info):
    index = read_json(folder / "manifest.json")
    if index.get("login_id") in info["prior"] or timestamp(index["captured_at"]) < info["started"]:
        return None
    data = read_capture(folder)
    if index.get("capture_id") != data["capture_id"]:
        raise RuntimeError("Capture changed during import")
    if data["login_id"] in info["prior"] or timestamp(data["captured_at"]) < info["started"]:
        return None
    if data["plugin_version"] != info["version"]:
        raise ValueError("Wrong plugin version")
    for document in (index, data):
        error = next(SCHEMA.iter_errors(document), None)
        if error:
            raise ValueError("Invalid schema at " + "/".join(map(str, error.path)))
    if index.get("file") != "holdings.json" or "file" in data:
        raise ValueError("Wrong document type")
    for key in ("schema_version", "login_id", "plugin_version", "captured_at"):
        if data[key] != index[key]:
            raise ValueError("Manifest header mismatch")
    for key in CONTAINERS:
        section = data["datasets"][key]
        if index["datasets"][key] != {k: v for k, v in section.items() if k != "items"}:
            raise ValueError("Manifest status mismatch")
        if section["status"] in ("observed", "cached"):
            if not (info["started"] <= timestamp(section["last_changed"])
                    <= timestamp(section["last_observed"]) <= timestamp(data["captured_at"])):
                raise ValueError("Invalid observation order")
            if section["status"] == "observed" and section["last_observed"] != data["captured_at"]:
                raise ValueError("Observation time mismatch")
            section_counts(key, section)
    return data


def verify_login_files(folder, character, info):
    """Cross-check other enabled exports without requiring optional datasets."""
    checked = []
    for key in ("quests", "diaries", "combat_achievements", "rune_pouch", "inventory", "equipment", "bank"):
        path = folder / (key + ".json")
        if not path.exists() or path.stat().st_mtime < info["started"]:
            continue
        data = read_json(path)
        if data["session_id"] != character["session_id"] or timestamp(data["exported_at"]) < info["started"]:
            continue
        if data["plugin_version"] != info["version"]:
            raise ValueError("Unexpected version for " + key)
        summary = data.get("summary", {})
        if key == "quests":
            counts = Counter(q["state"].lower() for q in data["quests"])
            valid = bool(counts) and counts == Counter(summary)
        elif key == "diaries":
            tiers = [t for area in data["diaries"].values() for t in area.values()]
            valid = (len(tiers) == summary["tiers_possible"] > 0
                     and sum(t["complete"] for t in tiers) == summary["tiers_complete"])
        elif key == "combat_achievements":
            tiers = list(data["tiers"].values())
            valid = (sum(t["tasks_completed"] for t in tiers) == summary["total_tasks_completed"]
                     and sum(t["complete"] for t in tiers) == summary["total_tiers_completed"])
            if summary["named_data_available"]:
                valid &= all(len(t["tasks"]) == t["tasks_total"] and
                             sum(task["complete"] for task in t["tasks"]) == t.get("named_tasks_completed", t["tasks_completed"])
                             for t in tiers)
            if "catalogue" in data:
                catalogue = data["catalogue"]
                loaded = sum(t["tasks_total"] for t in tiers)
                aligned = all(t["named_tasks_completed"] == t["tasks_completed"] for t in tiers)
                valid &= (loaded == catalogue["loaded"] and aligned == catalogue["counts_match"]
                          and catalogue["consistent"] == (aligned and loaded == catalogue["expected"]))
        else:
            valid = data["kind"] == key and len(data["items"]) == data["item_count"]
            if key != "rune_pouch":
                section_counts(key, data)
        if not valid:
            raise ValueError("Summary does not match contents for " + key)
        checked.append(key)
    return checked


def quantities(section):
    result = Counter()
    for row in section["items"]:
        result[row["id"]] += row["owned_quantity"]
    return result


class Evidence:
    def __init__(self, passed=()):
        self.passed = set(passed)
        self.last = None

    def observe(self, data, hopped=False):
        if data is None:
            return
        old = self.last
        if old and old["capture_id"] == data["capture_id"]:
            return
        sets = data["datasets"]
        same = old and old["login_id"] == data["login_id"]
        if old and not same and hopped:
            self.passed.add("hop")
        if all(sets[k]["status"] == "observed" for k in ("inventory", "equipment")):
            self.passed.add("holdings")
        state = sets["bank"]["status"]
        if state == "observed" and all(sets[k]["status"] == "observed" for k in CONTAINERS):
            self.passed.add("bank")
            if same and old["datasets"]["bank"]["status"] == "cached":
                self.passed.add("reopen")
        if state == "cached" and same:
            prior = old["datasets"]
            bank = prior["bank"]
            if bank["status"] in ("cached", "observed") and bank["last_observed"] == sets["bank"]["last_observed"]:
                for field in ("items", "last_changed"):
                    if sets["bank"][field] != bank[field]:
                        raise ValueError("Cached bank changed without observation")
                self.passed.add("closed")
            if bank["status"] == "cached" and all(group[k]["status"] == "observed"
                    for group in (sets, prior) for k in ("inventory", "equipment")):
                before, after = quantities(prior["equipment"]), quantities(sets["equipment"])
                if before != after and before + quantities(prior["inventory"]) == after + quantities(sets["inventory"]):
                    self.passed.add("swap")
        self.last = data


def probe(work, info):
    path = work / "probe.log"
    if not path.exists():
        return []
    events = [line.partition(" ")[2] for line in path.read_text().splitlines()]
    if events and events[0] != f"START {info['run']} {info['version']}":
        raise ValueError("Unexpected developer startup signature")
    return events


def check_logs(work):
    warnings = 0
    for name in ("stdout.log", "stderr.log"):
        file = work / name
        if file.exists():
            with file.open("rb") as stream:
                stream.seek(max(0, file.stat().st_size - 65536))
                text = stream.read().decode("utf-8", "replace")
            warnings += text.count(" WARN ")
            if "Uncaught exception in event subscriber" in text:
                for trace in text.split("Uncaught exception in event subscriber")[1:]:
                    if "at com.dzwnk.exporter." in trace.split("net.runelite.client.eventbus.EventBus$Subscriber")[0]:
                        raise ValueError("Exporter event handler failed")
            for trace in text.split("Exception in invoke")[1:]:
                # RuneLite's Wiki DPS button can fail independently on bank open.
                lines = trace.splitlines()
                if (len(lines) >= 3 and lines[1].startswith("java.lang.NullPointerException:")
                        and '"btnChld" is null' in lines[1]
                        and lines[2].strip().startswith("at net.runelite.client.plugins.wiki.WikiDpsManager.addButton(")
                        and "at com.dzwnk.exporter." not in trace.split("net.runelite.client.callback.Hooks.tick")[0]):
                    warnings += 1
                else:
                    raise ValueError(f"{name} contains Exception in invoke")
            for token in ("PluginInstantiationException", "must be called on client thread",
                          "Exception in thread \"main\"", "Failed publishing local holdings",
                          "Failed writing export file", "Error: Could not find or load main class"):
                if token in text:
                    raise ValueError(f"{name} contains {token}")
    return warnings


def resume_steps(previous, work, active, data):
    """Only restore steps for the selected login. Recheck logout against disk."""
    if not previous:
        return set()
    if "login_id" in previous:
        if previous["login_id"] != data["login_id"]:
            return set()
    else:
        # Older reports lacked a login ID. Only accept a completed report
        # written after the final logout with both files from that login.
        if previous.get("result") != "PASS":
            return set()
        lines = (work / "probe.log").read_text().splitlines()
        states = [line.split(" STATE ", 1) for line in lines if " STATE " in line]
        if not states or states[-1][1] != "LOGIN_SCREEN":
            return set()
        starts = [timestamp(t) for t, state in states if state in ("LOGGING_IN", "HOPPING")]
        end = timestamp(states[-1][0])
        if not starts or (work / "report.json").stat().st_mtime < end:
            return set()
        if not all(starts[-1] <= timestamp(t) <= end for t in
                   (read_json(active)["exported_at"], data["captured_at"])):
            return set()
    return set(previous.get("passed", [])) - {"logout"}


def watch(root, info, once=False, verify=False, startup=False):
    from .dev import running, save
    work = root / "logs" / info["run"]
    exports = root / "home/.runelite/character-exporter"
    report = work / "report.json"
    previous = read_json(report) if report.exists() else {}
    if previous and (previous.get("run") != info["run"] or previous.get("sha256") != info["sha256"]):
        previous = {}
    tracker = Evidence()
    last_hop = 0
    active = None
    latest = None
    deadline = time.monotonic() + 90
    last_message = None
    last_check = 0
    tried = 0
    while True:
        try:
            events = probe(work, info)
            warnings = check_logs(work)
            if "INACTIVE" in events:
                raise ValueError("Character Export did not start")
            ready = ("ACTIVE" in events and "CLIENT_THREAD" in events and
                     any(event in events for event in ("STATE LOGIN_SCREEN", "STATE LOGGED_IN")))
            if time.monotonic() >= last_check:
                alive = running(info["pid"])
                last_check = time.monotonic() + 5
            if not alive and not ready:
                raise ValueError("Windows process exited before confirming plugin startup")
            states = [x[6:] for x in events if x.startswith("STATE ")]
            if ready:
                candidates = []
                for file in exports.glob("*/character.json"):
                    if file.stat().st_mtime < info["started"]:
                        continue
                    char = read_json(file)
                    if timestamp(char["exported_at"]) < info["started"]:
                        continue
                    if char["plugin_version"] != info["version"] or not char["stats"]:
                        raise ValueError("Unexpected character version or empty stats")
                    candidates.append(file)
                selected = max(candidates, key=lambda f: f.stat().st_mtime_ns, default=None)
                if selected != active:
                    if active is not None:
                        previous = {}
                    active = selected
                    tracker = Evidence()
                    latest = None
                if active:
                    tracker.passed.add("character")
                    folder = active.parent
                    if verify:
                        checked = verify_login_files(folder, read_json(active), info)
                        if checked:
                            print("[PASS] Current session file consistency | " + ", ".join(checked))
                    index = folder / "manifest.json"
                    if index.exists() and index.stat().st_mtime_ns != latest:
                        stamp = index.stat().st_mtime_ns
                        data = validate_pair(folder, info)
                        hops = states.count("HOPPING")
                        if data:
                            if previous:
                                tracker.passed.update(resume_steps(previous, work, active, data))
                                previous = {}
                            if not tracker.last or tracker.last["login_id"] != data["login_id"]:
                                tracker.observe(data, hops > last_hop)
                                last_hop = hops
                            else:
                                tracker.observe(data)
                        latest = stamp
                    tracker.passed.discard("logout")
                    if states and states[-1] == "LOGIN_SCREEN" and "LOGGED_IN" in states and tracker.last:
                        if final_files_match(folder, tracker.last, read_json(active), info):
                            tracker.passed.add("logout")
            tried = 0
        except (RuntimeError, OSError, ValueError, KeyError, TypeError, AttributeError) as error:
            tried += 1
            if tried < 3:
                time.sleep(0.35)
                continue
            save(report, dict(run=info["run"], sha256=info["sha256"], result="FAIL", error=str(error), passed=sorted(tracker.passed)))
            print(f"[FAIL] {error}. Inspect {work}")
            return 1

        missing = [k for k in STEPS if k not in tracker.passed]
        result = "PASS" if ready and not missing else "WAIT"
        login_id = tracker.last["login_id"] if tracker.last else None
        message = (result, ready, alive, warnings, tuple(missing), login_id, states[-1] if states else "starting")
        if message != last_message:
            print(f"[{'PASS' if ready else 'WAIT'}] Developer plugin and client thread | {message[-1]}", flush=True)
            if warnings:
                print(f"[INFO] {warnings} RuneLite warning(s) in recent logs. See {work}")
            if "ACCOUNT_PANEL_VISIBLE" in events and "character" in missing:
                print("[PASS] Jagex Accounts panel opened")
            if ready and states[-1] == "LOGIN_SCREEN" and "character" in missing:
                print("Right sidebar > Jagex Accounts (white X) > Add Jagex Account > select character > Play Now.")
                print("Existing User may show a launcher download prompt. Use the sidebar instead.", flush=True)
            if ready:
                for key, hint in STEPS.items():
                    if key not in missing:
                        print(f"[PASS] {key}", flush=True)
                    elif verify or key == missing[0]:
                        print(f"[WAIT] {hint}", flush=True)
            if not once:
                save(report, dict(run=info["run"], sha256=info["sha256"], result=result, active=alive,
                                  recent_warnings=warnings, login_id=login_id,
                                  ready=ready, passed=sorted(tracker.passed), pending=missing))
            last_message = message
        if startup and ready:
            print("Use ./dev watch before logging in. Enable Local holdings API in Character Export settings.")
            return 0
        if startup and time.monotonic() > deadline:
            print(f"[WAIT] Startup not confirmed within 90 seconds. Check {work}")
            return 2
        if once or not alive:
            if not alive:
                print("Development client exited. Showing recorded results.")
            return 0 if result == "PASS" else 2
        time.sleep(0.5)


def final_files_match(folder, capture, character, info):
    for kind in ("inventory", "equipment"):
        path = folder / (kind + ".json")
        if not path.exists():
            return False
        legacy = read_json(path)
        section = capture["datasets"][kind]
        if (legacy["plugin_version"] != info["version"] or legacy["session_id"] != character["session_id"]
                or timestamp(legacy["exported_at"]) < info["started"] or section["status"] != "observed"
                or legacy["items"] != section["items"]):
            return False
    return True
