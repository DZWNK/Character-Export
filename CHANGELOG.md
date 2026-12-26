# Changes

## 0.8.0 · Unreleased

* Players can save all enabled, available data with **Export All Data**.
  **Manual only** is the default. Optional 1, 3 and 6 hour intervals
  replace repeated updates during ordinary play. See the [design and
  migration notes](docs/export-schedule.md).

* Introduces paired personal holdings and a separate account overview with
  refresh hints, login identity and file status.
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

Live checks of the earlier preview predate the new schedule. This version still needs a live pass and separate Plugin Hub review.
