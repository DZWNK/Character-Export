# Why 0.8.0 uses snapshots

A player planning the next quest may want a copy of their skills, equipment
and bank together. They can open the bank, let it load and click **Export
All Data** once. A reader can then use the saved files while the player
continues playing. Moving an item or gaining XP leaves that copy alone.

The earlier preview could rewrite large inventories repeatedly during
ordinary play. Version 0.8.0 makes the player choose when to take a snapshot.
**Manual only** is the default, including on upgrade. Anyone who wants
periodic copies can choose **Every hour**, **Every 3 hours** or **Every
6 hours** under **Export frequency**.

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

The same schedule covers legacy files, the optional holdings pair, the
account overview and the nine extra sources. Each switch still applies.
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

1. With Manual only selected, compare file times before and after login,
   opening the bank and moving an item. Expect no new snapshot.
2. Click Export All Data with the bank loaded. Check the sidebar and files.
   Close the bank, change equipment and confirm the saved copy stays still.
   Export again and check that the bank is cached and equipment is current.
3. Select Every hour. Check Next, export manually a few minutes later and
   confirm Next moves forward. Return to Manual only and check Next clears.
4. Log out and confirm only the optional end marker and already queued work
   can finish. The [development guide](development.md) covers the watcher.
   Offline tests advance a simulated clock across all three intervals.
