# Character Export

A RuneLite plugin that writes observed character data to local JSON files, for use by external tools.

## Take a snapshot

Choose the sources you want in Character Export settings. Open any storage
you want to include, wait for it to load and click **Export All Data**.
Only enabled sources available to RuneLite can be refreshed.

## Upgrading from 0.6

**Auto · legacy files** is the 1.0 default when no frequency is saved.
It keeps the same account folder and automatically updates enabled
character, quest, diary, combat achievement, collection log, bank, seed
vault, inventory and equipment files. Load storage to refresh it. Auto queues the latest changed items and
collection pages on the next eligible game tick (about 0.6 seconds).
Progress checks run at most every five ticks (about three seconds).
Disk writes and dashboard refreshes can take longer.

**Export All Data** saves a full snapshot in any mode. Use it for the
planner, the holdings API and additional files. If you choose **Manual
only** or a 1, 3 or 6 hour schedule, automatic change updates stop.
Scheduled modes remember visible bank changes until the next export in
the same login, even if the bank closes. Cached bank data keeps its change
time and stays separate from a fresh planner snapshot.
Existing saved frequency choices remain in effect. Check [timing and
limits](docs/export-schedule.md) and the [reader guide](docs/consumers.md).

## Plan from an export

Enable **Local holdings API** and the bank, equipment and inventory exports.
With the bank loaded, click **Export All Data**, then **Open planner**.
Use the [planner guide](docs/planner.md) to check goals, supplies, quests,
diaries, gear and banked XP. The API keeps one complete plan per character
in planner_snapshot.json. **Cached** shows its original timestamp after a
closed-bank export or restart. **Latest items** shows new bag and gear
readings separately. **Planner history** optionally records daily
progress in the character folder. History and the API default to off.

The same planner menu includes **My plans** for custom trips and goals,
**Changes** for comparing captures and **Find items** for locations.
**File health** works without the API. It reports local export status.
Use **Private copy** to review a single category before copying it.

**Privacy & diagnostics → Mask name and world** substitutes a login alias,
world 0 and empty world types in future character files and masks the
Slayer header. The account folder, planner cache, logs and older files can
still identify you. Keep the directory private. Turning a source off leaves
previous files on disk.

Developers can try the [offline examples](examples/holdings.html) with
fictional data and [read and watch files](docs/consumers.md#reusable-readers).
The JSON is compact in 1.0. Parse the document independently of whitespace.

## Setup and presets

Open **Setup & presets** in the sidebar. The guide opens automatically for
a character with no export files until you close it. You can reopen it at
any time. **Choose a preset** shows the options for the 13 core files.

| Choice | What it saves |
|---|---|
| Progress only | Character, quests, diaries, combat achievements and collection log |
| Items only | Bank, inventory, equipment, rune pouch, looting bag, potion storage, seed vault and group storage |
| All core files | Both groups |
| Save as custom | Remembers the current core switches in this RuneLite profile |
| Load custom | Restores your saved selection after you confirm |
| Undo last preset | Restores the previous switches while the plugin is running and those settings still match |

Review the changes. **Back** cancels the preview. **Apply** changes the
settings for this RuneLite profile, including other characters using it.
**Export All Data** saves the next snapshot. Changing a preset leaves older
files on disk and keeps your existing schedule.

Presets leave Slayer task, Additional Data, Account overview, Planner history, Local holdings
API and debug logging alone. The API only includes enabled item sources, so
turning off the bank also removes its contents from the next item snapshot.

### Restore defaults

In **Setup & presets**, choose **Restore defaults…** to review the reset.
**Back** cancels it. **Reset** restores Auto for the original nine files and enables
all 13 core exports in the current RuneLite profile. It switches off the API, account
overview, planner history, Slayer task, additional data and debug logging. Existing files
and the saved custom preset stay in place. Reset also makes your name and world visible again in future exports. This reset has no undo.

## Export one file

Under **Files & Tools**, choose **Export one file…** and select an enabled
core source. For example, open the bank and choose **Bank** to update
`bank.json`. The file menu is separate from the path picker. Disabled
sources and inapplicable group storage are unavailable.

This action leaves the export timer and combined item snapshot alone.
Choose **Export All Data** to refresh `holdings.json`. See the
[file compatibility guide](docs/file-compatibility.md) for reader behavior.

## Find a setting

**Export frequency**, **Account overview**, **Local holdings API** and **Planner history** stay at the top.
Hover over a setting name for help, including which storage to open before exporting.
Use the arrow beside a section to show or hide its settings. Collapsing a section leaves its choices active.

| Section | Settings |
|---|---|
| **Character & Progress** | Character, quests, diaries, combat achievements, collection log and Slayer task |
| **Items & Storage** | Bank, inventory, equipment, rune pouch, looting bag, potion storage, seed vault and group storage |
| **Additional Data** | The nine [optional account files](#optional-account-files), all off by default |
| **Privacy & diagnostics** | Mask name and world, Debug logging |

All four sections in settings and all four sidebar sections start expanded. Existing profiles keep their saved export choices.

## Account overview (preview)

Enable **Account overview** and click **Export All Data** to see which files
belong to this login, what is missing and how to refresh it. The optional
[local index](docs/account-overview.md) keeps the existing export paths.
Run `./dev logout-test` for an offline replay of rapid logout without game input.

## Optional account files

Enable only the categories you need. All nine preview switches below start
off. Use **Account overview** and **Export All Data** to inspect readiness.
A file may be partial or unavailable until its source is observed.
With **Account overview** enabled, see **Additional Data** in the sidebar
to see each enabled source and hover for refresh tips. Partial readings count as
observed. Pending, unknown and failed sources do not. A lower count can
be expected when an account has no kingdom or exchange observations.

| File | Purpose |
|---|---|
| [slayer_profile.json](docs/slayer-profile.md) | Points, streaks, block slots and reward settings |
| [unlocks.json](docs/unlocks.md) | Selected prayer, travel, respawn and reward unlock signals |
| [storage_signals.json](docs/coverage.md) | Tool leprechaun, essence pouch and charge readings |
| [farming.json](docs/farming.md) | Visited patches, contract signals and optional time estimates |
| [house.json](docs/observations.md) | Jewellery box and portal nexus variables |
| [rewards.json](docs/observations.md) | Selected balances and purchases |
| [bosses.json](docs/observations.md) | Activity counters and available time signals |
| [kingdom.json](docs/observations.md) | Miscellania approval and coffer readings |
| [exchange.json](docs/observations.md) | Observed offer slots this login |

Farming reveals visited areas. Exchange can include quantities and prices.
Files remain on disk when disabled. The [reader guide](docs/consumers.md)
covers schemas, privacy, fictional accounts, diagnostics and migration.

## Local holdings API

Enable **Local holdings API** in Character Export, keep bank, inventory and equipment
enabled, then open your bank. Click **Export All Data** once it loads. Wait for **Item snapshot: 3/3 saved** under **Items & Storage**.
Use **Files & Tools → Copy Item File Path** to give a local reader the path to `holdings.json`.
It contains the three sections together. Copying a path does not request another export.
The optional API is off by default. No network service or upload is involved.

The planner uses this same capture to keep a complete item count separate
from later, partial readings. Developers can [try a packing list example](docs/consumers.md)
with fictional data and check how it handles a cached bank.

Open the [offline viewer](examples/holdings.html) directly from disk for fictional
examples or to inspect a local snapshot. No installation is needed.

See the [reader guide](docs/holdings.md), [JSON Schema](docs/holdings.schema.json)
and [Python example](examples/holdings.py).

## What it exports

See the [coverage catalogue](docs/coverage.md) and [unlock guide](docs/unlocks.md) for sources and limitations.


| File | Contents |
|------|----------|
| `character.json` | Skills, combat level, quest points, account type, world and player name |
| `quests.json` | All quest states (NOT_STARTED / IN_PROGRESS / FINISHED) + counts |
| `diaries.json` | 12 areas × 4 tiers: completion flag, tasks-done count, named task list |
| `combat_achievements.json` | Client tier counts and named tasks with catalogue checks |
| `collection_log.json` | Incremental per-page accumulation, organised by tab |
| `bank.json` | Owned stacks in `items`, marked layout rows in `placeholders` with fillers omitted |
| `potion_storage.json` | Stored potions with total doses and selected withdraw dose |
| `seed_vault.json` | Full seed vault contents |
| `group_storage.json` | Shared storage contents for Group Ironman accounts (including hardcore) |
| `inventory.json` | Carried items |
| `equipment.json` | Worn items |
| `looting_bag.json` | Contents when the client has loaded the bag |
| `rune_pouch.json` | Rune IDs and quantities from up to six slots |

In 1.0, `bank.json` counts only owned stacks in `item_count`. For layout,
combine both lists by `slot`. Earlier files and the versioned holdings API
can have flagged placeholders inside `items`. Skip those when counting.
Unavailable sources may retain their last saved data. Check the overview before using an old file.

### Slayer profile and character details

[Slayer profile](docs/slayer-profile.md) adds optional points, three streak counters and raw block and reward values. The existing character export includes account type, combat level when available and quest points.

### Slayer task export

Enable **Character & Progress → Slayer task**. The current main-game assignment is captured during a manual or scheduled export.

RuneLite manages this export at
`.runelite/plugin-data/character-export/<Character Name>/slayer_task.json`. The file contains
the character name, observation time, assignment, remaining kills, starting count when available,
and assignment restrictions. An empty `task` object indicates that no assignment is active.

### Notes on coverage

- **Diaries**: tier completion and tasks-done counts are always available. Named per-task lists require opening the diary journal in-game (all areas except Karamja, which has individual varbits). Export those readings before logging out. The saved file can outlast the session.
- **Collection log**: requires physically opening each entry in the collection log. Browse pages, then export before leaving the session to save them.
- **Potion Storage**: requires opening Potion Storage from the bank to refresh doses. Counts are exported as total doses because Potion Storage does not preserve individual vial sizes.
- **Quests**: only 3-state progress (not started / in progress / finished). Per-step progress is not exposed by the RuneLite API.

## Output location

All files are written under the RuneLite directory, separated by account:

```
.runelite/character-exporter/<Character Name>/
```

- Windows: `C:\Users\<user>\.runelite\character-exporter\<Character Name>\`
- Linux / WSL: `~/.runelite/character-exporter/<Character Name>/`

There is intentionally no configurable output path.

## Debug logging

Enable **Privacy & diagnostics → Debug logging** to write additional observability files to `.runelite/character-exporter/`:

| File | Contents |
|------|----------|
| `exporter.log` | Per-event log: writes, failures, collection log scrape results |
| `status.json` | Current dataset state and readiness snapshot |
| `recent_events.json` | Rolling last-200 events |

The toggle takes effect immediately — no restart needed.

## Sidebar panel

Open **Character Export** from the right-hand toolbar. **Export All Data** is
below the character name. It requests a snapshot on the next ready tick.
The schedule shows when a run started. Check individual results for success.

**Character & Progress** and **Items & Storage** show the 13 core files.
Hover over the time below **Export All Data** for the count of enabled, applicable core files saved or checked.
Holdings, optional sources and the separate Slayer assignment are outside that count.
Hover over a row name or its status for a timestamp or instructions.
If a storage row says **Previous**, open the indicated storage, wait for
it to load and export again. An older file cannot confirm an empty bank.

| Status | Meaning |
|---|---|
| Saved | A new file was written. |
| Checked | The data was checked and matched the existing file. |
| Previous | A file exists from an earlier export. Its most recent refresh attempt did not produce a current result. |
| No data yet | No file has been saved. Hover for instructions if you want this source. |
| Not applicable | Shared storage is for Group Ironman accounts only. Other accounts exclude it from the core count. |
| Off | The source was disabled for this export. |
| Failed | The write failed. Hover for details. |

The status in **Files & Tools** summarizes the latest result for each
enabled core file this login. Hover over **Check file status** to find
unavailable or older files. **Core files checked** means each applicable
source was saved or checked during this login. The files may have different
timestamps. See **Additional Data** for optional observations.

Under **Files & Tools**, use these buttons to copy a path to the clipboard.

- **Copy Folder Path** copies the current character’s export folder path.
- **Copy File Path** copies the path of the file selected in the dropdown.
- **Copy Item File Path** copies the path to `holdings.json` when the file exists.
  Check its timestamp because it may be from an earlier session.

Only clicking a copy button changes the clipboard. Selecting a file or refreshing
the list leaves it untouched. The plugin never opens files or folders for you.

## Safety model

This plugin uses only standard RuneLite plugin APIs. It does not:

- intercept packets or sniff network traffic
- hook process memory
- automate gameplay
- write files outside the RuneLite directory

## Windows testing from WSL

Run `./dev check` for offline tests. Use `./dev launch`, then `./dev watch` before
logging in through the Jagex Accounts sidebar. Finish with `./dev verify`.
See [the development guide](docs/development.md) for setup, the separate Windows
profile, live steps and exit codes.

## Building

Requires JDK 11+, Gradle.

```bash
./gradlew build         # compile and test
./gradlew run           # generic native launcher, uses the default RuneLite home
./gradlew shadowJar     # produce a runnable fat jar
```

Dev harness uses `--developer-mode` so the plugin loads without hub verification.

## Support

[github.com/DZWNK/character-export/issues](https://github.com/DZWNK/character-export/issues)
