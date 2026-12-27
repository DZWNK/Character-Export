from contextlib import redirect_stdout
import io
import json
from pathlib import Path
import shutil
import unittest
from tempfile import TemporaryDirectory

from harness.overview import review_extras
from harness.monitor import read_json, verify_login_files


class ReviewTest(unittest.TestCase):
    def setUp(self):
        tmp = TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.folder = Path(tmp.name) / "example"
        shutil.copytree("build/account-preview", self.folder)
        self.index = read_json(self.folder / "account_overview.json")
        self.keys = read_json(Path("docs/account-overview.schema.json"))["properties"]["datasets"]["properties"]

    def review(self, defaults=False):
        with redirect_stdout(io.StringIO()):
            return review_extras(self.folder, self.index, self.keys, defaults)

    def test_all_optional_files_and_stale_revision(self):
        self.assertEqual(9, len(self.keys))
        self.assertEqual(0, self.review())
        self.assertEqual(2, self.review(True))
        self.index["datasets"]["house"]["file_exported_at"] = "old"
        self.assertEqual(2, self.review())

    def test_review_requires_new_groups_even_though_older_files_remain_readable(self):
        for key, group in (("unlocks", "respawn"), ("storage_signals", "essence_pouches")):
            path = self.folder / (key + ".json")
            doc = read_json(path)
            original = doc.pop(group)
            path.write_text(json.dumps(doc), encoding="utf-8")
            with self.assertRaisesRegex(ValueError, "Missing"):
                self.review()
            doc[group] = original
            path.write_text(json.dumps(doc), encoding="utf-8")

    def test_unknown_is_acceptable_only_if_explicit(self):
        row = self.index["datasets"]["kingdom"]
        row["status"] = "unknown"
        with self.assertRaises(ValueError):
            self.review()
        path = self.folder / "kingdom.json"
        doc = read_json(path)
        for key in ("approval_percent", "signals", "in_kingdom"):
            doc.pop(key)
        path.write_text(json.dumps(dict(doc, available=False)), encoding="utf-8")
        self.assertEqual(0, self.review())
        path.unlink()
        self.assertEqual(2, self.review())

    def test_defaults_ignore_prior_files(self):
        for key in self.keys:
            self.index["datasets"][key] = dict(enabled=False, status="disabled")
        self.assertEqual(0, self.review(True))
        self.assertEqual(2, self.review())

    def test_combat_drift_preserves_direct_counts(self):
        info = dict(version=self.index["plugin_version"], started=0)
        character = read_json(self.folder / "character.json")
        path = self.folder / "combat_achievements.json"
        doc = read_json(path)
        tier = next(iter(doc["tiers"].values()))
        tier.update(tasks_completed=2, named_tasks_completed=1, tasks_total=1,
                    tasks=[dict(id=7, name="Example", complete=True)])
        doc["summary"].update(named_data_available=True, total_tasks_completed=2)
        doc["catalogue"].update(loaded=1, counts_match=False, consistent=False)
        path.write_text(json.dumps(doc), encoding="utf-8")
        self.assertIn("combat_achievements", verify_login_files(self.folder, character, info))
        doc["catalogue"]["consistent"] = True
        path.write_text(json.dumps(doc), encoding="utf-8")
        with self.assertRaises(ValueError):
            verify_login_files(self.folder, character, info)
