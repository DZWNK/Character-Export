# Changes

## 1.0.0 · Development preview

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
  **Manual only** is the default. Optional 1, 3 and 6 hour intervals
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
