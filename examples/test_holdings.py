import json
from pathlib import Path
from tempfile import TemporaryDirectory
import unittest
from unittest.mock import patch

from check_item import check_item
from holdings import CONTAINERS, read_capture, totals


class ReaderTest(unittest.TestCase):
    def test_sdk(self):
        from character_export import accounts, Character, difference
        fixtures = Path(__file__).parent / "fixtures"
        self.assertEqual(accounts(fixtures), ["Juniper", "Pebble"])
        self.assertEqual(Character("Juniper", fixtures).snapshot()[1][42], 7)
        self.assertEqual(difference({1: 2, 2: 1}, {2: 4}), {1: -2, 2: 3})
        with TemporaryDirectory() as root:
            folder = Path(root) / "Example"
            folder.mkdir()
            bank = folder / "bank.json"
            bank.write_text(json.dumps(dict(kind="bank", exported_at="2026-01-01T00:00:00Z",
                items=[dict(name="Sample", quantity=1)])))
            account = Character("Example", root)
            with self.assertRaises(ValueError):
                account.bank_count("Sample")
            watcher = account.watch(0.1)
            self.assertEqual(next(watcher), {"bank"})
            bank.unlink()
            with patch("time.sleep", side_effect=[None, AssertionError("Missed deletion")]):
                self.assertEqual(next(watcher), {"bank"})

    def test_packing_list_distinguishes_zero_from_cached(self):
        fixtures = Path(__file__).parent / "fixtures"
        self.assertEqual(check_item(fixtures / "Juniper", 42, 10),
                         "Snapshot 2026-01-01T12:00:00Z\n"
                         "Item 42 | bank 0 | inventory 7 | equipment 0\n"
                         "Owned 7 | Target 10 | Missing 3")
        self.assertIn("Owned 0", check_item(fixtures / "Juniper", 99, 10))
        self.assertIn("Missing 0", check_item(fixtures / "Juniper", 42, 2))
        with self.assertRaisesRegex(ValueError, "bank is cached"):
            check_item(fixtures / "Pebble", 42, 10)

    def test_change_during_read(self):
        with TemporaryDirectory() as tmp:
            path = Path(tmp)
            header = dict(schema_version=1, login_id="A", capture_id="new", plugin_version="1.0.0",
                          captured_at="2026-01-01T00:00:00Z",
                          datasets={k: dict(status="observed", last_observed="2026-01-01T00:00:00Z")
                                    for k in CONTAINERS})
            manifest = dict(header, file="holdings.json")
            (path / "holdings.json").write_text(json.dumps(header))
            index = path / "manifest.json"
            index.write_text(json.dumps(dict(manifest, capture_id="old")))
            with patch("holdings.time.sleep", lambda _: index.write_text(json.dumps(manifest))):
                self.assertEqual(read_capture(path), header)
            index.write_text(json.dumps(dict(manifest, login_id="B")))
            with self.assertRaises(RuntimeError):
                read_capture(path, attempts=1)

    def test_rejects_inconsistent_ownership_and_repeated_slots(self):
        sets = {key: dict(status="observed", items=[]) for key in CONTAINERS}
        item = dict(slot=2, id=42, quantity=1, owned_quantity=1)
        for bad_rows in ([item, item], [dict(item, placeholder=True)], [dict(item, owned_quantity=-1)]):
            sets["bank"]["items"] = bad_rows
            with self.assertRaises(ValueError):
                totals(dict(datasets=sets))

    def test_totals_require_observed_data(self):
        sets = {key: dict(status="observed", items=[]) for key in CONTAINERS}
        sets["bank"]["items"].append(dict(slot=0, id=42, quantity=1, owned_quantity=0, placeholder=True))
        sets["equipment"]["items"].append(dict(slot=0, id=42, quantity=1, owned_quantity=1))
        self.assertEqual(totals(dict(datasets=sets)), {42: 1})
        for state in ("unknown", "disabled", "cached"):
            sets["bank"]["status"] = state
            with self.assertRaises(ValueError):
                totals(dict(datasets=sets))


if __name__ == "__main__":
    unittest.main()
