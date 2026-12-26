import json
from pathlib import Path
from tempfile import TemporaryDirectory
import unittest
from unittest.mock import patch

from holdings import CONTAINERS, read_capture, totals


class ReaderTest(unittest.TestCase):
    def test_change_during_read(self):
        with TemporaryDirectory() as tmp:
            path = Path(tmp)
            header = dict(schema_version=1, login_id="A", capture_id="new",
                          datasets={k: dict(status="observed") for k in CONTAINERS})
            (path / "holdings.json").write_text(json.dumps(header))
            index = path / "manifest.json"
            index.write_text(json.dumps(dict(header, capture_id="old")))
            with patch("holdings.time.sleep", lambda _: index.write_text(json.dumps(header))):
                self.assertEqual(read_capture(path), header)
            index.write_text(json.dumps(dict(header, login_id="B")))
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
