"""Check all synthetic Java captures against the contract and the example reader."""
from pathlib import Path
import json

from jsonschema import Draft202012Validator

from holdings import read_capture, totals
from signal_reference import check as check_reference

check_reference()

root = Path(__file__).resolve().parents[1]
schema = json.loads((root / "docs/holdings.schema.json").read_text(encoding="utf-8"))
Draft202012Validator.check_schema(schema)
validator = Draft202012Validator(schema, format_checker=Draft202012Validator.FORMAT_CHECKER)
for state in ("unknown", "observed", "cached", "disabled"):
    directory = root / "build/holdings-preview" / state
    for name in ("manifest", "holdings"):
        document = json.loads((directory / f"{name}.json").read_text(encoding="utf-8"))
        validator.validate(document)
        assert document["datasets"]["bank"]["status"] == state
    data = read_capture(directory)
    if state == "observed":
        counts = totals(data)
        assert len(counts) == 500 and sum(counts.values()) == 501 and counts[1] == 2
    else:
        try:
            totals(data)
        except ValueError:
            pass
        else:
            raise AssertionError(f"Reader trusted {state} bank")
print("Verified 8 JSON documents and all four reader outcomes")

schema = json.loads((root / "docs/account-overview.schema.json").read_text(encoding="utf-8"))
Draft202012Validator.check_schema(schema)
preview = root / "build/holdings-preview/observed"
index = json.loads((preview / "account_overview.json").read_text(encoding="utf-8"))
Draft202012Validator(schema, format_checker=Draft202012Validator.FORMAT_CHECKER).validate(index)
holdings = read_capture(preview)
assert index["datasets"]["holdings"]["capture_id"] == holdings["capture_id"]
assert index["datasets"]["holdings"]["holdings_login_id"] == holdings["login_id"]
assert index["datasets"]["character"]["status"] == "unknown"
assert index["datasets"]["slayer_task"]["status"] == "disabled"
print("Verified account overview schema and holdings link")

from contracts import KEYS, SCHEMA, validate
from overview import matches

Draft202012Validator.check_schema(SCHEMA)
sample = root / "build/account-preview"
index = json.loads((sample / "account_overview.json").read_text(encoding="utf-8"))
Draft202012Validator(schema, format_checker=Draft202012Validator.FORMAT_CHECKER).validate(index)
fixture = root / "examples/fixtures"
documents = json.loads((fixture / "legacy.json").read_text(encoding="utf-8"))
for key in (KEYS - documents.keys()) | {"inventory", "equipment"}:
    document = json.loads((sample / (key + ".json")).read_text(encoding="utf-8"))
    assert matches(index, key, document), key
    documents[key] = document
assert set(documents) == KEYS == set(index["datasets"]) - {"holdings"}
for key, document in documents.items():
    validate(key, document)
    # Older readers should accept additive fields. Incompatible majors fail.
    validate(key, dict(document, future_field=True))
    for broken in ({k: v for k, v in document.items() if k != "login_id"},
                   dict(document, schema_version=2) if "schema_version" in document else {}):
        try:
            validate(key, broken)
        except ValueError:
            continue
        raise AssertionError(key)
for player in ("Juniper", "Pebble"):
    for name in ("manifest", "holdings"):
        validator.validate(json.loads((fixture / player / (name + ".json")).read_text(encoding="utf-8")))
print(f"Verified {len(KEYS)} dataset contracts, paired revisions, schema failures and fictional accounts")
