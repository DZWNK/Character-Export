# When Character Export 1.0 saves files

## Choose an export frequency

**Auto · On change** is the default for new profiles and upgrades
without a saved frequency. The manual and scheduled choices in the 0.8
and 0.9 previews still work. Check **Export frequency** when upgrading.

| Mode | Automatic work | Full snapshot |
| --- | --- | --- |
| Auto · On change | Updates ten files when enabled | Export All Data |
| Manual only | No change updates or timer | Export All Data |
| Every 1, 3 or 6 hours | Full runs on the selected interval | Timer or Export All Data |

### How Auto works

* On a ready login, read available character, quest, diary and combat data.
  Stat changes refresh character data. Diary and combat changes queue
  only their own checks. Quest points update character and quests.
  Quest, subquest and miniquest completion counters refresh quests.
  A quest start may only appear after opening its journal, reloading the
  quest list or requesting an export. Browse the diary journal and
  collection log to capture visible details.
* Rune pouch export reads all six slots at login and when enabled. Type
  or quantity changes share one read on the next eligible game tick,
  including when the last rune is removed.
* Inventory, equipment, bank and seed vault changes are queued for disk
  on the next eligible game tick (normally about 0.6 seconds per tick).
  Multiple changes to one container within a tick produce one final reading.
  Changed collection pages are also ready on the next tick.
  Open the bank and let it load past the PIN. A confirmed empty bank needs
  three ticks when no container is available. Load the vault to observe it.
* Character, quest, diary and combat checks share a five-tick minimum
  interval (about three seconds). A pending change gets checked when the
  interval ends even if there are no further events. Manual saves bypass it.
  A normal logout, disconnect or hop also drains already observed item changes.
  A crash or abrupt shutdown can lose unsaved changes. A final progress change
  may still be waiting when you log out. Export before leaving when it matters.
* The writer skips unchanged file content. Separate files can represent
  different moments during a transfer. A reader's polling interval adds delay.
* The optional overview tracks these publications. Refresh the holdings
  pair with **Export All Data**. Auto never starts a recurring full export.

### What the reason field means

The per-file `reason` string describes the trigger for the saved reading.
It can vary across versions. Readers should accept unfamiliar strings and
use login IDs and timestamps to check freshness. A different reason alone
does not rewrite unchanged data.

* Auto uses `initial_game_tick` for an initial reading and `bank_opened` when
  opening the bank triggers a read. Item events use `item_container_changed`.
* Progress checks retain the latest queued trigger per source through the
  five-tick delay. Examples include `stat_changed`, `quest_points_changed`,
  `identity_changed`, `varbit_changed`, `varp_changed`, `quest_journal`,
  `quest_list` and `diary_journal_scraped`.
* An individual sidebar request covers the same source already queued for
  Auto. Later changes can still queue the next reading. A full export takes
  precedence over individual requests due on the same tick.

### Bank visits between scheduled exports

With a 1, 3 or 6 hour schedule and bank export enabled, the plugin remembers the
loaded bank and subsequent visible changes in memory for this login. Opening the
bank past the PIN is enough. Changes replace the previous reading without
writing a file on each event. The next export can save that reading even if the
bank is closed or still loading. For this reading, `bank.json` uses the time
the current slot contents were first seen in `exported_at`.

The optional holdings files mark an earlier reading **cached**. Manual only does not collect bank changes
between requests. Leaving scheduled mode, disabling bank export or ending the
login discards the unpublished reading. Export before hopping or logging out
to keep a change that has not reached the next interval.

## What counts as a run

* The sidebar button and `::charexport all` request the next ready game
  tick. Requests waiting for the same tick share one run. The player can
  use the button with any schedule. It restarts the full interval.
* The timer starts on the first logged-in tick after selecting an interval
  or starting a session. Hops, disconnects and logout clear the timer.
  There is no catch-up run. Switching to Manual only stops scheduled runs.
* Last run and Next use local time. Last run records the request being
  processed. Check each source for availability or write errors.
* **Export one file** requests an enabled core file for the next ready tick.
  Repeated requests for the same file share a run. A full export already
  due that tick takes precedence. Only a full export updates the holdings pair.
* Individual commands such as `::charexport quests` still request one
  enabled source. They leave the full snapshot timer alone.
* Ending a session lets queued writes finish and can mark an existing
  account overview as ended. It does not request another character snapshot.
  Optional debug logs are separate diagnostics.

## What a reader can trust

Full exports include enabled legacy files, the optional holdings pair,
the account overview and other enabled sources. Individual file requests
and Auto updates leave the holdings pair intact.
The local holdings API consists of files. It opens no port and sends no data.

Some sources require earlier observations. Browsed collection pages,
diary names, farming readings and exchange slot events can accumulate in
memory between runs. Export before leaving the session. A button cannot
open an interface, retrieve unseen pages or obtain inaccessible data.

To refresh holdings, enable bank, equipment, inventory and **Local holdings
API**. Open the bank, wait for the PIN prompt and loading state to clear,
then export and check **Item snapshot: 3/3 saved**. For an empty bank allow at least
three ticks. If a source is unavailable, its older file can remain on
disk. Enable **Account overview** and check [status and timestamps](account-overview.md)
before combining files. A missing observation is never proof of zero items.

Readers migrating from change-driven exports should show the observation
time. A saved snapshot can be stale even during the same login. Unchanged
files can retain an earlier revision. See [reader guidance](consumers.md).

## Review context

[RuneLite reviewer feedback on Alpha Companion](https://github.com/runelite/plugin-hub/pull/21525#issuecomment-7485520219)
suggested manual or roughly hourly inventory exports for that plugin.
This informed the interval choices here. [RuneLite's feature exclusions](https://github.com/runelite/runelite/wiki/Rejected-or-Rolled-Back-Features#not-currently-being-considered)
also consider how much data a plugin exports. The scope of this plugin
still needs independent review. No interval guarantees approval.

## Quick verification

1. In Auto, change gear twice quickly and stop. Check that
   inventory and equipment settle on the last change. Verify the holdings
   pair stays unchanged. Switch to Manual only, change gear, wait and
   verify the files stay still.
2. Click Export All Data with the bank loaded. Check the sidebar and files.
   Close the bank, change equipment and confirm the saved copy stays still.
   Export again and check that the bank is cached and equipment is current.
3. Select Every hour. Check Next, export manually a few minutes later and
   confirm Next moves forward. Return to Manual only and check Next clears.
4. Log out and confirm only the optional end marker and already queued work
   can finish. The [development guide](development.md) covers the watcher.
   Offline tests advance a simulated clock across all three intervals.
