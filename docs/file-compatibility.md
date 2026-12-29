# File compatibility for the 1.0 preview

The plugin publishes snapshots in the character's local folder. A reader
needs read access only. It cannot request exports. Names, possessions and
progress may be private. Keep files and diagnostic logs on the player's
machine unless the player chooses to share them.

## Upgrading existing readers

[Auto](export-schedule.md) covers the nine original files and the rune pouch. A folder notification
can indicate a single changed dataset. The holdings manifest identifies a
full item capture. In 1.0, bank.json keeps owned stacks in `items` and
layout markers in `placeholders`. Merge both arrays by slot for a bank
layout. The [migration guide](consumers.md) covers older bank rows.

## Version 1 reader contract

- Use the [holdings schema](holdings.schema.json) for the optional item
  pair and the [overview schema](account-overview.schema.json) for the
  optional file index. The [dataset schemas](datasets.schema.json) describe
  the individual exports. See [coverage](coverage.md) for prerequisites.
- Use the schema version of each format, where present. The plugin build
  label is diagnostic. Moving from 0.9.0 to the 1.0 preview does not
  require renaming files or rewriting saved data.
- Readers should accept additional fields. Missing optional values stay
  unknown. Reject unsupported schema versions and malformed required
  values. Ignore unknown datasets until their meaning is supported.
- Within a schema major, the compatibility goal is to preserve required
  fields, types, units and meanings. Breaking changes require a new schema
  major and migration notes before release. Optional preview signals can
  change as their in-game meaning is verified. Avoid deriving ownership or
  progression from a raw flag alone.

## How to decide what is usable

1. Choose the intended character folder explicitly. An older file can
   remain after a setting is disabled. A recent modification time alone
   cannot establish character identity or complete coverage.
2. For the [account overview](account-overview.md), require matching login
   and file revision. An unchanged file can retain an earlier timestamp.
   An ended login is historical. Partial results may contain older observations.
3. For the [item snapshot](holdings.md), read the manifest and holdings pair.
   Require matching login and capture IDs and consistent container states.
   Retry briefly on a mismatch. If linking to an overview, use its separate
   holdings login ID and capture ID. Keep the previous result marked stale
   when a new pair cannot be verified.
4. Sum owned quantities only from observed sections. An observed empty
   list means zero. Cached, unknown and disabled sources cannot establish
   a current total. Never add the same bank, inventory or equipment items
   again from the individual files.
5. A single-file export may update the overview. It leaves the combined
   item snapshot and unrelated files alone. Individual results can
   therefore represent different moments. Use **Export All Data** with
   the bank loaded for a synchronized item capture.

No sequence of snapshots establishes whether an account is online.
The [reader examples](consumers.md) demonstrate revision checks and
how to handle optional fields.
