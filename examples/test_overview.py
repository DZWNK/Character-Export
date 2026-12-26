import unittest
from overview import matches


class OverviewTests(unittest.TestCase):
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
