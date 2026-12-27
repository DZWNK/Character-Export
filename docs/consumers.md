# Building a local reader

The 1.0 release candidate keeps the existing account folder. Imports need
only local read access. Never upload a character directory or logs for
diagnosis. All examples use fictional data. The plugin does not launch
these readers.

## Migrating a 0.6 reader

Keep the existing account folder and filenames. In 1.0 **Auto · legacy files**
is the default for profiles without a saved frequency. [Check the nine
sources and timing](export-schedule.md). The 0.8 and 0.9 previews used
manual or scheduled saves. Users with a saved frequency can explicitly
select Auto to restore change updates. All modes support **Export All Data**.

Watch the directory for replacements as well as changes. Ignore temporary
files, group duplicate notifications and reopen the final name. A single
save can produce several events. An unchanged payload may produce none.
Treat each file as an independent observation. A full export with the bank
loaded is the way to request a combined snapshot.

| Reader | What to change |
| --- | --- |
| Watches files or polls a folder | Rescan after writes and replacements. Display the observation time even if the last poll succeeded. |
| Reads on demand or imports files | Show the account and each file’s `exported_at`. Missing or disabled data can leave an older file on disk. |
| Totals bank, inventory and equipment | Prefer a complete holdings pair. Separate files can count a moved item twice. A cached bank can support a dated plan, but cannot prove current ownership. |

In 1.0 `bank.json`, `items` contains owned stacks and `item_count` is
their row count. The separate `placeholders` array preserves original
slot numbers. Merge by slot for a layout view. Holdings v1 and some earlier
exports keep flagged placeholders in `items`. Skip `placeholder: true`
and prefer `owned_quantity` when present, including zero. An older unmarked
singleton may be ambiguous. Never discard every stack of one. For the optional index, see [file compatibility](file-compatibility.md).

## Try a packing list

From the repository root, run this offline example with a fictional
account, canonical item ID 42 and a target of ten.

```sh
python3 examples/check_item.py examples/fixtures/Juniper 42 10
```

Juniper owns seven and needs three. Replace Juniper with Pebble to see
why a cached bank stops the calculation. For real files, enable **Local
holdings API**, bank, inventory and equipment. Export with the bank loaded
and pass the character folder containing both files. A minimal Python
reader from the repository root looks like this.

```python
from examples.holdings import read_capture, totals

capture = read_capture("examples/fixtures/Juniper")
print(capture["captured_at"], totals(capture)[42])
```

Handle validation failures as unavailable data. The [complete example](../examples/check_item.py)
shows the error path. Readers cannot start a capture or control the game.

## Optional fields added in 0.9.0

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

## Reusable readers

From the repository root, open **examples/holdings.html** locally.
Switch bank states and expand **Developer examples**. The browser shows
one document. All four libraries validate a matching pair for personal totals.
Juniper has seven owned units of ID 42. Pebble has a cached bank and cannot
supply a combined count.

```python
from examples.character_export import Character, accounts, difference

root = "examples/fixtures"
print(accounts(root))
account = Character("Juniper", root)
stamp, counts = account.snapshot()
print(stamp, counts[42])
```

For real accounts omit the root to use the home directory default or pass
the exporter directory. Choose a listed account explicitly. Python also
offers bank_count, level and completed for standalone files, each with
an observation time. An ambiguous old bank singleton raises ValueError.
Character.watch() yields sets of dataset names on initial discovery,
replacement and removal. Re-read the relevant file and handle missing or
invalid data. Use difference(old_counts, new_counts) on two complete readings
for the same account. A signed delta cannot tell you what caused it.

```js
const api = require('./examples/holdings.js');
const stop = api.watch('examples/fixtures/Juniper',
  data => console.log(data.capturedAt, data.counts.get(42)),
  () => console.warn('Waiting for a complete capture'));
setTimeout(stop, 3000);
```

Node exposes accounts(root), snapshot(folder) and watch. Include
**examples/character_export.hpp** for C++17 or depend on the local
**examples/rust** crate for Rust. Both expose accounts, snapshot and
Watcher. Keep one watcher per folder and call poll on a timer. C++ calls
your callback for a new capture and throws for unreadable pairs. Rust
returns Ok(Some(snapshot)), Ok(None) for unchanged data or Err on failure.
Retry after a replacement. Do not display an unavailable total as zero.
The holdings pair changes with full exports. Use standalone files for
automatic updates. Never use a masked name as a stable account key.
