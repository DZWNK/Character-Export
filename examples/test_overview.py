import unittest
from overview import matches, optional_readings


class OverviewTests(unittest.TestCase):
    def test_new_readings_require_matching_files_and_preserve_raw_zero(self):
        for key, group, name in (("storage_signals", "essence_pouches", "small"),
                                 ("unlocks", "respawn", "edgeville")):
            row = dict(enabled=True, status="partial", file_exported_at="now")
            index = dict(login_id="a", login_ended=False, datasets={key: row})
            doc = dict(login_id="a", exported_at="now", schema_version=1, kind=key)
            self.assertEqual({}, optional_readings(index, key, doc))
            doc[group] = {name: 0, "ignored": 3}
            self.assertEqual({name: 0}, optional_readings(index, key, doc))
            for changed in (dict(doc, login_id="b"), dict(doc, exported_at="old"),
                            dict(doc, schema_version=2), dict(doc, kind="other")):
                self.assertEqual({}, optional_readings(index, key, changed))
            self.assertEqual({}, optional_readings(dict(index, login_ended=True), key, doc))
            row["enabled"] = False
            self.assertEqual({}, optional_readings(index, key, doc))

    def test_legacy_file_must_match_login_and_published_revision(self):
        row = dict(enabled=True, status="observed", file_exported_at="before", last_observed="now")
        index = dict(login_id="a", datasets={"inventory": row})
        doc = dict(login_id="a", exported_at="before")
        self.assertTrue(matches(index, "inventory", doc))
        for other in (dict(doc, login_id="b"), dict(doc, exported_at="now"), {}):
            self.assertFalse(matches(index, "inventory", other))
        for state in ("disabled", "unknown", "failed"):
            row["status"] = state
            self.assertFalse(matches(index, "inventory", doc))

    def test_combined_capture_has_its_own_identity(self):
        row = dict(enabled=True, status="partial", holdings_login_id="b", capture_id="c")
        index = dict(login_id="a", datasets={"holdings": row})
        data = dict(login_id="b", capture_id="c")
        self.assertTrue(matches(index, "holdings", data))
        self.assertFalse(matches(index, "holdings", dict(data, capture_id="d")))
        row["changes_after_tick"] = True
        self.assertFalse(matches(index, "holdings", data))


class EndOfLoginTest(unittest.TestCase):
    def test_late_signal_is_not_a_current_revision(self):
        row = dict(enabled=True, status="partial", file_exported_at="before", changes_after_tick=True)
        index = dict(login_id="a", datasets={"unlocks": row})
        doc = dict(login_id="a", exported_at="before")
        self.assertFalse(matches(index, "unlocks", doc))
        row["changes_after_tick"] = False
        self.assertTrue(matches(index, "unlocks", doc))
