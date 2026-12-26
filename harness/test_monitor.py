"""Replay fictional events against the same reader the Windows watcher uses."""
import copy
import json
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch

from harness.monitor import Evidence, check_logs, final_files_match, probe, read_json, validate_pair, watch


class MonitorTest(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)
        self.root = Path(self.tmp.name)
        self.folder = self.root / "home/.runelite/character-exporter/Example"
        self.folder.mkdir(parents=True)
        self.work = self.root / "logs/test"
        self.work.mkdir(parents=True)
        self.data = read_json(Path("build/holdings-preview/observed/holdings.json"))
        self.data["datasets"]["bank"]["items"] = self.data["datasets"]["bank"]["items"][:2]
        self.info = dict(prior=[], started=0, version=self.data["plugin_version"], run="test", sha256="abc", pid=1)
        self.write_pair()

    def test_wiki_button_warning_does_not_hide_other_invocation_errors(self):
        log = self.work / "stdout.log"
        wiki = ('Exception in invoke\njava.lang.NullPointerException: "btnChld" is null\n'
                '    at net.runelite.client.plugins.wiki.WikiDpsManager.addButton(WikiDpsManager.java:176)\n')
        log.write_text(wiki)
        self.assertEqual(check_logs(self.work), 1)
        for suffix in ("    at com.dzwnk.exporter.Example.run()", "Exception in invoke\nunknown"):
            log.write_text(wiki + suffix)
            with self.assertRaisesRegex(ValueError, "Exception in invoke"):
                check_logs(self.work)

    def write_pair(self):
        index = copy.deepcopy(self.data)
        index["file"] = "holdings.json"
        for section in index["datasets"].values():
            section.pop("items", None)
        (self.folder / "holdings.json").write_text(json.dumps(self.data))
        (self.folder / "manifest.json").write_text(json.dumps(index))

    def test_previous_login_and_stale_files_cannot_pass(self):
        self.info["prior"] = [self.data["login_id"]]
        self.assertIsNone(validate_pair(self.folder, self.info))
        self.info.update(prior=[], started=9e9)
        self.assertIsNone(validate_pair(self.folder, self.info))

    def test_bad_version_and_mixed_pair_rejected(self):
        with self.assertRaises(ValueError):
            validate_pair(self.folder, dict(self.info, version="old"))
        self.data["capture_id"] = "00000000-0000-0000-0000-000000000000"
        (self.folder / "holdings.json").write_text(json.dumps(self.data))
        with self.assertRaises(RuntimeError):
            validate_pair(self.folder, self.info)

    def test_placeholder_must_contribute_zero(self):
        self.data["datasets"]["bank"]["items"][1]["owned_quantity"] = 1
        self.write_pair()
        with self.assertRaises(ValueError):
            validate_pair(self.folder, self.info)

    def test_bank_close_swap_reopen_and_hop(self):
        tracker = Evidence()
        tracker.observe(validate_pair(self.folder, self.info))
        self.assertEqual(tracker.passed, {"holdings", "bank"})
        sets = self.data["datasets"]
        sets["bank"]["status"] = "cached"
        self.data["capture_id"] = "closed"
        tracker.observe(copy.deepcopy(self.data))
        self.assertIn("closed", tracker.passed)
        sets["equipment"]["items"] = copy.deepcopy(sets["inventory"]["items"])
        self.data["capture_id"] = "duplicate"
        duplicate = copy.deepcopy(tracker)
        duplicate.observe(copy.deepcopy(self.data))
        self.assertNotIn("swap", duplicate.passed)
        sets["inventory"]["items"] = []
        self.data["capture_id"] = "swapped"
        tracker.observe(copy.deepcopy(self.data))
        self.assertIn("swap", tracker.passed)
        sets["bank"]["status"] = "observed"
        self.data["capture_id"] = "reopened"
        tracker.observe(copy.deepcopy(self.data))
        self.assertIn("reopen", tracker.passed)
        self.data.update(login_id="new", capture_id="hopped")
        tracker.observe(copy.deepcopy(self.data), hopped=True)
        self.assertIn("hop", tracker.passed)

    def test_logout_needs_session_and_last_contents(self):
        char = dict(session_id="session")
        for key in ("inventory", "equipment"):
            row = dict(plugin_version=self.info["version"], exported_at=self.data["captured_at"],
                       session_id="session", items=self.data["datasets"][key]["items"])
            (self.folder / (key + ".json")).write_text(json.dumps(row))
        self.assertTrue(final_files_match(self.folder, self.data, char, self.info))
        self.assertFalse(final_files_match(self.folder, self.data, dict(session_id="old"), self.info))
        self.data["datasets"]["inventory"]["items"] = []
        self.assertFalse(final_files_match(self.folder, self.data, char, self.info))

    def test_wrong_run_and_startup_exception_are_failures(self):
        (self.work / "probe.log").write_text("time START other 1.0\n")
        with self.assertRaises(ValueError):
            probe(self.work, self.info)
        (self.work / "stdout.log").write_text("ClientThread - Exception in invoke\n")
        with self.assertRaises(ValueError):
            check_logs(self.work)

    def test_distinguishes_external_plugin_warnings(self):
        path = self.work / "stdout.log"
        prefix = "Client WARN EventBus - Uncaught exception in event subscriber\n"
        path.write_text(prefix + " at net.runelite.client.plugins.loottracker.LootTrackerPlugin.onChatMessage")
        self.assertEqual(check_logs(self.work), 1)
        path.write_text(prefix + " at com.dzwnk.exporter.CharacterStateExporterPlugin.onGameTick")
        with self.assertRaises(ValueError):
            check_logs(self.work)

    @patch("harness.dev.running", return_value=True)
    @patch("builtins.print")
    def test_no_false_success_at_login_or_partial_session(self, output, running):
        version = self.info["version"]
        (self.work / "probe.log").write_text(
            f"time START test {version}\ntime ACTIVE\ntime CLIENT_THREAD\ntime STATE LOGIN_SCREEN\n")
        self.assertEqual(2, watch(self.root, self.info, once=True))
        self.assertEqual(0, watch(self.root, self.info, startup=True))
        char = dict(plugin_version=version, stats={"test": 1}, session_id="session",
                    exported_at=self.data["captured_at"])
        (self.folder / "character.json").write_text(json.dumps(char))
        with (self.work / "probe.log").open("a") as stream:
            stream.write("time STATE LOGGED_IN\n")
        self.assertEqual(2, watch(self.root, self.info, once=True, verify=True))

    @patch("harness.dev.running", return_value=False)
    @patch("builtins.print")
    def test_resume_two_accounts_in_either_order(self, output, running):
        import os
        from harness.monitor import STEPS
        version = self.info["version"]
        (self.work / "probe.log").write_text(
            f"time START test {version}\ntime ACTIVE\ntime CLIENT_THREAD\ntime STATE LOGGED_IN\ntime STATE LOGIN_SCREEN\n")
        char = dict(plugin_version=version, stats={"test": 1}, session_id="session",
                    exported_at=self.data["captured_at"])
        old = self.folder.parent / "Older" / "character.json"
        old.parent.mkdir()
        new = self.folder / "character.json"
        for file in (old, new):
            file.write_text(json.dumps(char))
        os.utime(old, (1, 1))
        for key in ("inventory", "equipment"):
            row = dict(char, items=self.data["datasets"][key]["items"])
            (self.folder / (key + ".json")).write_text(json.dumps(row))
        for order in ([old, new], [new, old]):
            for login, expected in ((self.data["login_id"], 0), ("different", 2)):
                report = dict(self.info, passed=list(STEPS), login_id=login)
                (self.work / "report.json").write_text(json.dumps(report))
                with patch.object(Path, "glob", return_value=order):
                    self.assertEqual(expected, watch(self.root, self.info, once=True))

    def test_legacy_report_requires_final_login_and_logout(self):
        from harness.monitor import resume_steps
        active = self.folder / "character.json"
        (self.work / "probe.log").write_text(
            "2020-01-01T10:00:00Z STATE LOGGING_IN\n2020-01-01T10:05:00Z STATE LOGIN_SCREEN\n")
        (self.work / "report.json").write_text("{}")
        data = dict(captured_at="2020-01-01T10:04:00Z")
        report = dict(result="PASS", passed=["swap", "logout"])
        for stamp, expected in (("09:59", set()), ("10:01", {"swap"})):
            active.write_text(json.dumps(dict(exported_at=f"2020-01-01T{stamp}:00Z")))
            self.assertEqual(expected, resume_steps(report, self.work, active, data))

    @patch("builtins.print")
    def test_overview_rejects_unrelated_revision_and_requires_final_marker(self, output):
        from harness.overview import check_overview
        index = read_json(Path("build/holdings-preview/observed/account_overview.json"))
        path = self.folder / "account_overview.json"
        log = self.work / "probe.log"
        version = self.info["version"]
        log.write_text(f"time START test {version}\ntime STATE LOGGED_IN\n")
        for key in ("character", "quests", "inventory", "equipment"):
            row = index["datasets"][key]
            when = index["published_at"]
            row.update(status="observed", last_observed=when, last_changed=when, file_exported_at=when)
            document = dict(plugin_version=version, login_id=index["login_id"], session_id="example",
                            exported_at=when)
            if key == "character":
                document.update(account_name="Example", account_type="NORMAL", account_type_raw=0,
                                quest_points=1, stats={}, world=301, game_state="LOGGED_IN", world_types=[])
            elif key == "quests":
                document.update(quests=[dict(id=1, name="Example", state="FINISHED")],
                                summary=dict(finished=1, in_progress=0, not_started=0))
            else:
                document.update(kind=key, items=[], item_count=0, ownership="personal")
            (self.folder / row["file"]).write_text(json.dumps(document))
        path.write_text(json.dumps(index))
        self.assertEqual(0, check_overview(self.root, self.info))
        with log.open("a") as stream:
            stream.write("time STATE LOGIN_SCREEN\n")
        self.assertEqual(2, check_overview(self.root, self.info))
        index["login_ended"] = True
        path.write_text(json.dumps(index))
        self.assertEqual(0, check_overview(self.root, self.info))
        document["login_id"] = "other"
        (self.folder / "equipment.json").write_text(json.dumps(document))
        self.assertEqual(2, check_overview(self.root, self.info))
