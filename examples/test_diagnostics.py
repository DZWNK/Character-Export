import io
import json
from contextlib import redirect_stdout
from pathlib import Path
import shutil
from tempfile import TemporaryDirectory
import unittest

from diagnostics import main, report


class DiagnosticTest(unittest.TestCase):
    def test_synthetic_login_and_redaction(self):
        sample = Path("build/account-preview")
        with TemporaryDirectory() as tmp:
            folder = Path(tmp) / "private-example"
            shutil.copytree(sample, folder)
            result = report(folder)
            self.assertFalse({"invalid", "missing", "mismatch", "failed"} & result["counts"].keys())
            char = folder / "character.json"
            doc = json.loads(char.read_text(encoding="utf-8"))
            doc["account_name"] = "ExamplePrivateName"
            doc["stats"] = "untrusted content"
            char.write_text(json.dumps(doc), encoding="utf-8")
            out = io.StringIO()
            with redirect_stdout(out):
                self.assertEqual(1, main(folder))
            self.assertEqual(1, json.loads(out.getvalue())["counts"]["invalid"])
            for value in (str(folder), doc["account_name"], doc["stats"], doc["login_id"]):
                self.assertNotIn(value, out.getvalue())
            char.unlink()
            self.assertEqual(1, report(folder)["counts"]["missing"])

    def test_untrusted_overview_does_not_echo_data(self):
        with TemporaryDirectory() as tmp:
            path = Path(tmp) / "account_overview.json"
            path.write_text('{"schema_version":"private"}', encoding="utf-8")
            out = io.StringIO()
            with redirect_stdout(out):
                self.assertEqual(1, main(tmp))
            self.assertEqual("Overview missing, unreadable or unsupported.", out.getvalue().strip())

    def test_replaced_pair_detected(self):
        with TemporaryDirectory() as tmp:
            folder = Path(tmp) / "account"
            shutil.copytree("build/holdings-preview/observed", folder)
            self.assertEqual(1, report(folder)["counts"]["observed"])
            shutil.copyfile("examples/fixtures/Juniper/manifest.json", folder / "manifest.json")
            self.assertEqual(1, report(folder)["counts"]["mismatch"])
