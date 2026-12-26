# Character Export

A RuneLite plugin that writes observed character data to local JSON files, for use by external tools.

## Take a snapshot

Choose the sources you want in Character Export settings. Open any storage
you want to include, wait for it to load and click **Export All Data**.
Only enabled sources available to RuneLite can be refreshed.

Version 0.8.0 defaults to **Manual only**. For periodic snapshots, set
**Export frequency** to every 1, 3 or 6 hours. A manual run restarts the
timer. Login, item changes and XP gains no longer trigger exports.
See [how the schedule works and why it changed](docs/export-schedule.md).

## Account overview (preview)

Enable **Account overview** and click **Export All Data** to see which files
belong to this login, what is missing and how to refresh it. The optional
[local index](docs/account-overview.md) keeps the existing export paths.
Run `./dev logout-test` for an offline replay of rapid logout without game input.

## Optional account files

Enable only the categories you need. All nine preview switches below start
off. Use **Account overview** and **Export All Data** to inspect readiness.
A file may be partial or unavailable until its source is observed.
With **Account overview** enabled, hover over **extra sources observed**
in the sidebar to see each enabled source. Partial readings count as
observed. Pending, unknown and failed sources do not. A lower count can
be expected when an account has no kingdom or exchange observations.

| File | Purpose |
|---|---|
| [slayer_profile.json](docs/slayer-profile.md) | Points, streaks, block slots and reward settings |
| [unlocks.json](docs/unlocks.md) | Selected prayer, travel and reward unlock signals |
| [storage_signals.json](docs/coverage.md) | Tool leprechaun and charge readings |
| [farming.json](docs/farming.md) | Visited patches, contract signals and optional time estimates |
| [house.json](docs/observations.md) | Jewellery box and portal nexus variables |
| [rewards.json](docs/observations.md) | Selected balances and purchases |
| [bosses.json](docs/observations.md) | Activity counters and available time signals |
| [kingdom.json](docs/observations.md) | Miscellania approval and coffer readings |
| [exchange.json](docs/observations.md) | Observed offer slots this login |

Farming reveals visited areas. Exchange can include quantities and prices.
Files remain on disk when disabled. The [reader guide](docs/consumers.md)
covers schemas, privacy, fictional accounts, diagnostics and migration.

## Local holdings API (preview)

Enable **Local holdings API** in Character Export, keep bank, inventory and equipment
enabled, then open your bank. Click **Export All Data** once it loads. Wait for **Holdings: 3/3 observed** in the sidebar.
Apps can read all three together from `holdings.json` in the existing account folder.
The optional API is off by default. No network service or upload is involved.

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
| `bank.json` | Full bank contents with item names; placeholders are marked `"placeholder": true` and bank fillers are left out |
| `potion_storage.json` | Stored potions with total doses and selected withdraw dose |
| `seed_vault.json` | Full seed vault contents |
| `group_storage.json` | Shared storage contents for Group Ironman accounts (including hardcore) |
| `inventory.json` | Carried items |
| `equipment.json` | Worn items |
| `looting_bag.json` | Contents when the client has loaded the bag |
| `rune_pouch.json` | Rune IDs and quantities from up to six slots |

For owned bank totals, skip rows with `"placeholder": true` before summing quantities.
Unavailable sources may retain their last saved data. Check the overview before using an old file.

### Slayer profile and character details

[Slayer profile](docs/slayer-profile.md) adds optional points, three streak counters and raw block and reward values. The existing character export includes account type, combat level when available and quest points.

### Slayer task export

Enable **Export Slayer task** in Character Export settings. The current main-game assignment is captured during a manual or scheduled export.

RuneLite manages this export at
`.runelite/plugin-data/character-export/<Character Name>/slayer_task.json`. The file contains
the character name, observation time, assignment, remaining kills, starting count when available,
and assignment restrictions. An empty `task` object indicates that no assignment is active.

### Notes on coverage

- **Diaries**: tier completion and tasks-done counts are always available. Named per-task lists require opening the diary journal in-game (all areas except Karamja, which has individual varbits). Widget-scraped data persists across sessions.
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

Enable **Debug logging** in the plugin config to write additional observability files to `.runelite/character-exporter/`:

| File | Contents |
|------|----------|
| `exporter.log` | Per-event log: writes, failures, collection log scrape results |
| `status.json` | Current dataset state and readiness snapshot |
| `recent_events.json` | Rolling last-200 events |

The toggle takes effect immediately — no restart needed.

## Sidebar panel

The plugin adds a sidebar panel showing:

- Current account name and output folder
- Per-dataset status (last export time or a contextual hint)
- **Export All Data** requests a snapshot of enabled sources on the next ready tick.
- Last run and next scheduled time, or **Manual only**
- **Copy Folder Path** — copies the active account directory when clicked
- **Copy File Path** — copies the selected export path when clicked. Selecting a file or refreshing the list leaves the clipboard unchanged.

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
