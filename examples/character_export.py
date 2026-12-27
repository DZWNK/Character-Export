"""Local account SDK. Personal totals require a complete, matching item pair."""
import json
import time
from pathlib import Path
from collections import Counter

if __package__:
    from .holdings import read_capture, totals
else:
    from holdings import read_capture, totals

ROOT = Path.home() / ".runelite" / "character-exporter"
FILES = ("character", "quests", "bank", "inventory", "equipment", "diaries",
         "combat_achievements", "collection_log", "seed_vault", "manifest", "holdings")


def accounts(root=ROOT):
    return sorted(p.name for p in Path(root).iterdir() if p.is_dir() and not p.is_symlink()
                  and any((p / (key + ".json")).is_file() for key in FILES))


class Character:
    def __init__(self, account, root=ROOT):
        if account not in accounts(root):
            raise ValueError("Choose a listed account")
        self.folder = Path(root) / account

    def read(self, key):
        if key not in FILES:
            raise ValueError("Unknown dataset")
        path = self.folder / (key + ".json")
        if path.is_symlink() or not path.is_file() or path.stat().st_size > 8_388_608:
            raise ValueError("Missing or unsupported file")
        data = json.loads(path.read_text(encoding="utf-8"))
        if not isinstance(data, dict) or not data.get("captured_at" if key in ("manifest", "holdings") else "exported_at"):
            raise ValueError("Missing observation time")
        return data

    def bank_count(self, item):
        bank = self.read("bank")
        if bank.get("kind") != "bank" or not isinstance(bank.get("items"), list):
            raise ValueError("Expected a bank export")
        rows = [r for r in bank["items"] if r.get("id") == item or
                (isinstance(item, str) and r["name"].casefold() == item.casefold())]
        if any("owned_quantity" not in r and "placeholder" not in r and r["quantity"] == 1 for r in rows):
            raise ValueError("Legacy singleton may be a placeholder")
        return bank["exported_at"], sum(r.get("owned_quantity", r["quantity"])
                                       for r in rows if not r.get("placeholder"))

    def level(self, skill):
        data = self.read("character")
        return data["exported_at"], data["stats"][skill]["real_level"]

    def completed(self):
        data = self.read("quests")
        return data["exported_at"], [r["name"] for r in data["quests"] if r["state"] == "FINISHED"]

    def snapshot(self):
        data = read_capture(self.folder)
        return data["captured_at"], totals(data)

    def watch(self, seconds=1):
        """Yield changed filenames, including removals, until the caller stops iterating."""
        if seconds < 0.1:
            raise ValueError("Minimum poll interval is 0.1 seconds")
        prior = {}
        while True:
            current = {}
            for key in FILES:
                try:
                    f = (self.folder / (key + ".json")).stat()
                    current[key] = (f.st_ino, f.st_mtime_ns, f.st_size)
                except FileNotFoundError:
                    pass
            changes = {k for k in FILES if prior.get(k) != current.get(k)}
            prior = current
            if changes:
                yield changes
            time.sleep(seconds)


def difference(previous, current):
    """Signed net changes in two complete captures from the same account."""
    old, new = Counter(previous), Counter(current)
    return {i: new[i] - old[i] for i in old.keys() | new.keys() if new[i] != old[i]}
