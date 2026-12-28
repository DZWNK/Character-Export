# Changes

## 1.0.0 · Local release candidate

**Upgrading directly from 0.6.0** includes the 0.8 and 0.9 features
below. Version 1.0 restores automatic updates for the original nine
files by default. Explicit manual and hourly settings remain available.
See the [reader migration guide](docs/consumers.md).

* Remembers visible bank changes between scheduled exports for the current login. Closed-bank exports preserve the change time and mark holdings cached. Latest items shows the retained plan time when available.
* Adds custom trip lists and goals, snapshot comparisons, more storage locations, file health and a preview for copying selected data inside the planner.
* Adds optional name and world masking and writes compact JSON. Existing files keep their formatting until replaced.
* Adds reusable Python, JavaScript, C++ and Rust readers and interactive examples in the offline viewer.
* Queues changed item files and collection pages on the next eligible game tick. Keeps the latest item state during rapid swaps and checks changed progress at most every five ticks. Full exports still drive the planner, API and history.
* Moves bank layout placeholders to a separate `placeholders` array in `bank.json`. This protects readers that sum positive quantities. Holdings v1 keeps flagged rows in place.
* Omits bank fillers and provides owned quantities. Updates the combat achievement catalogue and diary mappings. Adds storage sources and optional Slayer assignment data.
* Adds a [packing list example](examples/check_item.py) and checks that paired item files agree on their format, capture time and plugin build in the example readers.

* Adds the [sidebar planner](docs/planner.md) with snapshot-based goals, trip and quest lists, XP estimates, gear comparisons, item search and bank insights.
* Keeps the last complete plan across restarts when the Local holdings API is on. Current, Cached and Plan unavailable identify coverage. Latest items shows fresh inventory and equipment separately.
* Adds opt-in local daily progress history and supply forecasts. Existing holdings and individual export formats stay compatible.
* Export one core file from the sidebar without restarting the full export timer.
* See which files need attention and how to retry a failed save.
* Restore the current profile's defaults after confirmation. Existing files and saved custom choices stay in place.
* Documents [file compatibility](docs/file-compatibility.md) for local readers.

## 0.9.0 · Unreleased

* Adds a short setup guide and presets for progress, items and custom file selections. Preview changes before applying and undo the last preset.
* Clarifies when storage files are old and how to refresh them.
* Adds optional essence pouch and respawn readings. Existing file paths, settings and export frequency are unchanged.
* Uses the same item reading for each individual file and the combined item snapshot.

## 0.8.0 · Unreleased

* Players can save all enabled, available data with **Export All Data**.
  **Manual only** was the default in this preview. Optional 1, 3 and 6 hour intervals
  replace repeated updates during ordinary play. See the [design and
  migration notes](docs/export-schedule.md).

* Adds an optional [Local holdings API](docs/holdings.md), off by default.
  Bank, inventory and worn gear share one local snapshot in `holdings.json`.
  Apps can watch `manifest.json` for completed exports. No server or upload
  is required. Older bank data is marked cached or unknown.
* Groups settings and sidebar controls, adds hover help and shows which
  files were refreshed. The optional account overview provides refresh
  hints and file status for local tools.
* Retains final queued updates, protects empty and loading bank states and
  separates account sessions.
* Adds combat level, quest points and account type. Keeps the existing
  Slayer assignment file and offers an independent Slayer profile.
* Adds optional permanent unlocks, storage signals, farming observations,
  house, rewards, activity counters, kingdom and exchange files.
* Distinguishes cached diary names, shared storage, visited collection
  pages and incomplete combat catalogues.
* Adds fictional fixtures, file schemas, aggregate health checks and four
  local reader examples. See [migration notes](docs/consumers.md).
