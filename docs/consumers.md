# Building a local reader

This unreleased preview keeps the existing account folder. Imports need
only local read access. Never upload a character directory or logs for
diagnosis. All examples use fictional data. The plugin does not launch
these readers.

Versions 0.8.0, 0.9.0 and the [1.0 preview](file-compatibility.md) use [manual or scheduled snapshots](export-schedule.md). Show the observation time even during an active login.

## Reading 0.9.0 files

Version 1 schemas accept the earlier releases and the 1.0 preview. Presets may disable individual
sources, so always recheck the overview before using files from disk.
After validating each document and matching its overview revision, a
Python reader can display these optional raw fields.

```python
edgeville = unlocks.get("respawn", {}).get("edgeville")
colossal = storage_signals.get("essence_pouches", {}).get("colossal")
```

Keep missing readings as `None`. Neither value establishes current location
or item ownership. The [overview example](../examples/overview.py) also
checks the login and file timestamp before showing these groups.

## Choosing the right file

1. Start with [account overview](account-overview.md) when enabled. Require
   schema version 1. Check login_ended before treating any result as live.
   Absence of a final logout marker cannot prove the client is still running.
2. Look up known keys using [coverage](coverage.md). Never open arbitrary
   paths from JSON. Unknown and missing mean no verified reading. Disabled
   means the prior file must be ignored. Retry pending or failed writes.
3. Require the same login_id and file_exported_at matching exported_at.
   For holdings use the separate paired login and capture IDs. Reread the
   complete set after a mismatch. Check individual observation times inside
   partial and cached sources.
4. Validate [the per-file schema](datasets.schema.json) by key. For example
   use the fragment `#/$defs/farming` or examples/contracts.py. See the
   [overview schema](account-overview.schema.json) and the separate
   [paired schema](holdings.schema.json) for manifest and holdings.
   Preserve unfamiliar additive fields and reject incompatible major versions.
5. For personal totals, follow [holdings](holdings.md). Require observed
   containers. Never merge personal items with group storage, charge signals,
   logged unlocks, exchange offers or potion doses. Placeholder rows own zero.
   A matched historical capture still has a timestamp. Choose an age limit
   suitable for your application.

## Four reader examples

The command-line examples print the number of distinct owned IDs and total
units. They check the pair and observed source states. They do not decide if
the user is currently logged in. Juniper contains a placeholder and seven
units of the same item. Pebble has a cached bank and must be rejected.
Run from the plugin repository with locally available dependencies.

```bash
python3 examples/holdings.py --counts examples/fixtures/Juniper
node examples/holdings.js examples/fixtures/Juniper
mkdir -p build/readers
g++ -std=c++17 examples/holdings.cpp -o build/readers/read-cpp
build/readers/read-cpp examples/fixtures/Juniper
cargo run --offline --manifest-path examples/rust/Cargo.toml -- examples/fixtures/Juniper
./dev readers
```

Python 3.9+ and Node.js need no packages for the two holdings readers.
C++ uses nlohmann/json. Rust uses serde_json from the local Cargo cache.
Run `./dev readers --portable` for Python and JavaScript only. Use the
existing holdings.html offline for an interactive view. Only open files
you intend to inspect. Totals and full snapshots can be sensitive.

## Diagnostics and migration

Run `./dev offline` first to create synthetic output. Then try
`./dev diagnose build/account-preview`. A real folder works with the same
command. Supply `--task-folder` only when checking the separate Slayer task
directory. The report contains aggregate counts and a login-ended flag.
Exit 1 means an unreadable overview, failure, mismatch, missing or invalid
file. A separate_folder count means the task file was skipped. No command
sends the report anywhere.

Existing consumers can keep their legacy paths and holdings v1 pairing.
New optional keys can be absent in earlier overview v1 snapshots. Treat
older unversioned files without a matching overview as historical imports.
The per-file schema describes this preview's output, including additions
to legacy documents. It does not validate every historical plugin version.
Use the new direct tier counts for combat progress and consult catalogue
consistency before displaying individual tasks. Keep old copies outside
the active export directory if you need history. Disabling a setting stops
updates and retains the previous file.

See [raw fields](signals.md), [Slayer](slayer-profile.md),
[unlocks](unlocks.md), [farming](farming.md) and
[other observations](observations.md) for limits and provenance.
