# Local holdings API v1

Enable **Local holdings API** and the three container exports, log in and open the bank.
Click **Export All Data** after loading. Wait for **Item snapshot: 3/3 saved**. The item snapshot groups your bank, inventory and worn gear. Use **Files & Tools → Copy Item File Path** for the path to `holdings.json`. Choose the character folder under
`.runelite/character-exporter/` in your reader. **Export All Data** requests a new
capture on the next logged-in game tick. Keep the bank open until the status updates.
The counter covers enabled sources only. A 2/2 result means one source is disabled.

No server, key, upload or debug logging is needed. Files reveal possessions to anyone
with access to the folder. Disabling the API stops new captures. Pending writes may
finish and existing files stay on disk. Check timestamps before sharing or importing.

The [sidebar planner](planner.md) retains a complete local plan across sessions in planner_snapshot.json. That file is private to the planner. The API continues to mark unobserved banks cached or unknown and never imports prior-session rows into a fresh capture.

## Try it without RuneLite

Open [holdings.html](../examples/holdings.html) locally in a browser. Change the
example from bank open to closed, unseen or disabled. The example sword has a bank
placeholder and a real equipment row. Only the equipped sword contributes to ownership.
The viewer can also open a single local holdings.json up to 5 MB. It does not follow
changes to the file. Search by text, canonical ID or raw ID. The combined count
refers to unique canonical IDs across all three containers, independent of the filter.

## Reading

For a single import, read `holdings.json` once. It contains every section in the same
document. For live updates, watch the **directory** for replacement of `manifest.json`.
Reopen files by name after replacement. The manifest has the same metadata without
item rows, plus `file` set to `holdings.json`. It covers only these three containers.
It is published last. Require matching `login_id` and `capture_id` across both files,
retry briefly on mismatch or a missing file, and keep the last successful import
marked stale on persistent failure. A reader can miss intermediate captures.
The original separate exports have independent timing.

Run the [Python 3.9+ example](../examples/holdings.py) from the repository root.
It uses only the standard library and refuses to total incomplete data.

```sh
python3 examples/holdings.py "/path/to/.runelite/character-exporter/ExamplePlayer"
```

## Data contract

Both files use UTF-8 and the [v1 schema](holdings.schema.json). Reject unknown
`schema_version` values, tolerate new optional keys and use `plugin_version` for
diagnostics. The random `login_id` changes on logout, hop, connection loss,
account switch or API restart. It is local to this API. Each capture has a new
`capture_id` and UTC `captured_at`. Files describe the last saved snapshot and
cannot establish whether the player is online.

Read `datasets.bank`, `datasets.inventory` and `datasets.equipment` individually.

| Status | Meaning | What to do |
|---|---|---|
| observed | Read on this capture's game tick | An empty items array means empty |
| cached | Earlier observation from this login | Show its date and exclude from synchronized totals |
| unknown | No observation this login | Use the refresh hint or try Export All Data |
| disabled | Container export switched off | Keep the quantity unknown |

For observed and cached sections, `last_observed` is the last successful read and
`last_changed` is when this API first saw the current raw slot contents in this login.
Neither establishes the exact time of the player's action. The bank must be visible
for a new observation. Scheduled modes can record visible bank changes between captures.
A new reading can therefore appear as cached at the next export. Reusing
a reading without a new observation leaves its timestamps unchanged. Only observed
and cached sections in holdings.json contain `items`.

- `slot` is zero-based. Gaps and omitted fillers are normal.
- `raw_id` is the game item ID. `id` is RuneLite's canonical ID. `name` is a display
  label that can be empty. Use numeric IDs for joins.
- `quantity` preserves the original quantity. Sum `owned_quantity` by ID.
  A row with `placeholder: true` contributes zero. A genuine singleton contributes one.
- The separate container files retain existing fields and gain raw_id and owned_quantity.
  Older files may lack both. A legacy placeholder with no marker cannot be reliably
  distinguished from a real item by quantity alone.
- These totals exclude other stores such as the rune pouch and shared storage.

## Timing and recovery

Only manual and scheduled full exports request a capture. Open the bank
and click **Export All Data** again if it was loading. Queued captures
can finish after logout. See the [schedule](export-schedule.md).

The writer stages each document beside its target and requests atomic replacement.
A filesystem without atomic replacement support may reject writes. On persistent
errors check folder permissions, file locks and filesystem support. The API reports
failure in the sidebar. Retry with **Export All Data** after fixing the cause.
No atomic transaction spans both files.

## Local verification

The following commands run on the development machine with cached Gradle dependencies.
The schema check uses the Python jsonschema package. The reader itself needs only Python.

```sh
./gradlew build shadowJar holdingsPreview --offline
python3 -B examples/test_holdings.py
python3 -B examples/check_preview.py
python3 -B examples/holdings.py build/holdings-preview/observed
```

The preview generates fictional data in build/holdings-preview and measures 100
inventory changes with an unchanged 1,000-row bank. It uses synthetic item lookups.
For Windows, run [Test-Holdings.ps1](../windows/Test-Holdings.ps1) from a private
Windows-local checkout after building shadowJar. It needs Java and uses a unique
folder under the current user's temporary directory. If PowerShell rejects a WSL
network path, copy the script, runelite-plugin.properties and the all-in-one test
jar to a private local folder preserving the windows/ and build/libs/ layout.
This test opens no game client. It checks that a Windows file lock preserves
the old snapshot and that a later replacement succeeds.

Before release, verify
the sidebar and file replacement on Windows in a development client. Check a never-opened
bank, empty bank, placeholder, rapid swap, closed bank, unchanged reopen, settings change,
locked target, logout, world hop and second account. Compare actual slots and observe
frame time and write latency during repeated inventory changes with a large bank.
