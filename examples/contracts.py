"""Validate a known file by logical key, independent of user-supplied paths."""
from functools import lru_cache
import json
from pathlib import Path

from jsonschema import Draft202012Validator

DOCS = Path(__file__).resolve().parents[1] / "docs"
SCHEMA = json.loads((DOCS / "datasets.schema.json").read_text(encoding="utf-8"))
KEYS = frozenset(row["$ref"].split("/")[-1] for row in SCHEMA["oneOf"])


@lru_cache(maxsize=None)
def validator(key):
    if key not in KEYS:
        raise ValueError("Unknown dataset")
    schema = {"$defs": SCHEMA["$defs"], "$ref": "#/$defs/" + key}
    return Draft202012Validator(schema, format_checker=Draft202012Validator.FORMAT_CHECKER)


def validate(key, value):
    error = next(validator(key).iter_errors(value), None)
    if error:
        # Schema exception messages can contain private values.
        raise ValueError(f"{key} failed its {error.validator} check")
